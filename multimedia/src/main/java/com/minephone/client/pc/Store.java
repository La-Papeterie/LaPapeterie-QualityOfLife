package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Le Store de l'ordinateur : applications rangées par catégorie, à installer ou à retirer. */
public final class Store extends Planche {
    /** L'ordinateur, vu du Store. */
    public interface Poste {
        boolean installee(String id);
        void installe(String id, boolean oui);
        void ouvre(String id);
        boolean enLigne();
        boolean admin();
    }

    private static final String[][] RAYONS = {{"Accueil", "maison"}, {PcApps.PRO, "mallette"}, {"Argent", "banque"}, {"Internet", "site"}, {"Installées", "telecharge"}};
    private static final float DUREE = 1.6f;

    private final Poste p;
    private String rayon = "Accueil";
    private final PcField cherche = new PcField("Rechercher une application").max(40);
    private final Ui.Defile page = new Ui.Defile();
    /** Téléchargements en cours, de 0 à 1. */
    private final Map<String, Float> charge = new HashMap<>();

    public Store(Poste p) { this.p = p; }

    @Override
    protected void dessine() {
        for (var it = charge.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            e.setValue(e.getValue() + ui.dt / DUREE);
            if (e.getValue() < 1) continue;
            it.remove();
            p.installe(e.getKey(), true);
        }
        float menu = 300;
        t.rect(X, Y, W, H, FOND);
        t.rect(X, Y, menu, H, PANNEAU);
        t.rect(X + menu, Y, 1, H, BORD);
        t.rond(X + 22, Y + 22, 46, 46, 13, 0xFF5B8DEF, 0xFF7C3AED);
        t.icone("mallette", X + 45, Y + 45, 28, 2.2f, 0xFFFFFFFF);
        t.texte("Store", X + 82, Y + 45, 30, 600, TEXTE);
        float y = champ("cherche", null, cherche, X + 20, Y + 92, menu - 40) + 10;
        for (String[] r : RAYONS) {
            boolean ici = r[0].equals(rayon) && cherche.value.isBlank();
            float k = ui.anim("r/" + r[0], ui.zone("r/" + r[0], X + 14, y, menu - 28, 48, () -> {
                rayon = r[0];
                cherche.value = "";
                page.zero();
            })), a = ui.anim("r/" + r[0] + "/a", ici);
            t.rond(X + 14, y, menu - 28, 48, 11, Toile.melange(Toile.voile(0xFFFFFFFF, .06f * k), 0xFF2A4A7D, a));
            t.icone(r[1], X + 38, y + 24, 24, 2, ici ? 0xFF8CB8FF : DOUX);
            t.texte(r[0], X + 62, y + 24, 19, ici ? 600 : 500, Toile.melange(DOUX, TEXTE, Math.max(a, k)));
            y += 52;
        }
        contenu(X + menu + 34, Y, W - menu - 60);
    }

    private List<PcApps.App> liste() {
        List<PcApps.App> l = new ArrayList<>();
        String q = plat(cherche.value.strip());
        for (PcApps.App a : PcApps.TOUTES) {
            if (a.admin() && !p.admin()) continue;
            boolean ok = !q.isEmpty() ? plat(a.nom() + " " + a.phrase() + " " + a.cat()).contains(q) : rayon.equals("Installées") ? p.installee(a.id()) : !a.base() && (rayon.equals("Accueil") || a.cat().equals(rayon));
            if (ok) l.add(a);
        }
        return l;
    }

    private static String plat(String s) { return java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", ""); }

    private void contenu(float x, float haut, float w) {
        List<PcApps.App> l = liste();
        boolean accueil = rayon.equals("Accueil") && cherche.value.isBlank();
        int n = Math.max(1, (int) ((w + 18) / 348));
        float cw = (w - 18 * (n - 1)) / n, ch = 206;
        t.entre(x - 6, haut, w + 32, H);
        float y = haut + 26 - page.pos, debut = y;
        if (accueil) {
            float h = 190;
            t.rond(x, y, w, h, 18, 0xFF24407A, 0xFF1B2A52);
            t.texte(PcApps.PRO, x + 32, y + 46, 34, 600, 0xFFFFFFFF);
            float ty = y + 72;
            for (String s : t.lignes("Les logiciels de métier : voirie, électricité, gestion du serveur.", 20, 400, Math.max(200, w - 420))) {
                t.texte(s, x + 32, ty + 12, 20, 400, 0xFFC7D6F5);
                ty += 28;
            }
            bouton("vitrine", "Voir les applications", x + 32, y + h - 62, 230, 42, 0, () -> {
                rayon = PcApps.PRO;
                page.zero();
            });
            if (w > 760) {
                String[] ids = {"lumi", "gps", "reseau"};
                for (int i = 0; i < 3; i++) tuile(PcApps.de(ids[i]), x + w - 340 + i * 104, y + 52 + (i == 1 ? -12 : 6), 88);
            }
            y += h + 34;
        }
        if (!p.enLigne()) {
            t.rond(x, y, w, 46, 11, 0x30EF4444);
            t.texte("Pas de connexion : relie l'ordinateur au Wi-Fi pour installer une application.", x + 18, y + 23, 18, 500, 0xFFFFB4B4);
            y += 62;
        }
        String avant = null;
        int col = 0;
        for (PcApps.App a : l) {
            String cat = accueil ? a.cat() : "";
            if (!cat.equals(avant)) {
                if (col != 0) y += ch + 34;
                col = 0;
                avant = cat;
                titre(accueil ? cat : cherche.value.isBlank() ? rayon : "Résultats", x, y + 14);
                y += 44;
            }
            if (col == n) {
                col = 0;
                y += ch + 18;
            }
            carte(a, x + col++ * (cw + 18), y, cw, ch);
        }
        if (l.isEmpty()) t.texte("Aucune application trouvée.", x, y + 20, 20, 400, DOUX);
        y += ch + 30;
        t.sort();
        ui.defile("page", page, X + W - 14, haut + 8, H - 16, y - debut + 26);
    }

    private void tuile(PcApps.App a, float x, float y, float s) {
        t.ombre(x, y + s * .08f, s, s, s * .24f, s * .2f, 0x60000000);
        t.rond(x, y, s, s, s * .24f, a.haut(), a.bas());
        t.icone(a.icone(), x + s / 2, y + s / 2, s * .58f, 2, 0xFFFFFFFF);
    }

    private void carte(PcApps.App a, float x, float y, float w, float h) {
        float k = ui.anim("c/" + a.id(), dans(x, y, w, h));
        t.rond(x, y, w, h, 16, Toile.melange(BORD, 0xFF47597A, k));
        t.rond(x + 1, y + 1, w - 2, h - 2, 15, Toile.melange(CARTE, 0xFF222D40, k));
        tuile(a, x + 20, y + 20, 64);
        t.texte(t.coupe(a.nom(), 22, 600, w - 124), x + 100, y + 40, 22, 600, TEXTE);
        t.texte(a.cat(), x + 100, y + 66, 16, 400, DOUX);
        float ty = y + 98;
        List<String> ls = t.lignes(a.phrase(), 18, 400, w - 40);
        for (int i = 0; i < Math.min(2, ls.size()); i++) t.texte(ls.get(i), x + 20, ty + 10 + i * 24, 18, 400, DOUX);
        float by = y + h - 54, bw = w - 40;
        Float c = charge.get(a.id());
        if (c != null) {
            jauge(x + 20, by + 15, bw - 66, 8, c, BLEU);
            t.droite(Math.round(c * 100) + " %", x + w - 20, by + 19, 18, 600, TEXTE);
        } else if (!p.installee(a.id())) bouton("b/" + a.id(), "Obtenir", x + 20, by, bw, 38, 0, p.enLigne() ? () -> charge.put(a.id(), 0f) : null);
        else {
            bouton("b/" + a.id(), "Ouvrir", x + 20, by, a.base() ? bw : bw - 48, 38, 1, () -> p.ouvre(a.id()));
            if (!a.base()) icone("x/" + a.id(), "poubelle", x + w - 39, by + 19, 19, DOUX, () -> p.installe(a.id(), false));
        }
    }

    @Override public void molette(float x, float y, double d) { page.molette(d); }
}
