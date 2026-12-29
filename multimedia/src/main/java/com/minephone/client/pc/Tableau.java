package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Tableau de bord des administrateurs : joueurs, métiers, argent en circulation et incidents, en direct. */
public final class Tableau extends Planche {
    private static final String[] ONGLETS = {"Ensemble", "Joueurs", "Métiers", "Argent", "Incidents", "Bugs"};
    private static final int VERT = 0xFF22C55E, ORANGE = 0xFFF59E0B, ROUGE = 0xFFEF4444, VIOLET = 0xFFA855F7, EAU = 0xFF38BDF8;
    private static final DateTimeFormatter QUAND = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());

    private final Consumer<CompoundTag> serveur;
    private CompoundTag d;
    private int onglet, tics;
    private final Ui.Defile liste = new Ui.Defile();
    private final PcField cherche = new PcField("Rechercher…").max(40), reponse = new PcField("Réponse au joueur (facultatif)").max(200);
    private long bug;

    public Tableau(Consumer<CompoundTag> serveur) {
        this.serveur = serveur;
        demande("tableau_sync");
    }

    private void demande(String a) {
        CompoundTag t = new CompoundTag();
        t.putString("a", a);
        serveur.accept(t);
    }

    public void recoit(CompoundTag t) { d = t; }

    @Override public void tic() { if (++tics % 60 == 0 && (d == null || !d.getBoolean("refus"))) demande("tableau_sync"); }
    @Override public void molette(float x, float y, double k) { if (!moletteMenu(k)) liste.molette(k); }

    private List<CompoundTag> l(String k) { return d.getList(k, Tag.TAG_COMPOUND).stream().map(x -> (CompoundTag) x).toList(); }

    static String euros(long c) { return String.format("%,.2f €", c / 100.0); }

    @Override
    protected void dessine() {
        t.rect(X, Y, W, H, FOND);
        tuile(t, "graphismes", 0xFF6366F1, 0xFF4338CA, X + 14, Y + 14, 40);
        t.texte("Tableau de bord", X + 66, Y + 34, 26, 600, TEXTE);
        if (d == null || d.getBoolean("refus")) {
            t.centre(d == null ? "Connexion…" : "Accès réservé aux administrateurs", X + W / 2, Y + H / 2, 28, 600, d == null ? DOUX : TEXTE);
            return;
        }
        long neufs = l("bugs").stream().filter(b -> b.getString("statut").equals("Nouveau")).count();
        if (neufs > 0) pastille(neufs + (neufs > 1 ? " nouveaux bugs" : " nouveau bug"), X + W - 14, Y + 34, ROUGE);
        onglets("onglet", ONGLETS, onglet, X + 300, Y + 14, 40, i -> {
            onglet = i;
            liste.zero();
        });
        float y = Y + 72, h = H - 84;
        switch (onglet) {
            case 1 -> joueurs(X + 12, y, W - 24, h);
            case 2 -> metiers(X + 12, y, W - 24, h);
            case 3 -> argent(X + 12, y, W - 24, h);
            case 4 -> incidents(X + 12, y, W - 24, h, l("incidents"));
            case 5 -> bugs(X + 12, y, W - 24, h);
            default -> ensemble(X + 12, y, W - 24, h);
        }
    }

    private void chiffre(int i, int n, String titre, String valeur, String note, int couleur, float x0, float y, float larg) {
        float w = (larg - 12 * (n - 1)) / n, x = x0 + i * (w + 12);
        panneau(x, y, w, 96);
        t.rond(x + 12, y + 16, 5, 64, 2.5f, couleur);
        t.texte(titre, x + 28, y + 22, 16, 500, DOUX);
        t.texte(t.coupe(valeur, 28, 600, w - 40), x + 28, y + 50, 28, 600, TEXTE);
        t.texte(t.coupe(note, 15, 400, w - 40), x + 28, y + 77, 15, 400, PALE);
    }

    private void ensemble(float x, float y, float w, float h) {
        long comptes = d.getLong("comptes"), biz = d.getLong("entreprises"), billets = d.getLong("billets");
        int n = l("joueurs").size(), postes = l("metiers").stream().mapToInt(m -> m.getInt("n")).sum();
        float ms = d.getFloat("ms");
        chiffre(0, 4, "Joueurs connectés", n + " / " + d.getInt("places"), d.getInt("nbComptes") + " comptes en banque", BLEU, x, y, w);
        chiffre(1, 4, "Joueurs avec un métier", String.valueOf(postes), l("metiers").size() + " métiers proposés", VIOLET, x, y, w);
        chiffre(2, 4, "Argent en circulation", euros(comptes + biz + billets), "comptes, entreprises et billets", VERT, x, y, w);
        chiffre(3, 4, "Serveur", String.format("%.1f ms", ms), ms < 40 ? "tourne bien" : ms < 50 ? "chargé" : "en retard", ms < 40 ? VERT : ms < 50 ? ORANGE : ROUGE, x, y, w);
        float g = (w - 12) / 2;
        courbe(x, y + 108, g, h - 108);
        incidents(x + g + 12, y + 108, g, h - 108, l("incidents").stream().limit(12).toList());
    }

    /** Argent en banque jour après jour. */
    private void courbe(float x, float y, float w, float h) {
        panneau(x, y, w, h);
        t.texte("Argent en banque, par jour", x + 18, y + 26, 19, 600, TEXTE);
        List<CompoundTag> j = l("jours");
        if (j.size() < 2) {
            t.centre("Un point par jour réel : reviens demain.", x + w / 2, y + h / 2, 18, 400, DOUX);
            return;
        }
        long max = j.stream().mapToLong(c -> c.getLong("p") + c.getLong("e")).max().orElse(1);
        float bas = y + h - 40, haut = y + 74, pas = (w - 36) / j.size(), larg = Math.min(46, pas * .7f);
        for (int i = 0; i < j.size(); i++) {
            CompoundTag c = j.get(i);
            long v = c.getLong("p") + c.getLong("e");
            float bx = x + 18 + i * pas + (pas - larg) / 2, bh = Math.max(3, (bas - haut) * Math.max(0, v) / Math.max(1, max));
            float k = ui.anim("jour" + i, ui.zone("jour" + i, x + 18 + i * pas, haut, pas, bas - haut, null));
            t.rond(bx, bas - bh, larg, bh, Math.min(5, larg / 3), Toile.melange(BLEU, 0xFFFFFFFF, .3f * k));
            String jour = c.getString("j");
            if (i % Math.max(1, j.size() / 6) == 0 && jour.length() == 10) t.centre(jour.substring(8) + "/" + jour.substring(5, 7), bx + larg / 2, bas + 18, 14, 400, PALE);
            if (k > .5f) t.droite(jour.substring(Math.min(8, jour.length())) + "/" + (jour.length() == 10 ? jour.substring(5, 7) : "") + " : " + euros(v), x + w - 18, y + 26, 17, 600, TEXTE);
        }
        long de = j.get(0).getLong("p") + j.get(0).getLong("e"), a = j.get(j.size() - 1).getLong("p") + j.get(j.size() - 1).getLong("e");
        t.texte((a >= de ? "+" : "") + euros(a - de) + " en " + j.size() + " jours", x + 18, y + 52, 16, 400, a > de ? ORANGE : VERT);
    }

    /** Tableau : colonnes {titre, part de la largeur} ; {@code ligne} écrit la ligne i. */
    private interface Ligne { void ecris(int i, float y, float[] col); }

    private void tableau(String id, float x, float y, float w, float h, String[] titres, float[] parts, int n, String vide, Ligne ligne) {
        panneau(x, y, w, h);
        float[] col = new float[titres.length + 1];
        col[0] = x + 18;
        for (int i = 0; i < titres.length; i++) {
            col[i + 1] = col[i] + parts[i] * (w - 48);
            t.texte(titres[i], col[i], y + 22, 16, 600, DOUX);
        }
        t.rect(x + 1, y + 42, w - 2, 1, BORD);
        if (n == 0) t.centre(vide, x + w / 2, y + h / 2, 19, 400, DOUX);
        t.entre(x, y + 43, w, h - 50);
        ui.defile(id, liste, x + w - 14, y + 48, h - 60, n * 44);
        for (int i = 0; i < n; i++) {
            float ly = y + 46 + i * 44 - liste.pos;
            if (ly < y || ly > y + h) continue;
            if (i % 2 == 1) t.rect(x + 1, ly, w - 24, 44, Toile.voile(TEXTE, .03f));
            ligne.ecris(i, ly + 22, col);
        }
        t.sort();
    }

    private void c(String s, float[] col, int i, float y, int poids, int couleur) { t.texte(t.coupe(s, 18, poids, col[i + 1] - col[i] - 10), col[i], y, 18, poids, couleur); }

    private void joueurs(float x, float y, float w, float h) {
        champ("cherche", null, cherche, x, y, 320);
        String q = cherche.value.toLowerCase();
        List<CompoundTag> l = l("joueurs").stream().filter(j -> (j.getString("nom") + " " + j.getString("jeu") + " " + j.getString("metier")).toLowerCase().contains(q)).toList();
        tableau("joueurs", x, y + 52, w, h - 52, new String[]{"Joueur", "Métier", "Où", "En banque", "En poche", "Vie", "Ping"}, new float[]{.23f, .17f, .22f, .13f, .11f, .06f, .08f}, l.size(), "Personne à ce nom", (i, ly, col) -> {
            CompoundTag j = l.get(i);
            BlockPos p = BlockPos.of(j.getLong("p"));
            boolean pareil = j.getString("nom").equals(j.getString("jeu"));
            c(pareil ? j.getString("nom") : j.getString("nom") + " (" + j.getString("jeu") + ")", col, 0, ly, 600, TEXTE);
            c(j.getString("metier").isEmpty() ? "Sans emploi" : j.getString("metier"), col, 1, ly, 400, j.getString("metier").isEmpty() ? PALE : TEXTE);
            c(p.getX() + ", " + p.getY() + ", " + p.getZ() + (j.getString("dim").equals("overworld") ? "" : " · " + j.getString("dim")), col, 2, ly, 400, DOUX);
            c(euros(j.getLong("solde")), col, 3, ly, 500, TEXTE);
            c(euros(j.getLong("poche")), col, 4, ly, 400, DOUX);
            c(j.getInt("vie") / 2 + " / 10", col, 5, ly, 400, j.getInt("vie") < 7 ? ROUGE : DOUX);
            int ping = j.getInt("ping");
            c(ping + " ms", col, 6, ly, 400, ping > 200 ? ROUGE : ping > 100 ? ORANGE : DOUX);
        });
    }

    private void metiers(float x, float y, float w, float h) {
        List<CompoundTag> l = l("metiers");
        tableau("metiers", x, y, w, h, new String[]{"Métier", "Employeur", "En poste", "Connectés", "Salaire par jour"}, new float[]{.3f, .28f, .14f, .13f, .15f}, l.size(), "Aucun métier créé dans MineTravail", (i, ly, col) -> {
            CompoundTag m = l.get(i);
            c(m.getString("nom"), col, 0, ly, 600, TEXTE);
            c(m.getString("biz").isEmpty() ? "La ville" : m.getString("biz"), col, 1, ly, 400, DOUX);
            c(m.getInt("n") + (m.getInt("places") > 0 ? " / " + m.getInt("places") : ""), col, 2, ly, 500, m.getInt("n") == 0 ? PALE : TEXTE);
            c(String.valueOf(m.getInt("la")), col, 3, ly, 500, m.getInt("la") > 0 ? VERT : PALE);
            c(euros(m.getLong("salaire")), col, 4, ly, 400, DOUX);
        });
    }

    private void argent(float x, float y, float w, float h) {
        long comptes = d.getLong("comptes"), biz = d.getLong("entreprises"), billets = d.getLong("billets");
        chiffre(0, 3, "Comptes des joueurs", euros(comptes), d.getInt("nbComptes") + " comptes", BLEU, x, y, w);
        chiffre(1, 3, "Comptes des entreprises", euros(biz), l("biz").size() + " premières ci-dessous", VIOLET, x, y, w);
        chiffre(2, 3, "Billets et pièces", euros(billets), "sur les joueurs connectés seulement", VERT, x, y, w);
        float g = (w - 24) / 3, hy = y + 108, hh = h - 108;
        courbe(x, hy, g, hh);
        classement("Joueurs les plus riches", l("riches"), x + g + 12, hy, g, hh);
        classement("Entreprises les plus riches", l("biz"), x + 2 * g + 24, hy, g, hh);
    }

    private void classement(String titre, List<CompoundTag> l, float x, float y, float w, float h) {
        panneau(x, y, w, h);
        t.texte(titre, x + 18, y + 26, 19, 600, TEXTE);
        long max = Math.max(1, l.stream().mapToLong(c -> c.getLong("v")).max().orElse(1));
        for (int i = 0; i < l.size(); i++) {
            float ly = y + 62 + i * 46;
            if (ly + 30 > y + h) break;
            String v = euros(l.get(i).getLong("v"));
            t.droite(v, x + w - 18, ly, 17, 600, TEXTE);
            t.texte(t.coupe(l.get(i).getString("n"), 17, 500, w - 50 - t.largeur(v, 17, 600)), x + 18, ly, 17, 500, DOUX);
            jauge(x + 18, ly + 14, w - 36, 6, l.get(i).getLong("v") / (double) max, BLEU);
        }
        if (l.isEmpty()) t.centre("Aucun compte", x + w / 2, y + h / 2, 18, 400, DOUX);
    }

    private static int teinte(String statut) { return statut.equals("Nouveau") ? ROUGE : statut.equals("En cours") ? ORANGE : statut.equals("Corrigé") ? VERT : 0xFF94A3B8; }

    /** Bugs signalés depuis les téléphones : liste à gauche, détail et réponse à droite. */
    private void bugs(float x, float y, float w, float h) {
        List<CompoundTag> l = l("bugs");
        CompoundTag b = l.stream().filter(c -> c.getLong("id") == bug).findFirst().orElse(null);
        float d = b == null ? 0 : Math.min(520, w * .42f), g = b == null ? w : w - d - 12;
        tableau("bugs", x, y, g, h, new String[]{"Quand", "État", "Joueur", "Genre", "Description"}, b == null ? new float[]{.1f, .1f, .14f, .1f, .56f} : new float[]{.17f, .15f, .19f, .15f, .34f}, l.size(), "Aucun bug signalé", (i, ly, col) -> {
            CompoundTag e = l.get(i);
            float k = ui.anim("bug" + e.getLong("id"), ui.zone("bug" + e.getLong("id"), x + 1, ly - 22, g - 26, 44, () -> {
                bug = e.getLong("id");
                reponse.value = e.getString("reponse");
            }));
            if (k > .01f || e.getLong("id") == bug) t.rect(x + 1, ly - 22, g - 24, 44, Toile.voile(BLEU, e.getLong("id") == bug ? .22f : .1f * k));
            c(QUAND.format(Instant.ofEpochMilli(e.getLong("ts"))), col, 0, ly, 400, DOUX);
            puce(e.getString("statut"), col[1], ly, teinte(e.getString("statut")));
            c(e.getString("nom"), col, 2, ly, 600, TEXTE);
            c(e.getString("genre"), col, 3, ly, 400, DOUX);
            c(e.getString("texte"), col, 4, ly, 400, TEXTE);
        });
        if (b == null) return;
        float bx = x + g + 12, by = y + 18, bw = d - 36;
        panneau(bx, y, d, h);
        bx += 18;
        t.texte(t.coupe("N° " + b.getLong("id") + " · " + b.getString("genre"), 24, 600, bw - 50), bx, by + 14, 24, 600, TEXTE);
        icone("bug/x", "croix", bx + bw - 16, by + 14, 16, DOUX, () -> bug = 0);
        BlockPos p = BlockPos.of(b.getLong("pos"));
        by = texte(b.getString("nom") + ", " + QUAND.format(Instant.ofEpochMilli(b.getLong("ts"))), bx, by + 40, bw, DOUX);
        by = texte(p.getX() + ", " + p.getY() + ", " + p.getZ() + " (" + b.getString("dim") + "), " + b.getInt("ips") + " images/s, ping " + b.getInt("ping") + " ms, version " + b.getString("version"), bx, by, bw, PALE);
        by = texte(b.getString("texte"), bx, by + 10, bw, TEXTE) + 14;
        by = champ("bug/rep", "Réponse", reponse, bx, by, bw) + 4;
        String[] s = {"Nouveau", "En cours", "Corrigé", "Pas un bug"};
        for (int i = 0; i < 4; i++) {
            String v = s[i];
            bouton("bug/s" + i, v, bx + i % 2 * (bw / 2 + 5), by + i / 2 * 50, bw / 2 - 5, 42, v.equals(b.getString("statut")) ? 0 : 1, () -> {
                CompoundTag a = new CompoundTag();
                a.putString("a", "bug_statut");
                a.putLong("id", bug);
                a.putString("statut", v);
                a.putString("reponse", reponse.value);
                serveur.accept(a);
            });
        }
        texte("Un clic sur un état l'enregistre avec la réponse, et prévient le joueur s'il est connecté.", bx, by + 106, bw, PALE);
    }

    private void incidents(float x, float y, float w, float h, List<CompoundTag> l) {
        boolean large = w > 900;
        tableau("incidents", x, y, w, h, large ? new String[]{"Quand", "Genre", "Où", "Ce qui s'est passé", "Position"} : new String[]{"Quand", "Genre", "Ce qui s'est passé"},
                large ? new float[]{.14f, .11f, .19f, .4f, .16f} : new float[]{.2f, .18f, .62f}, l.size(), "Aucun incident", (i, ly, col) -> {
            CompoundTag e = l.get(i);
            String k = e.getString("k");
            BlockPos p = BlockPos.of(e.getLong("p"));
            c(QUAND.format(Instant.ofEpochMilli(e.getLong("ts"))), col, 0, ly, 400, DOUX);
            puce(k.equals("courant") ? "Courant" : k.equals("eau") ? "Eau" : "Urgence", col[1], ly, k.equals("courant") ? ORANGE : k.equals("eau") ? EAU : ROUGE);
            if (large) {
                c(e.getString("n"), col, 2, ly, 500, TEXTE);
                c(e.getString("t"), col, 3, ly, 400, TEXTE);
                c(p.getX() + ", " + p.getY() + ", " + p.getZ() + (e.getString("dim").equals("overworld") ? "" : " · " + e.getString("dim")), col, 4, ly, 400, DOUX);
            } else c(e.getString("n") + " : " + e.getString("t"), col, 2, ly, 400, TEXTE);
        });
    }
}
