package com.electricity.client;

import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Gestion du réseau d'eau : compteurs des logements sur la carte ou en liste, débit, litres, coupures et relevés. Même dessin que « Réseau électrique ». */
public final class EauPc extends Planche {
    private static final class Compteur {
        long pos, up;
        String nom, coupe;
        double debit, litres, depuis, limite;
        int ouverts, prix, derriere;
        boolean arrive, fuite;

        int x() { return BlockPos.getX(pos); }
        int z() { return BlockPos.getZ(pos); }
        boolean passe() { return coupe.isEmpty() && arrive; }
        int couleur() { return !coupe.isEmpty() ? ROUGE : !arrive ? PALE : fuite ? ORANGE : debit > 0 ? BLEU_EAU : VERT; }
        double montant() { return depuis / 1000 * prix / 100; }
        String etat() {
            return switch (coupe) {
                case "reseau" -> "Coupé par le service des eaux";
                case "limite" -> "Limite atteinte";
                case "vanne" -> "Vanne fermée sur place";
                default -> !arrive ? "Pas d'arrivée d'eau" : fuite ? "Fuite possible" : debit > 0 ? "L'eau coule" : "Ouvert";
            };
        }
    }

    private static final int BLEU_EAU = 0xFF38BDF8, POINTS = 240;
    private static final String[] ONGLETS = {"Carte", "Compteurs", "Historique"};

    private final ReseauPc.Monde m;
    private int onglet, tics;
    private boolean recu, refuse, cadree, sur;
    private final List<Compteur> tous = new ArrayList<>();
    private final Map<Long, Compteur> par = new HashMap<>();
    private List<CompoundTag> histoire = List.of();
    /** Débits des dernières minutes, un par seconde ; {@link Long#MAX_VALUE} : le total. */
    private final Map<Long, ArrayDeque<Float>> passe = new HashMap<>();
    private Long choisi;
    private final Vue v = new Vue();
    private final Ui.Defile table = new Ui.Defile(), fiche = new Ui.Defile();
    private final PcField cherche = new PcField("Rechercher…").max(40), nom = new PcField("Nom").max(32), prix = new PcField("4,00").max(8), limite = new PcField("0").max(9);

    public EauPc(ReseauPc.Monde m) {
        this.m = m;
        demande(null, 0);
    }

    private void demande(String op, double val) {
        CompoundTag t = new CompoundTag();
        if (op != null && choisi != null) {
            t.putString("op", op);
            t.putLong("p", choisi);
            t.putDouble("v", val);
        }
        m.envoie(t);
    }

    @Override public void tic() { if (++tics % 20 == 0 && !refuse) demande(null, 0); }

    public void recoit(CompoundTag t) {
        recu = true;
        refuse = t.getBoolean("refused");
        if (refuse) return;
        tous.clear();
        par.clear();
        for (Tag g : t.getList("list", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) g;
            Compteur e = new Compteur();
            e.pos = c.getLong("p");
            e.up = c.contains("up") ? c.getLong("up") : Long.MIN_VALUE;
            e.nom = c.getString("n");
            e.coupe = c.getString("cut");
            e.debit = c.getDouble("d");
            e.ouverts = c.getInt("o");
            e.litres = c.getDouble("l");
            e.depuis = c.getDouble("u");
            e.limite = c.getDouble("max");
            e.prix = c.getInt("prix");
            e.arrive = c.getBoolean("ok");
            e.fuite = c.getBoolean("fuite");
            tous.add(e);
            par.put(e.pos, e);
        }
        tous.sort(Comparator.comparing(ordre()));
        double total = 0;
        for (Compteur e : tous) {
            Compteur u = par.get(e.up);
            if (u != null) u.derriere++;
            else total += e.debit; // l'eau d'un compteur général est déjà celle de ses logements
            note(e.pos, e.debit);
        }
        note(Long.MAX_VALUE, total);
        histoire = t.getList("log", Tag.TAG_COMPOUND).stream().map(g -> (CompoundTag) g).toList();
        if (choisi != null && !par.containsKey(choisi)) choisi = null;
    }

    /** « Appartement 10 » après « Appartement 9 ». */
    private static java.util.function.Function<Compteur, String> ordre() {
        return e -> java.util.regex.Pattern.compile("\\d+").matcher(e.nom.toLowerCase()).replaceAll(r -> "0".repeat(Math.max(0, 9 - r.group().length())) + r.group());
    }

    private void note(long k, double d) {
        ArrayDeque<Float> l = passe.computeIfAbsent(k, x -> new ArrayDeque<>());
        l.add((float) d);
        if (l.size() > POINTS) l.poll();
    }

    private void prends(Compteur e) {
        choisi = e.pos;
        sur = false;
        fiche.zero();
        nom.value = e.nom;
        prix.value = String.format("%.2f", e.prix / 100.0);
        limite.value = String.valueOf(Math.round(e.limite / 1000));
    }

    static String litres(double l) { return l >= 1e6 ? String.format("%,.0f m³", l / 1000) : l >= 10_000 ? String.format("%,.1f m³", l / 1000) : String.format("%,.0f L", l); }

    private static String debit(double d) { return d >= 100 ? Math.round(d) + " L/min" : String.format("%.1f L/min", d); }

    private static String euros(double e) { return String.format("%,.2f €", e); }

    // ================================================================ dessin

    @Override
    protected void fond(Crayon c) {
        v.x = X + 12;
        v.y = Y + 150;
        v.w = W - 24 - 404;
        v.h = H - 162;
        if (refuse || onglet != 0) return;
        if (!cadree) {
            double[] moi = m.moi();
            v.cx = moi[0];
            v.cz = moi[1];
            if (!tous.isEmpty()) {
                cadree = true;
                centre();
            }
        }
        c.carte(v.x, v.y, v.w, v.h, v.cx, v.cz, v.ppb);
        c.cadre(v.x, v.y, v.w, v.h);
        c.trait(new float[]{v.x, v.y + v.h / 2, v.x + v.w, v.y + v.h / 2}, v.h, 0x78080C14);
        for (int p = 0; p < 2; p++) for (Compteur e : tous) {
            Compteur u = par.get(e.up);
            if (u == null) continue;
            c.trait(new float[]{v.ex(u.x()), v.ez(u.z()), v.ex(e.x()), v.ez(e.z())}, p == 0 ? 8 : 3.5f, p == 0 ? 0x90080C14 : u.passe() ? BLEU_EAU : 0xFF59657A);
        }
        c.fin();
    }

    private void centre() {
        double x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
        for (Compteur e : tous) {
            x0 = Math.min(x0, e.x());
            x1 = Math.max(x1, e.x());
            z0 = Math.min(z0, e.z());
            z1 = Math.max(z1, e.z());
        }
        if (x1 >= x0) v.cadre(x0, z0, x1, z1);
    }

    @Override
    protected void dessine() {
        if (onglet == 0 && !refuse) {
            t.rect(X, Y, W, v.y - Y, FOND);
            t.rect(X, v.y, 12, v.h, FOND);
            t.rect(v.x + v.w, v.y, X + W - v.x - v.w, v.h, FOND);
            t.rect(X, v.y + v.h, W, Y + H - v.y - v.h + 1, FOND);
        } else t.rect(X, Y, W, H, FOND);
        t.rond(X + 14, Y + 14, 40, 40, 11, 0xFF38BDF8, 0xFF0369A1);
        t.icone("goutte", X + 34, Y + 34, 25, 2.4f, 0xFFFFFFFF);
        t.texte("Réseau d'eau", X + 66, Y + 34, 26, 600, TEXTE);
        if (refuse) {
            t.icone("goutte", X + W / 2, Y + H / 2 - 70, 70, 2, PALE);
            t.centre("Accès réservé au service des eaux", X + W / 2, Y + H / 2, 28, 600, TEXTE);
            t.centre("Il faut appartenir à une entreprise de type Eau, ou être administrateur.", X + W / 2, Y + H / 2 + 38, 19, 400, DOUX);
            return;
        }
        onglets("onglet", ONGLETS, onglet, X + 280, Y + 14, 40, i -> {
            onglet = i;
            table.zero();
        });
        pastille(recu ? "En direct" : "Connexion…", X + W - 14, Y + 34, recu ? VERT : ORANGE);
        chiffres();
        if (onglet == 0) carte();
        else if (onglet == 1) compteurs();
        else historique();
        panneauDroit();
    }

    private void chiffres() {
        double total = 0, vol = 0, du = 0;
        int n = 0, ok = 0, ouverts = 0;
        for (Compteur e : tous) {
            if (e.derriere == 0) du += e.montant(); // un compteur général recompte l'eau de ses logements
            n++;
            if (e.passe()) ok++;
            if (par.containsKey(e.up)) continue;
            total += e.debit;
            vol += e.depuis;
            ouverts += e.ouverts;
        }
        float w = (W - 24 - 36) / 4, y = Y + 66;
        chiffre(0, "Débit en ce moment", debit(total), ouverts + (ouverts > 1 ? " robinets ouverts" : " robinet ouvert"), BLEU_EAU, w, y);
        chiffre(1, "Eau consommée", litres(vol), "depuis les relevés", BLEU, w, y);
        chiffre(2, "Compteurs en eau", ok + " / " + n, n == ok ? "tout va bien" : n - ok + " sans eau", ok == n ? VERT : ORANGE, w, y);
        chiffre(3, "À facturer", euros(du), "depuis les relevés", 0xFF14B8A6, w, y);
    }

    private void chiffre(int i, String titre, String valeur, String note, int couleur, float w, float y) {
        float x = X + 12 + i * (w + 12);
        panneau(x, y, w, 72);
        t.rond(x + 12, y + 14, 5, 44, 2.5f, couleur);
        t.texte(titre, x + 28, y + 20, 16, 500, DOUX);
        t.texte(valeur, x + 28, y + 47, 26, 600, TEXTE);
        float l = x + 38 + t.largeur(valeur, 26, 600);
        t.texte(t.coupe(note, 15, 400, x + w - 14 - l), l, y + 49, 15, 400, PALE);
    }

    private void carte() {
        t.entre(v.x, v.y, v.w, v.h);
        for (Compteur e : tous) marque(e);
        t.sort();
        icone("zoom+", "plus", v.x + v.w - 34, v.y + 34, 20, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1.5));
        icone("zoom-", "moins", v.x + v.w - 34, v.y + 80, 20, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1 / 1.5));
        icone("tout", "cible", v.x + v.w - 34, v.y + 126, 20, TEXTE, this::centre);
        if (recu && tous.isEmpty()) {
            t.rond(v.x + v.w / 2 - 290, v.y + v.h / 2 - 46, 580, 92, 14, 0xE80B0F16);
            t.centre("Aucun compteur d'eau dans ce monde", v.x + v.w / 2, v.y + v.h / 2 - 14, 22, 600, 0xFFFFFFFF);
            t.centre("Pose-en un sur le tuyau qui entre dans chaque logement.", v.x + v.w / 2, v.y + v.h / 2 + 18, 18, 400, 0xFFB8C2D0);
        }
    }

    private void marque(Compteur e) {
        float x = v.ex(e.x()), y = v.ez(e.z()), r = e.derriere > 0 ? 20 : Math.max(8, Math.min(16, 7 + v.ppb * 3));
        if (x < v.x - 60 || y < v.y - 60 || x > v.x + v.w + 60 || y > v.y + v.h + 60) return;
        boolean ici = choisi != null && choisi == e.pos;
        float k = ui.anim("m" + e.pos, dans(x - r, y - r, 2 * r, 2 * r));
        r *= 1 + .12f * k;
        if (e.debit > 0) t.disque(x, y, r + 6 + 5 * (float) Math.abs(Math.sin(ui.temps * 2)), Toile.voile(BLEU_EAU, .35f));
        if (ici) t.disque(x, y, r + 7, 0xFFFFFFFF);
        t.disque(x, y, r + 3, e.couleur());
        t.disque(x, y, r, e.passe() ? 0xFF0369A1 : 0xFF1E293B);
        t.icone(e.derriere > 0 ? "immeuble" : "goutte", x, y, r * 1.25f, 2, 0xFFFFFFFF);
        if (e.derriere > 0 || ici || k > .4f || v.ppb >= 5) {
            etiquette(e.nom, x, y + r + 21, 0xFFFFFFFF);
            if (ici || k > .4f) etiquette(e.debit > 0 ? debit(e.debit) : e.etat(), x, y + r + 48, e.coupe.isEmpty() ? 0xFFBFD4F2 : 0xFFFFA3A3);
        }
    }

    @Override protected void appui(float x, float y, int bouton) { if (onglet == 0 && v.dans(x, y)) v.prend(x, y); }
    @Override public void bouge(float x, float y) { v.glisse(x, y); }

    @Override
    public void lache(float x, float y, int bouton) {
        if (!v.pose()) return;
        Compteur b = null;
        double bd = 30;
        for (Compteur e : tous) {
            double d = Math.hypot(v.ex(e.x()) - x, v.ez(e.z()) - y);
            if (d < bd) {
                bd = d;
                b = e;
            }
        }
        if (b == null) choisi = null;
        else prends(b);
    }

    @Override
    public void molette(float x, float y, double d) {
        if (x > v.x + v.w) fiche.molette(d);
        else if (onglet != 0) table.molette(d);
        else if (v.dans(x, y)) v.zoome(x, y, d > 0 ? 1.25 : .8);
    }

    private void compteurs() {
        champ("cherche", null, cherche, v.x, v.y, 360);
        String q = cherche.value.strip().toLowerCase();
        List<Compteur> l = tous.stream().filter(e -> q.isEmpty() || e.nom.toLowerCase().contains(q)).toList();
        float w = v.w, haut = v.y + 100, bas = v.y + v.h;
        float[] c = {v.x + 44, v.x + w * .34f, v.x + w * .60f, v.x + w * .74f, v.x + w * .87f};
        String[] n = {"Logement", "État", "Total", "Relevé", "Montant"};
        t.rond(v.x, v.y + 54, w, 38, 10, CARTE);
        for (int i = 0; i < 5; i++) t.texte(n[i], c[i], v.y + 73, 17, 600, DOUX);
        t.entre(v.x, haut, w, bas - haut);
        ui.defile("table", table, v.x + w - 10, haut, bas - haut, l.size() * 52);
        for (int i = 0; i < l.size(); i++) {
            Compteur e = l.get(i);
            float y = haut + i * 52 - table.pos;
            if (y > bas || y < haut - 52) continue;
            float k = ui.anim("l" + e.pos, ui.zone("l" + e.pos, v.x, y, w - 16, 48, () -> prends(e)));
            t.rond(v.x, y, w - 16, 48, 10, choisi != null && choisi == e.pos ? SELECT : Toile.melange(PANNEAU, CARTE2, k));
            t.disque(v.x + 22, y + 24, 6, e.couleur());
            t.texte(t.coupe(e.nom, 19, 600, c[1] - c[0] - 14), c[0], y + 24, 19, 600, TEXTE);
            t.texte(t.coupe(e.debit > 0 && !e.fuite ? debit(e.debit) : e.etat(), 17, 500, c[2] - c[1] - 12), c[1], y + 24, 17, 500, e.coupe.isEmpty() ? e.fuite ? ORANGE : TEXTE : ROUGE);
            t.texte(litres(e.litres), c[2], y + 24, 17, 400, DOUX);
            t.texte(litres(e.depuis), c[3], y + 24, 17, 400, TEXTE);
            t.texte(euros(e.montant()), c[4], y + 24, 17, 600, 0xFF14B8A6);
        }
        t.sort();
        if (l.isEmpty()) t.centre("Aucun compteur", v.x + w / 2, haut + 70, 20, 400, DOUX);
    }

    private void historique() {
        t.entre(v.x, v.y, v.w, v.h);
        ui.defile("table", table, v.x + v.w - 10, v.y, v.h, histoire.size() * 78);
        for (int n = 0; n < histoire.size(); n++) {
            CompoundTag i = histoire.get(n);
            float y = v.y + n * 78 - table.pos, w = v.w - 18, x = v.x;
            if (y > v.y + v.h || y < v.y - 78) continue;
            String k = i.getString("k");
            int teinte = switch (k) { case "ouvert" -> VERT; case "limite", "fuite" -> ORANGE; default -> ROUGE; };
            Compteur e = par.get(i.getLong("p"));
            t.rond(x, y, w, 70, 12, PANNEAU);
            t.rond(x + 14, y + 13, 44, 44, 12, Toile.voile(teinte, .18f));
            t.icone(k.equals("ouvert") ? "coche" : k.equals("limite") ? "amende" : "goutte", x + 36, y + 35, 25, 2, teinte);
            t.texte(t.coupe(e == null ? i.getString("n") : e.nom, 19, 600, w - 330), x + 74, y + 23, 19, 600, TEXTE);
            t.texte(t.coupe(i.getString("t"), 17, 400, w - 220), x + 74, y + 48, 17, 400, DOUX);
            t.droite(com.minephone.client.pc.Jeu.dateHeure(i.getLong("ts")), x + w - 20, y + 23, 15, 400, PALE);
            if (e != null) lien("h" + n, "Voir", x + w - 58, y + 49, 17, () -> {
                prends(e);
                montre(e);
            });
        }
        t.sort();
        if (histoire.isEmpty()) t.centre("Rien à signaler", v.x + v.w / 2, v.y + v.h / 2, 22, 600, DOUX);
    }

    // ================================================================ panneau de droite

    private void panneauDroit() {
        float x = X + W - 12 - 392, y = v.y, w = 392, ix = x + 18, iw = w - 36;
        panneau(x, y, w, v.h);
        t.entre(x, y + 6, w, v.h - 12);
        float cy = y + 16 - fiche.pos, debut = cy;
        Compteur e = choisi == null ? null : par.get(choisi);
        cy = e == null ? general(ix, cy, iw) : fiche(e, ix, cy, iw);
        t.sort();
        ui.defile("fiche", fiche, x + w - 10, y + 10, v.h - 20, cy - debut + 24);
    }

    private float courbe(long k, float x, float y, float w, float h) {
        t.rond(x, y, w, h, 10, sombre ? CHAMP : CARTE);
        ArrayDeque<Float> d = passe.get(k);
        if (d == null || d.isEmpty()) return y + h + 14;
        float max = 1;
        for (float f : d) max = Math.max(max, f);
        max *= 1.15f;
        float pas = (w - 16) / POINTS, px = x + w - 8 - d.size() * pas;
        int i = 0;
        for (float f : d) {
            float ph = f / max * (h - 34), g0 = Math.round((px + i * pas) * t.u) / t.u, l = Math.round((px + ++i * pas) * t.u) / t.u - g0;
            if (l <= 0) continue;
            t.degrade(g0, y + h - 8 - ph, l, ph, Toile.voile(BLEU_EAU, .55f), Toile.voile(BLEU_EAU, .06f), Toile.voile(BLEU_EAU, .06f), Toile.voile(BLEU_EAU, .55f));
            t.rect(g0, y + h - 9 - ph, l, 2, BLEU_EAU);
        }
        t.texte("4 dernières minutes", x + 10, y + 14, 14, 400, PALE);
        t.droite("max " + debit(max / 1.15f), x + w - 10, y + 14, 14, 400, PALE);
        return y + h + 14;
    }

    private float general(float x, float y, float w) {
        titre("Vue d'ensemble", x, y + 14);
        y = section("Débit de la ville", x, y + 40, w);
        y = courbe(Long.MAX_VALUE, x, y, w, 120);
        y = section("À surveiller", x, y, w);
        int n = 0;
        for (Compteur e : tous) {
            if (e.passe() && !e.fuite || ++n > 30) continue;
            float k = ui.anim("a" + e.pos, ui.zone("a" + e.pos, x, y, w, 58, () -> prends(e)));
            t.rond(x, y, w, 58, 10, Toile.melange(CARTE, CARTE2, k));
            t.disque(x + 18, y + 29, 6, e.couleur());
            t.texte(t.coupe(e.nom, 18, 600, w - 50), x + 34, y + 19, 18, 600, TEXTE);
            t.texte(e.etat(), x + 34, y + 41, 15, 400, e.couleur() == PALE ? DOUX : e.couleur());
            y += 64;
        }
        if (n == 0) y = texte("Rien à signaler. Clique sur un compteur pour voir le détail.", x, y, w, DOUX);
        return y;
    }

    private float ligne(String nom, String valeur, float x, float y, float w) {
        t.texte(nom, x, y + 13, 18, 400, DOUX);
        t.droite(t.coupe(valeur, 18, 600, w - t.largeur(nom, 18, 400) - 16), x + w, y + 13, 18, 600, TEXTE);
        return y + 30;
    }

    private float fiche(Compteur e, float x, float y, float w) {
        t.rond(x, y, 46, 46, 12, 0xFF0284C7);
        t.icone(e.derriere > 0 ? "immeuble" : "goutte", x + 23, y + 23, 28, 2, 0xFFFFFFFF);
        t.texte(t.coupe(e.nom, 23, 600, w - 104), x + 60, y + 13, 23, 600, TEXTE);
        t.texte((e.derriere > 0 ? "Compteur général · " : "Compteur · ") + e.x() + ", " + e.z(), x + 60, y + 37, 16, 400, DOUX);
        icone("ferme", "croix", x + w - 18, y + 18, 18, DOUX, () -> choisi = null);
        y += 60;
        t.rond(x, y, w, 34, 9, Toile.voile(e.couleur(), .16f));
        t.centre(e.etat(), x + w / 2, y + 17, 18, 600, e.couleur() == PALE ? DOUX : e.couleur());
        y += 48;
        t.texte(debit(e.debit), x, y + 14, 28, 600, TEXTE);
        t.droite(e.ouverts + (e.ouverts > 1 ? " robinets ouverts" : " robinet ouvert"), x + w, y + 16, 17, 400, DOUX);
        y = courbe(e.pos, x, y + 40, w, 104);
        Compteur u = par.get(e.up);
        if (u != null) y = ligne("Derrière", u.nom, x, y, w);
        if (e.derriere > 0) y = ligne("Compteurs derrière", String.valueOf(e.derriere), x, y, w);
        y = ligne("Total écoulé", litres(e.litres), x, y, w) + 6;
        // Coupure, en deux temps
        if (e.coupe.equals("reseau") || e.coupe.equals("vanne")) bouton("remet", "Remettre l'eau", x, y, w, 46, 0, () -> demande("cut", 1));
        else if (!sur) bouton("coupe", "Couper l'eau", x, y, w, 46, 2, () -> sur = true);
        else {
            bouton("oui", e.derriere > 0 ? "Couper " + e.derriere + (e.derriere > 1 ? " logements" : " logement") : "Couper ce logement", x, y, w - 112, 46, 2, () -> {
                sur = false;
                demande("cut", 0);
            });
            bouton("non", "Annuler", x + w - 102, y, 102, 46, 1, () -> sur = false);
        }
        bouton("voir", "Voir sur la carte", x, y + 58, w, 40, 1, () -> montre(e));
        y = section("Relevé", x, y + 112, w);
        y = ligne("Depuis le dernier relevé", litres(e.depuis), x, y, w);
        y = ligne("Montant", euros(e.montant()), x, y, w);
        if (e.limite > 0) {
            jauge(x, y + 4, w, 8, e.depuis / e.limite, e.depuis >= e.limite ? ROUGE : BLEU_EAU);
            y += 24;
        }
        bouton("releve", "Nouveau relevé", x, y + 4, w, 42, 1, () -> demande("releve", 0));
        y = section("Réglages", x, y + 60, w);
        champ("nom", "Nom", nom, x, y, w - 122);
        bouton("nomme", "Renommer", x + w - 112, y + 22, 112, 40, 1, () -> {
            CompoundTag t = new CompoundTag();
            t.putString("op", "nom");
            t.putLong("p", e.pos);
            t.putString("n", nom.value);
            m.envoie(t);
        });
        y += 74;
        float d = (w - 12) / 2;
        champ("prix", "Prix du m³ (€)", prix, x, y, d);
        y = champ("limite", "Limite (m³, 0 : non)", limite, x + d + 12, y, d);
        bouton("regle", "Appliquer", x, y + 4, w, 42, 0, () -> {
            double p = nombre(prix.value), q = nombre(limite.value);
            if (p >= 0) demande("prix", Math.round(p * 100));
            if (q >= 0) demande("limite", q);
        });
        return y + 58;
    }

    private static double nombre(String s) {
        try {
            return Double.parseDouble(s.strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void montre(Compteur e) {
        onglet = 0;
        cadree = true;
        v.cx = e.x();
        v.cz = e.z();
        v.ppb = Math.max(v.ppb, 3);
    }
}
