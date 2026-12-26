package com.electricity.client;

import com.electricity.grid.Panel;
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
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;

/** Gestion du réseau électrique : centrales, lignes, postes, tableaux généraux et compteurs, en direct sur la carte ou en schéma. */
public final class ReseauPc extends Planche {
    /** Le jeu, vu du logiciel. */
    public interface Monde {
        /** x, z du joueur. */
        double[] moi();
        void envoie(CompoundTag t);
    }

    /** Un équipement, ou un groupe de sources voisines (genre CENTRALE). */
    private static final class Equip {
        long pos, up;
        String genre, nom, coupe = "";
        int x, y, z, amps, prix, sources;
        double w, max, dispo, volts, wh, depuis, quota, reserve = -1;
        boolean saute;
        /** Circuits qui ont sauté : c, n, a, pk. */
        List<CompoundTag> circuits = List.of();
        final List<Equip> enfants = new ArrayList<>();
        final java.util.Set<Integer> reseaux = new java.util.HashSet<>();

        boolean centrale() { return genre.equals("CENTRALE"); }
        boolean compteur() { return genre.equals("PANEL"); }
        double limite() { return centrale() ? max : dispo; }
        double charge() { return limite() <= 0 ? 0 : w / limite(); }
        boolean alimente() { return centrale() ? max > 0 : volts > 100 && coupe.isEmpty(); }
        int couleur() { return !coupe.isEmpty() ? ROUGE : !alimente() ? PALE : !circuits.isEmpty() || charge() > .9 ? ORANGE : VERT; }
        String etat() {
            if (centrale()) return max > 0 ? "En production" : "À l'arrêt";
            if (saute) return "Disjoncté";
            return switch (coupe) {
                case "remote" -> "Coupé par le réseau";
                case "quota" -> "Limite atteinte";
                case "main" -> "Coupé";
                default -> volts > 100 ? !circuits.isEmpty() ? circuits.get(0).getString("n") + " disjoncté" + (circuits.size() > 1 ? " +" + (circuits.size() - 1) : "") : charge() > .9 ? "Presque saturé" : "Alimenté" : "Sans courant";
            };
        }
        String icone() { return switch (genre) { case "CENTRALE" -> "usine"; case "POSTE" -> "poste"; case "TGBT" -> "immeuble"; default -> "maison"; }; }
        int teinte() { return switch (genre) { case "CENTRALE" -> 0xFFF59E0B; case "POSTE" -> 0xFF3B82F6; case "TGBT" -> 0xFFA855F7; default -> 0xFF14B8A6; }; }
        String quoi() { return switch (genre) { case "CENTRALE" -> "Centrale"; case "POSTE" -> "Poste électrique"; case "TGBT" -> "Tableau général"; default -> "Compteur"; }; }
    }

    private static final String[] ONGLETS = {"Carte", "Schéma", "Compteurs", "Incidents"};
    private static final int HAUTE = 0xFFFFC83D, POINTS = 240;

    private final Monde m;
    private int onglet, tics;
    private boolean recu, refuse, cadree;
    private final List<Equip> tous = new ArrayList<>();
    private final Map<Long, Equip> par = new HashMap<>();
    private List<long[]> fils = List.of();
    private List<CompoundTag> incidents = List.of();
    /** Puissances des dernières minutes, une par seconde ; -1 : production, -2 : consommation. */
    private final Map<Long, ArrayDeque<Float>> passe = new HashMap<>();
    private long choisi;
    private boolean sur;
    private final Vue v = new Vue();
    private final Ui.Defile table = new Ui.Defile(), fiche = new Ui.Defile();
    private final PcField cherche = new PcField("Rechercher…").max(40), nom = new PcField("Nom").max(32), prix = new PcField("0,20").max(8), quota = new PcField("0").max(9);

    public ReseauPc(Monde m) {
        this.m = m;
        demande(null, 0, true);
    }

    // ================================================================ serveur

    private void demande(String op, double val, boolean lignes) { demande(op, choisi, val, lignes); }

    private void demande(String op, long pos, double val, boolean lignes) {
        CompoundTag t = new CompoundTag();
        if (op != null) {
            t.putString("op", op);
            t.putLong("p", pos);
            t.putDouble("v", val);
        }
        t.putBoolean("lines", lignes);
        m.envoie(t);
    }

    @Override
    public void tic() {
        if (++tics % 20 == 0 && !refuse) demande(null, 0, tics % 100 == 0);
    }

    /** Demande l'état au prochain instant. */
    void presse() { tics = 18; }

    public void recoit(CompoundTag t) {
        recu = true;
        refuse = t.getBoolean("refused");
        if (refuse) return;
        tous.clear();
        par.clear();
        List<Equip> centrales = new ArrayList<>();
        Map<Long, Equip> groupe = new HashMap<>();
        double prod = 0, conso = 0;
        for (Tag g : t.getList("list", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) g;
            Equip e = new Equip();
            e.pos = c.getLong("p");
            e.genre = c.getString("k");
            e.x = c.getInt("x");
            e.y = c.getInt("y");
            e.z = c.getInt("z");
            e.w = c.getDouble("w");
            e.reseaux.add(c.getInt("g"));
            if (!c.contains("n")) { // source ou batterie : rejoint la centrale voisine
                prod += e.w;
                Equip s = centrales.stream().filter(o -> Math.hypot(o.x - e.x, o.z - e.z) < 32).findFirst().orElse(null);
                if (s == null) {
                    s = e;
                    s.nom = "";
                    s.w = 0;
                    centrales.add(s);
                }
                s.sources++;
                s.reseaux.addAll(e.reseaux);
                s.w += c.getDouble("w");
                s.max += c.getDouble("max");
                if (e.genre.equals("BATTERY") || c.contains("soc")) s.reserve = Math.max(s.reserve, c.getDouble("soc"));
                groupe.put(e.pos, s);
                continue;
            }
            e.nom = c.getString("n");
            e.up = c.getLong("up");
            e.volts = c.getDouble("v");
            e.dispo = c.getDouble("av");
            e.amps = c.getInt("a");
            e.wh = c.getDouble("wh");
            e.depuis = c.getDouble("used");
            e.prix = c.getInt("price");
            e.quota = c.getDouble("quota");
            e.coupe = c.getString("cut");
            e.saute = c.getBoolean("tr");
            e.circuits = c.getList("cs", Tag.TAG_COMPOUND).stream().map(g2 -> (CompoundTag) g2).toList();
            if (e.compteur()) conso += e.w;
            tous.add(e);
            par.put(e.pos, e);
        }
        int n = 0;
        for (Equip s : centrales) {
            s.genre = "CENTRALE";
            s.nom = "Centrale" + (centrales.size() > 1 ? " " + ++n : "");
            tous.add(s);
            par.put(s.pos, s);
        }
        for (var g : groupe.entrySet()) par.put(g.getKey(), g.getValue());
        for (Equip e : tous) {
            Equip u = e.up == 0 ? null : par.get(e.up);
            if (u != null) u.enfants.add(e);
        }
        tous.sort(Comparator.comparing(ReseauPc::ordre));
        for (Equip e : tous) e.enfants.sort(Comparator.comparing(ReseauPc::ordre));
        if (t.contains("wires")) {
            fils = new ArrayList<>();
            for (Tag g : t.getList("wires", Tag.TAG_LONG_ARRAY)) fils.add(((LongArrayTag) g).getAsLongArray());
        }
        incidents = t.getList("log", Tag.TAG_COMPOUND).stream().map(g -> (CompoundTag) g).toList();
        note(-1, prod);
        note(-2, conso);
        for (Equip e : tous) note(e.pos, e.w);
        if (choisi != 0 && !par.containsKey(choisi)) choisi = 0;
    }

    /** « Appartement 10 » après « Appartement 9 ». */
    private static String ordre(Equip e) { return java.util.regex.Pattern.compile("\\d+").matcher(e.nom.toLowerCase()).replaceAll(r -> "0".repeat(Math.max(0, 9 - r.group().length())) + r.group()); }

    private void note(long k, double w) {
        ArrayDeque<Float> d = passe.computeIfAbsent(k, x -> new ArrayDeque<>());
        d.add((float) w);
        if (d.size() > POINTS) d.poll();
    }

    private double dernier(long k) {
        ArrayDeque<Float> d = passe.get(k);
        return d == null || d.isEmpty() ? 0 : d.peekLast();
    }

    private void prends(Equip e) {
        choisi = e.pos;
        sur = false;
        fiche.zero();
        nom.value = e.centrale() ? "" : e.nom;
        prix.value = String.format("%.2f", e.prix / 100.0);
        quota.value = String.valueOf(Math.round(e.quota / 1000));
    }

    // ================================================================ dessin

    static String watts(double w) {
        double a = Math.abs(w);
        return a >= 1e6 ? String.format("%.2f MW", w / 1e6) : a >= 9950 ? String.format("%.0f kW", w / 1000) : a >= 995 ? String.format("%.1f kW", w / 1000) : Math.round(w) + " W";
    }

    private static String kwh(double wh) { return String.format(wh >= 1e6 ? "%,.0f kWh" : "%,.1f kWh", wh / 1000); }

    private static String euros(Equip e) { return String.format("%,.2f €", e.depuis / 1000 * e.prix / 100); }

    private static int feuilles(Equip e, int fond) {
        if (e.compteur()) return 1;
        int n = 0;
        if (fond < 12) for (Equip o : e.enfants) n += feuilles(o, fond + 1);
        return n;
    }

    @Override
    protected void fond(Crayon c) {
        v.x = X + 12;
        v.y = Y + 150;
        v.w = W - 24 - 404;
        v.h = H - 162;
        if (refuse || onglet >= 2) return;
        if (onglet == 1) {
            c.trait(new float[]{v.x, v.y + v.h / 2, v.x + v.w, v.y + v.h / 2}, v.h, PANNEAU);
            c.cadre(v.x, v.y, v.w, v.h);
            schema(c);
            c.fin();
            return;
        }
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
        c.trait(new float[]{v.x, v.y + v.h / 2, v.x + v.w, v.y + v.h / 2}, v.h, 0x78080C14); // la carte s'efface derrière le réseau
        for (int p = 0; p < 2; p++) for (long[] f : fils) {
            float[] a = bout(f[0]), b = bout(f[1]);
            boolean ligne = f[3] == 0, vif = f[2] == 1;
            float e = ligne ? 4 : 3;
            if (p == 0) c.trait(new float[]{a[0], a[1], b[0], b[1]}, e + 5, vif ? 0x40FFC83D : 0x50000000);
            else c.trait(new float[]{a[0], a[1], b[0], b[1]}, e, vif ? ligne ? HAUTE : 0xFFD99A2B : 0xFF59657A);
        }
        for (int p = 0; p < 2; p++) for (Equip e : tous) {
            Equip u = e.up == 0 ? null : par.get(e.up);
            if (u == null || e.compteur() && v.ppb < .5f && choisi != u.pos) continue;
            float[] l = {v.ex(u.x), v.ez(u.z), v.ex(e.x), v.ez(e.z)};
            boolean vif = u.alimente();
            if (p == 0) c.trait(l, e.compteur() ? 5 : 8, 0x90080C14);
            else c.trait(l, e.compteur() ? 2 : 3.5f, vif ? u.teinte() : 0xFF59657A);
        }
        c.fin();
    }

    /** Bout d'une ligne : la centrale si c'est une source, sinon sa place. */
    private float[] bout(long p) {
        Equip e = par.get(p);
        return e != null ? new float[]{v.ex(e.x), v.ez(e.z)} : new float[]{v.ex(BlockPos.getX(p)), v.ez(BlockPos.getZ(p))};
    }

    private void centre() {
        double x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
        for (Equip e : tous) {
            x0 = Math.min(x0, e.x);
            x1 = Math.max(x1, e.x);
            z0 = Math.min(z0, e.z);
            z1 = Math.max(z1, e.z);
        }
        if (x1 >= x0) v.cadre(x0, z0, x1, z1);
    }

    @Override
    protected void dessine() {
        if (onglet < 2 && !refuse) {
            t.rect(X, Y, W, v.y - Y, FOND);
            t.rect(X, v.y, 12, v.h, FOND);
            t.rect(v.x + v.w, v.y, X + W - v.x - v.w, v.h, FOND);
            t.rect(X, v.y + v.h, W, Y + H - v.y - v.h + 1, FOND);
        } else t.rect(X, Y, W, H, FOND);
        t.rond(X + 14, Y + 14, 40, 40, 11, 0xFFFBBF24, 0xFFD9660B);
        t.icone("eclair", X + 34, Y + 34, 25, 2.4f, 0xFFFFFFFF);
        t.texte("Réseau électrique", X + 66, Y + 34, 26, 600, TEXTE);
        if (refuse) {
            t.icone("eclair", X + W / 2, Y + H / 2 - 70, 70, 2, PALE);
            t.centre("Accès réservé au gestionnaire du réseau", X + W / 2, Y + H / 2, 28, 600, TEXTE);
            t.centre("Il faut appartenir à une entreprise de type Électricité, ou être administrateur.", X + W / 2, Y + H / 2 + 38, 19, 400, DOUX);
            return;
        }
        float droite = onglets("onglet", ONGLETS, onglet, X + 320, Y + 14, 40, i -> {
            onglet = i;
            table.zero();
        });
        int ouverts = 0;
        for (Equip e : tous) if (e.coupe.equals("main") || e.coupe.equals("quota") || !e.circuits.isEmpty()) ouverts++;
        if (ouverts > 0) { // équipements coupés en ce moment
            t.disque(droite - 8, Y + 16, 13, ROUGE);
            t.centre(ouverts > 99 ? "99" : String.valueOf(ouverts), droite - 8, Y + 16, 14, 600, 0xFFFFFFFF);
        }
        pastille(recu ? "En direct" : "Connexion…", X + W - 14, Y + 34, recu ? VERT : ORANGE);
        chiffres();
        if (onglet == 0) carte();
        else if (onglet == 1) boites();
        else if (onglet == 2) compteurs();
        else incidents();
        panneauDroit();
    }

    /** Production, consommation et état général. */
    private void chiffres() {
        double prod = dernier(-1), conso = dernier(-2), max = 0, du = 0;
        int n = 0, ok = 0;
        for (Equip e : tous) {
            if (e.centrale()) max += e.max;
            if (!e.compteur()) continue;
            n++;
            if (e.alimente()) ok++;
            du += e.depuis / 1000 * e.prix / 100;
        }
        float w = (W - 24 - 3 * 12) / 4, y = Y + 66;
        chiffre(0, "Production", watts(prod), "sur " + watts(max) + " possibles", HAUTE, max <= 0 ? 0 : prod / max, w, y);
        chiffre(1, "Consommation", watts(conso), prod > 0 ? Math.round(Math.min(100, conso / prod * 100)) + " % de la production" : "aucune production", BLEU, max <= 0 ? 0 : conso / max, w, y);
        chiffre(2, "Logements alimentés", ok + " / " + n, n == ok ? "tout va bien" : n - ok + " sans courant", ok == n ? VERT : ORANGE, n == 0 ? 0 : ok / (double) n, w, y);
        chiffre(3, "À facturer", String.format("%,.2f €", du), "depuis les derniers relevés", 0xFF14B8A6, -1, w, y);
    }

    private void chiffre(int i, String titre, String valeur, String note, int couleur, double part, float w, float y) {
        float x = X + 12 + i * (w + 12);
        panneau(x, y, w, 72);
        t.rond(x + 12, y + 14, 5, 44, 2.5f, couleur);
        t.texte(titre, x + 28, y + 20, 16, 500, DOUX);
        t.texte(valeur, x + 28, y + 47, 26, 600, TEXTE);
        float l = x + 38 + t.largeur(valeur, 26, 600);
        t.texte(t.coupe(note, 15, 400, x + w - 14 - l), l, y + 49, 15, 400, PALE);
        if (part >= 0) jauge(x + w - 112, y + 17, 98, 6, part, couleur);
    }

    // ================================================================ carte

    private void carte() {
        t.entre(v.x, v.y, v.w, v.h);
        for (Equip e : tous) { // le courant qui avance vers ce qu'il alimente
            Equip u = e.up == 0 ? null : par.get(e.up);
            if (u == null || !u.alimente() || e.w < 1 || e.compteur() && v.ppb < .5f) continue;
            float x0 = v.ex(u.x), y0 = v.ez(u.z), x1 = v.ex(e.x), y1 = v.ez(e.z), l = (float) Math.hypot(x1 - x0, y1 - y0);
            for (float d = ui.temps * 46 % 60; d < l; d += 60) t.disque(x0 + (x1 - x0) * d / l, y0 + (y1 - y0) * d / l, e.compteur() ? 2.5f : 4, 0xFFFFFFFF);
        }
        for (int p = 0; p < 2; p++) for (Equip e : tous) if (e.compteur() == (p == 0)) marque(e);
        t.sort();
        icone("zoom+", "plus", v.x + v.w - 34, v.y + 34, 20, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1.5));
        icone("zoom-", "moins", v.x + v.w - 34, v.y + 80, 20, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1 / 1.5));
        icone("tout", "cible", v.x + v.w - 34, v.y + 126, 20, TEXTE, this::centre);
        float lx = v.x + 14, ly = v.y + v.h - 46;
        String[] noms = {"Ligne haute tension", "Centrale", "Poste", "TGBT", "Compteur"};
        int[] cs = {HAUTE, 0xFFF59E0B, 0xFF3B82F6, 0xFFA855F7, 0xFF14B8A6};
        float ll = 8;
        for (String s : noms) ll += 44 + t.largeur(s, 16, 500);
        t.rond(lx, ly, ll, 34, 10, 0xD80B0F16);
        lx += 14;
        for (int i = 0; i < noms.length; i++) {
            if (i == 0) t.rond(lx, ly + 15, 18, 4, 2, cs[0]);
            else t.disque(lx + 8, ly + 17, 6, cs[i]);
            t.texte(noms[i], lx + 24, ly + 17, 16, 500, DOUX);
            lx += 44 + t.largeur(noms[i], 16, 500);
        }
        if (recu && tous.isEmpty()) {
            t.rond(v.x + v.w / 2 - 280, v.y + v.h / 2 - 46, 560, 92, 14, 0xE80B0F16);
            t.centre("Aucun équipement dans ce monde", v.x + v.w / 2, v.y + v.h / 2 - 14, 22, 600, TEXTE);
            t.centre("Pose une centrale, un poste, puis un compteur.", v.x + v.w / 2, v.y + v.h / 2 + 18, 18, 400, DOUX);
        }
    }

    private void marque(Equip e) {
        float x = v.ex(e.x), y = v.ez(e.z), r = e.compteur() ? Math.max(6, Math.min(15, 6 + v.ppb * 3)) : e.genre.equals("TGBT") ? 18 : 23;
        if (x < v.x - 60 || y < v.y - 60 || x > v.x + v.w + 60 || y > v.y + v.h + 60) return;
        boolean ici = choisi == e.pos;
        float k = ui.anim("m" + e.pos, dans(x - r, y - r, 2 * r, 2 * r));
        r *= 1 + .12f * k;
        if (ici) t.disque(x, y, r + 7, 0xFFFFFFFF);
        t.disque(x, y, r + 3, e.couleur());
        t.disque(x, y, r, Toile.melange(e.teinte(), 0xFF0B0F16, e.alimente() ? 0 : .6f));
        if (r > 9) t.icone(e.icone(), x, y, r * 1.25f, 2, 0xFFFFFFFF);
        if (!e.compteur() || ici || k > .4f || v.ppb >= 5) {
            float ey = e.genre.equals("TGBT") ? y - r - 48 : y + r + 21; // au-dessus d'un immeuble : ses compteurs sont autour
            etiquette(e.nom, x, ey, 0xFFFFFFFF);
            if (!e.compteur() || ici || k > .4f) etiquette(e.alimente() ? watts(e.w) : e.etat(), x, ey + 27, e.alimente() ? 0xFFBFD4F2 : 0xFFFFA3A3);
        }
    }

    @Override
    protected void appui(float x, float y, int bouton) {
        if (onglet == 0 && v.dans(x, y)) v.prend(x, y);
    }

    @Override public void bouge(float x, float y) { v.glisse(x, y); }

    @Override
    public void lache(float x, float y, int bouton) {
        if (!v.pose()) return;
        Equip b = null;
        double bd = 30;
        for (Equip e : tous) {
            double d = Math.hypot(v.ex(e.x) - x, v.ez(e.z) - y) + (e.compteur() ? 6 : 0);
            if (d < bd) {
                bd = d;
                b = e;
            }
        }
        if (b == null) choisi = 0;
        else prends(b);
    }

    @Override
    public void molette(float x, float y, double d) {
        if (x > v.x + v.w) fiche.molette(d);
        else if (onglet == 0) {
            if (v.dans(x, y)) v.zoome(x, y, d > 0 ? 1.25 : .8);
        } else table.molette(d);
    }

    // ================================================================ schéma

    private static final float LIGNE = 66, BOITE = 52;

    /** Une boîte du schéma : équipement, colonne, hauteur. */
    private record Boite(Equip e, int col, float y) {}

    private List<Boite> plan() {
        List<Boite> l = new ArrayList<>();
        float[] bas = {0};
        for (Equip e : tous) if (e.genre.equals("POSTE") && racine(e)) range(e, l, bas, 0);
        for (Equip e : tous) if (e.genre.equals("TGBT") && racine(e)) range(e, l, bas, 0);
        for (Equip e : tous) if (e.compteur() && racine(e)) range(e, l, bas, 0);
        float h = Math.max(bas[0], LIGNE), y = Math.max(0, h / 2 - tous.stream().filter(Equip::centrale).count() * LIGNE / 2);
        for (Equip e : tous) if (e.centrale()) {
            l.add(new Boite(e, 0, y));
            y += LIGNE;
        }
        return l;
    }

    private boolean racine(Equip e) { return e.up == 0 || !par.containsKey(e.up); }

    private float range(Equip e, List<Boite> l, float[] bas, int fond) {
        float y0 = -1, y1 = 0;
        if (fond < 12) for (Equip o : e.enfants) {
            float y = range(o, l, bas, fond + 1);
            if (y0 < 0) y0 = y;
            y1 = y;
        }
        float y;
        if (y0 < 0) {
            y = bas[0];
            bas[0] += LIGNE;
        } else y = (y0 + y1) / 2;
        l.add(new Boite(e, e.genre.equals("POSTE") ? 1 : e.genre.equals("TGBT") ? 2 : 3, y));
        return y;
    }

    private float col() { return (v.w - 40) / 4; }
    private float bx(int c) { return v.x + 20 + c * col(); }
    private float bl() { return col() - 44; }

    private void schema(Crayon c) {
        List<Boite> l = plan();
        Map<Long, Boite> ou = new HashMap<>();
        for (Boite b : l) ou.put(b.e.pos, b);
        float haut = v.y + 56 - table.pos + BOITE / 2;
        for (Boite b : l) {
            List<Boite> de = new ArrayList<>();
            if (!racine(b.e)) de.add(ou.get(b.e.up));
            else if (!b.e.centrale() && b.e.volts > 100) for (Boite s : l) if (s.e.centrale() && s.e.max > 0 && s.e.reseaux.containsAll(b.e.reseaux)) de.add(s);
            for (Boite a : de) {
                if (a == null) continue;
                float x0 = bx(a.col) + bl(), y0 = haut + a.y, x1 = bx(b.col), y1 = haut + b.y, mx = x0 + 22;
                boolean vif = a.e.alimente() && (b.e.volts > 100 || b.e.centrale());
                float[] p = new float[34];
                for (int i = 0; i <= 16; i++) { // une courbe douce, puis tout droit
                    float k = i / 16f, s = k * k * (3 - 2 * k);
                    p[i * 2] = x0 + (Math.min(x1, mx + 22) - x0) * k;
                    p[i * 2 + 1] = y0 + (y1 - y0) * s;
                }
                c.trait(p, 3, vif ? a.e.centrale() ? HAUTE : a.e.teinte() : 0xFF3A4658);
                c.trait(new float[]{p[32], y1, x1, y1}, 3, vif ? a.e.centrale() ? HAUTE : a.e.teinte() : 0xFF3A4658);
            }
        }
    }

    private void boites() {
        t.entre(v.x, v.y, v.w, v.h);
        List<Boite> l = plan();
        float haut = v.y + 56 - table.pos, w = bl(), fin = 0;
        for (Boite b : l) {
            Equip e = b.e;
            float x = bx(b.col), y = haut + b.y;
            fin = Math.max(fin, b.y + LIGNE);
            if (y < v.y - 60 || y > v.y + v.h) continue;
            float k = ui.anim("s" + e.pos, ui.zone("s" + e.pos, x, y, w, BOITE, () -> prends(e)));
            t.rond(x, y, w, BOITE, 11, choisi == e.pos ? 0xFFFFFFFF : Toile.melange(BORD, Toile.melange(BORD, TEXTE, .22f), k));
            t.rond(x + 1.5f, y + 1.5f, w - 3, BOITE - 3, 10, Toile.melange(CARTE, CARTE2, k));
            t.rond(x + 8, y + 9, 34, 34, 9, Toile.melange(e.teinte(), 0xFF0B0F16, e.alimente() ? 0 : .6f));
            t.icone(e.icone(), x + 25, y + 26, 22, 2, 0xFFFFFFFF);
            t.texte(t.coupe(e.nom, 17, 600, w - 78), x + 52, y + 17, 17, 600, TEXTE);
            t.texte(t.coupe(e.alimente() ? watts(e.w) : e.etat(), 15, 400, w - 78), x + 52, y + 37, 15, 400, e.alimente() ? DOUX : ROUGE);
            t.disque(x + w - 14, y + 17, 5, e.couleur());
        }
        t.rect(v.x, v.y, v.w, 44, CARTE);
        String[] c = {"Centrales", "Postes", "TGBT", "Compteurs"};
        for (int i = 0; i < 4; i++) t.texte(c[i], bx(i), v.y + 22, 18, 600, DOUX);
        t.sort();
        ui.defile("table", table, v.x + v.w - 12, v.y + 50, v.h - 60, fin + 20);
        if (recu && l.isEmpty()) t.centre("Aucun équipement dans ce monde", v.x + v.w / 2, v.y + v.h / 2, 20, 500, DOUX);
    }

    // ================================================================ compteurs

    private void compteurs() {
        champ("cherche", null, cherche, v.x, v.y, 360);
        String q = cherche.value.strip().toLowerCase();
        List<Equip> l = new ArrayList<>();
        for (Equip e : tous) {
            Equip u = par.get(e.up);
            if (e.compteur() && (q.isEmpty() || (e.nom + " " + (u == null ? "" : u.nom)).toLowerCase().contains(q))) l.add(e);
        }
        float w = v.w, haut = v.y + 100, bas = v.y + v.h;
        float[] c = {v.x + 44, v.x + w * .30f, v.x + w * .50f, v.x + w * .68f, v.x + w * .82f};
        String[] n = {"Logement", "Alimenté par", "Puissance", "Relevé", "Montant"};
        t.rond(v.x, v.y + 54, w, 38, 10, CARTE);
        for (int i = 0; i < 5; i++) t.texte(n[i], c[i], v.y + 73, 17, 600, DOUX);
        t.entre(v.x, haut, w, bas - haut);
        ui.defile("table", table, v.x + w - 10, haut, bas - haut, l.size() * 52);
        for (int i = 0; i < l.size(); i++) {
            Equip e = l.get(i), u = par.get(e.up);
            float y = haut + i * 52 - table.pos;
            if (y > bas || y < haut - 52) continue;
            float k = ui.anim("l" + e.pos, ui.zone("l" + e.pos, v.x, y, w - 16, 48, () -> prends(e)));
            t.rond(v.x, y, w - 16, 48, 10, choisi == e.pos ? SELECT : Toile.melange(PANNEAU, CARTE2, k));
            t.disque(v.x + 22, y + 24, 6, e.couleur());
            t.texte(t.coupe(e.nom, 19, 600, c[1] - c[0] - 14), c[0], y + 24, 19, 600, TEXTE);
            t.texte(t.coupe(u == null ? "La ligne" : u.nom, 17, 400, c[2] - c[1] - 14), c[1], y + 24, 17, 400, DOUX);
            t.texte(e.alimente() ? watts(e.w) : t.coupe(e.etat(), 17, 400, c[3] - c[2] - 12), c[2], y + 17, 17, 500, e.alimente() ? TEXTE : ROUGE);
            jauge(c[2], y + 33, (c[3] - c[2]) * .7f, 5, e.charge(), e.couleur());
            t.texte(kwh(e.depuis), c[3], y + 24, 17, 400, TEXTE);
            t.texte(euros(e), c[4], y + 24, 17, 600, 0xFF14B8A6);
        }
        t.sort();
        if (l.isEmpty()) t.centre("Aucun compteur", v.x + w / 2, haut + 70, 20, 400, DOUX);
    }

    // ================================================================ incidents

    /** Ce disjoncteur est-il encore coupé ? */
    private boolean ouvert(CompoundTag i) {
        Equip e = par.get(i.getLong("p"));
        int c = i.getInt("c");
        if (e == null || e.centrale() || i.getString("k").equals("cable")) return false;
        if (i.getString("k").equals("quota")) return e.coupe.equals("quota");
        return c < 0 ? e.coupe.equals("main") || e.coupe.equals("remote") : e.circuits.stream().anyMatch(o -> o.getInt("c") == c);
    }

    private void arme(long pos, int c) { demande(c < 0 ? "cut" : "arme", pos, c < 0 ? 1 : c, false); }

    private void incidents() {
        t.entre(v.x, v.y, v.w, v.h);
        ui.defile("table", table, v.x + v.w - 10, v.y, v.h, incidents.size() * 112);
        java.util.Set<String> vus = new java.util.HashSet<>(); // seule la dernière coupure d'un disjoncteur peut être encore ouverte
        for (int n = 0; n < incidents.size(); n++) {
            CompoundTag i = incidents.get(n);
            long pos = i.getLong("p");
            int c = i.getInt("c");
            boolean ouvert = vus.add(pos + "/" + c) && ouvert(i);
            float y = v.y + n * 112 - table.pos, w = v.w - 18, x = v.x;
            if (y > v.y + v.h || y < v.y - 112) continue;
            String k = i.getString("k");
            int teinte = !ouvert ? PALE : k.equals("main") || k.equals("distance") ? BLEU : k.equals("quota") ? ORANGE : ROUGE;
            t.rond(x, y, w, 104, 12, BORD);
            t.rond(x + 1, y + 1, w - 2, 102, 11, PANNEAU);
            t.rond(x + 10, y + 16, 5, 72, 2.5f, teinte);
            t.rond(x + 30, y + 28, 48, 48, 13, Toile.voile(teinte, .18f));
            t.icone(switch (k) { case "main", "distance" -> "personne"; case "quota" -> "amende"; case "cable" -> "croix"; case "abonnement", "general" -> "immeuble"; default -> "eclair"; }, x + 54, y + 52, 27, 2, teinte);
            Equip e = par.get(pos);
            Equip u = e == null || e.up == 0 ? null : par.get(e.up);
            float tw = w - 116 - (ouvert ? 270 : 150);
            String qui = (e == null ? i.getString("n") : e.nom) + (c < 0 ? "" : " · " + circuit(e, c, i));
            t.texte(t.coupe(qui, 19, 600, tw), x + 96, y + 26, 19, 600, TEXTE);
            t.texte(t.coupe(i.getString("t"), 17, 500, tw), x + 96, y + 51, 17, 500, ouvert ? teinte : DOUX);
            t.texte(t.coupe(i.getString("d") + (u == null ? "" : (i.getString("d").isEmpty() ? "" : " · ") + "alimenté par " + u.nom), 15, 400, tw), x + 96, y + 76, 15, 400, DOUX);
            t.droite(com.minephone.client.pc.Jeu.dateHeure(i.getLong("ts")), x + w - 20, y + 24, 15, 400, PALE);
            if (e != null) bouton("iv" + n, "Voir", x + w - (ouvert ? 218 : 104), y + 46, 84, 40, 1, () -> {
                prends(e);
                montre(e);
            });
            if (ouvert) bouton("ia" + n, k.equals("quota") ? "Relever" : "Réarmer", x + w - 126, y + 46, 106, 40, 0, () -> {
                if (k.equals("quota")) demande("index", pos, 0, false);
                else arme(pos, c);
            });
            else if (e == null) t.droite("Réparer sur place", x + w - 20, y + 66, 15, 500, DOUX);
        }
        t.sort();
        if (incidents.isEmpty()) {
            t.icone("coche", v.x + v.w / 2, v.y + v.h / 2 - 50, 64, 2, VERT);
            t.centre("Aucune coupure", v.x + v.w / 2, v.y + v.h / 2 + 14, 24, 600, TEXTE);
        }
    }

    private static String circuit(Equip e, int c, CompoundTag i) {
        if (e != null) for (CompoundTag o : e.circuits) if (o.getInt("c") == c) return o.getString("n");
        return i.getString("cn").isEmpty() ? "Circuit " + (c + 1) : i.getString("cn");
    }

    // ================================================================ panneau de droite

    private void panneauDroit() {
        float x = X + W - 12 - 392, y = v.y, w = 392, ix = x + 18, iw = w - 36;
        panneau(x, y, w, v.h);
        t.entre(x, y + 6, w, v.h - 12);
        float cy = y + 16 - fiche.pos, debut = cy;
        Equip e = par.get(choisi);
        cy = e == null || choisi == 0 ? general(ix, cy, iw) : fiche(e, ix, cy, iw);
        t.sort();
        ui.defile("fiche", fiche, x + w - 10, y + 10, v.h - 20, cy - debut + 24);
    }

    /** Courbe des dernières minutes. */
    private float courbe(long k, int couleur, double plafond, float x, float y, float w, float h) {
        t.rond(x, y, w, h, 10, sombre ? CHAMP : CARTE);
        ArrayDeque<Float> d = passe.get(k);
        if (d == null || d.isEmpty()) return y + h + 14;
        float max = 1;
        for (float f : d) max = Math.max(max, f);
        max *= 1.15f;
        if (plafond > 0 && plafond < max) t.rect(x + 8, (float) (y + h - 8 - (h - 34) * plafond / max), w - 16, 1.5f, 0x90EF4444);
        float pas = (w - 16) / POINTS, px = x + w - 8 - d.size() * pas;
        int i = 0;
        for (float f : d) {
            float ph = Math.max(0, f) / max * (h - 34), g0 = Math.round((px + i * pas) * t.u) / t.u, l = Math.round((px + ++i * pas) * t.u) / t.u - g0; // au pixel près : ni trou ni recouvrement
            if (l <= 0) continue;
            t.degrade(g0, y + h - 8 - ph, l, ph, Toile.voile(couleur, .55f), Toile.voile(couleur, .06f), Toile.voile(couleur, .06f), Toile.voile(couleur, .55f));
            t.rect(g0, y + h - 9 - ph, l, 2, couleur);
        }
        t.texte("4 dernières minutes", x + 10, y + 14, 14, 400, PALE);
        t.droite("max " + watts(max / 1.15f), x + w - 10, y + 14, 14, 400, PALE);
        return y + h + 14;
    }

    private float general(float x, float y, float w) {
        titre("Vue d'ensemble", x, y + 14);
        y = section("Production", x, y + 40, w);
        y = courbe(-1, HAUTE, 0, x, y, w, 110);
        y = section("Consommation", x, y, w);
        y = courbe(-2, BLEU, 0, x, y, w, 110);
        y = section("À surveiller", x, y, w);
        int n = 0;
        for (Equip e : tous) {
            if (e.couleur() == VERT || ++n > 30) continue;
            float k = ui.anim("a" + e.pos, ui.zone("a" + e.pos, x, y, w, 46, () -> prends(e)));
            t.rond(x, y, w, 46, 10, Toile.melange(CARTE, CARTE2, k));
            t.disque(x + 18, y + 23, 6, e.couleur());
            t.texte(t.coupe(e.nom, 18, 600, w - 190), x + 34, y + 23, 18, 600, TEXTE);
            t.droite(e.etat(), x + w - 12, y + 23, 16, 400, e.couleur() == PALE ? DOUX : e.couleur());
            y += 52;
        }
        if (n == 0) y = texte("Rien à signaler. Clique sur un équipement pour voir le détail.", x, y, w, DOUX);
        return y;
    }

    private float ligne(String nom, String valeur, float x, float y, float w) {
        t.texte(nom, x, y + 13, 18, 400, DOUX);
        t.droite(t.coupe(valeur, 18, 600, w - t.largeur(nom, 18, 400) - 16), x + w, y + 13, 18, 600, TEXTE);
        return y + 30;
    }

    private float fiche(Equip e, float x, float y, float w) {
        t.rond(x, y, 46, 46, 12, e.teinte());
        t.icone(e.icone(), x + 23, y + 23, 28, 2, 0xFFFFFFFF);
        t.texte(t.coupe(e.nom, 23, 600, w - 104), x + 60, y + 13, 23, 600, TEXTE);
        t.texte(e.quoi() + " · " + e.x + ", " + e.z, x + 60, y + 37, 16, 400, DOUX);
        icone("ferme", "croix", x + w - 18, y + 18, 18, DOUX, () -> choisi = 0);
        y += 60;
        t.rond(x, y, w, 34, 9, Toile.voile(e.couleur(), .16f));
        t.centre(e.etat(), x + w / 2, y + 17, 18, 600, e.couleur() == PALE ? DOUX : e.couleur());
        y += 48;
        t.texte(watts(e.w), x, y + 14, 28, 600, TEXTE);
        t.droite((e.centrale() ? "sur " : "disponible : ") + watts(e.limite()), x + w, y + 16, 17, 400, DOUX);
        jauge(x, y + 36, w, 8, e.charge(), e.charge() > .9 ? ORANGE : e.teinte());
        y = courbe(e.pos, e.teinte(), e.centrale() ? 0 : e.limite(), x, y + 56, w, 104);
        if (e.centrale()) {
            y = ligne("Sources", String.valueOf(e.sources), x, y, w);
            if (e.reserve >= 0) y = ligne("Batteries", Math.round(e.reserve * 100) + " %", x, y, w);
            bouton("voir", "Voir sur la carte", x, y + 6, w, 42, 1, () -> montre(e));
            return y + 58;
        }
        Equip u = par.get(e.up);
        y = ligne("Alimenté par", u == null ? "La ligne" : u.nom, x, y, w);
        y = ligne("Tension", Math.round(e.volts) + " V", x, y, w);
        if (!e.compteur()) y = ligne("Logements derrière", String.valueOf(feuilles(e, 0)), x, y, w);
        y = ligne("Total distribué", kwh(e.wh), x, y, w) + 6;
        for (CompoundTag c : e.circuits) { // circuits à réarmer
            int n = c.getInt("c");
            t.rond(x, y, w, 62, 10, Toile.voile(ORANGE, .16f));
            t.texte(t.coupe(c.getString("n") + " disjoncté", 18, 600, w - 140), x + 14, y + 21, 18, 600, TEXTE);
            t.texte(String.format("%.1f A sur %d A", c.getDouble("pk"), c.getInt("a")), x + 14, y + 44, 15, 400, DOUX);
            bouton("arme" + n, "Réarmer", x + w - 112, y + 11, 100, 40, 0, () -> arme(e.pos, n));
            y += 70;
        }
        for (CompoundTag i : incidents) if (i.getLong("p") == e.pos && i.getInt("c") < 0) { // cause de la dernière coupure générale
            if (ouvert(i)) y = texte(i.getString("t") + (i.getString("d").isEmpty() ? "" : ". " + i.getString("d")), x, y, w, ROUGE) + 6;
            break;
        }
        // Coupure, en deux temps
        boolean marche = e.coupe.isEmpty() || e.coupe.equals("quota");
        int n = feuilles(e, 0);
        if (!marche) bouton("remet", "Remettre le courant", x, y, w, 46, 0, () -> demande("cut", 1, false));
        else if (!sur) bouton("coupe", "Couper le courant", x, y, w, 46, 2, () -> sur = true);
        else {
            bouton("oui", e.compteur() ? "Couper ce logement" : "Couper " + n + (n > 1 ? " logements" : " logement"), x, y, w - 112, 46, 2, () -> {
                sur = false;
                demande("cut", 0, false);
            });
            bouton("non", "Annuler", x + w - 102, y, 102, 46, 1, () -> sur = false);
        }
        y += 58;
        bouton("voir", "Voir sur la carte", x, y, w, 40, 1, () -> montre(e));
        y = section("Réglages", x, y + 54, w);
        champ("nom", "Nom", nom, x, y, w - 122);
        bouton("nomme", "Renommer", x + w - 112, y + 22, 112, 40, 1, () -> {
            CompoundTag t = new CompoundTag();
            t.putString("op", "title");
            t.putLong("p", choisi);
            t.putString("n", nom.value);
            m.envoie(t);
        });
        y += 74;
        if (!e.compteur()) {
            int[] r = e.genre.equals("TGBT") ? Panel.TGBT_RATINGS : Panel.POSTE_RATINGS;
            List<String> l = new ArrayList<>();
            int ici = -1;
            for (int i = 0; i < r.length; i++) {
                l.add(r[i] + " A  (" + watts(r[i] * 230.0) + ")");
                if (r[i] == e.amps) ici = i;
            }
            return choix("calibre", "Disjoncteur général", l, ici, x, y, w, i -> demande("limit", r[i], false));
        }
        List<String> l = new ArrayList<>();
        int ici = -1;
        for (int i = 0; i < Panel.ABONNEMENTS.length; i++) {
            l.add(Panel.ABONNEMENTS[i] + " kVA");
            if (Math.round(Panel.ABONNEMENTS[i] * 1000 / 230.0) == e.amps) ici = i;
        }
        y = choix("abo", "Puissance souscrite", l, ici, x, y, w, i -> demande("limit", Panel.ABONNEMENTS[i], false)) + 8;
        float d = (w - 12) / 2;
        champ("prix", "Prix du kWh (€)", prix, x, y, d);
        y = champ("quota", "Limite (kWh, 0 : aucune)", quota, x + d + 12, y, d);
        bouton("regle", "Appliquer", x, y + 4, w, 42, 0, () -> {
            double p = nombre(prix.value), q = nombre(quota.value);
            if (p >= 0) demande("price", Math.round(p * 100), false);
            if (q >= 0) demande("quota", q, false);
        });
        y = section("Relevé", x, y + 62, w);
        y = ligne("Depuis le dernier relevé", kwh(e.depuis), x, y, w);
        y = ligne("Montant", euros(e), x, y, w);
        if (e.quota > 0) {
            jauge(x, y + 4, w, 8, e.depuis / e.quota, e.depuis >= e.quota ? ROUGE : BLEU);
            y += 24;
        }
        bouton("releve", "Nouveau relevé", x, y + 4, w, 42, 1, () -> demande("index", 0, false));
        return y + 56;
    }

    private static double nombre(String s) {
        try {
            return Double.parseDouble(s.strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void montre(Equip e) {
        onglet = 0;
        cadree = true;
        v.cx = e.x;
        v.cz = e.z;
        v.ppb = Math.max(v.ppb, 3);
    }
}
