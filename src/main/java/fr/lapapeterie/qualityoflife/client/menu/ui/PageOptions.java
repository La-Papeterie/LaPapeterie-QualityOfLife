package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Toutes les options : catégories à gauche, réglages de la catégorie à droite. */
public class PageOptions extends Page {
    /** Une catégorie. Ses lignes sont relues quand elle s'ouvre, ou après {@link #relis()}. */
    public record Categorie(String icone, String nom, boolean cherche, Supplier<List<Ligne>> lignes) {}

    private final List<Categorie> categories;
    private final Runnable retour;
    protected int choix;
    private List<Ligne> lignes;
    private final Ui.Defile defile = new Ui.Defile(), liste = new Ui.Defile();
    private String cherche = "";
    private boolean ecrit;
    private float souris;

    public PageOptions(List<Categorie> categories, int choix, Runnable retour) {
        this.categories = categories;
        this.choix = Math.min(choix, categories.size() - 1);
        this.retour = retour;
    }

    public void relis() { lignes = null; }

    /** Appelée quand on change de catégorie. */
    protected void quitte() {}

    @Override
    public void dessine(Ui ui) {
        Toile t = ui.t;
        souris = ui.mx;
        Categorie c = categories.get(choix);
        if (lignes == null) lignes = c.lignes.get();
        t.rect(0, 0, t.w, t.h, Toile.voile(Ui.NUIT, .7f));
        t.alpha = ui.entree(0, .25f);
        t.dy = 14 * (1 - ui.entree(0, .35f));
        ui.tete("Options", retour);

        float bas = Math.max(40, Math.min(90, t.h * .083f)), h = t.h - 190 - bas;
        float ph = Math.max(52, Math.min(68, h / categories.size()));
        ui.defile("dc", liste, 522, 190, h, ph * categories.size());
        t.entre(110, 190, 402, h);
        for (int i = 0; i < categories.size(); i++) {
            Categorie k = categories.get(i);
            int j = i;
            ui.entree("c" + i, k.icone, k.nom, null, i == choix, 120, 190 + i * ph - liste.pos, 390, ph, 24, () -> {
                if (choix == j) return;
                quitte();
                choix = j;
                lignes = null;
                cherche = "";
                ecrit = false;
                defile.zero();
                ui.force("page", 0);
            });
        }
        t.sort();

        float px = 570, pw = Math.min(1230, t.w - 570 - Math.min(120, t.w * .05f)), y0 = 190, hh = h;
        t.rond(px, 190, pw, h, 30, Ui.PANNEAU);
        float a = t.alpha;
        t.alpha = a * ui.vers("page", 1, 12);
        if (c.cherche) {
            float k = ui.anim("cherche", ui.zone("cherche", px + 30, 210, pw - 60, 52, () -> ecrit = true) || ecrit);
            t.rond(px + 30, 210, pw - 60, 52, 16, Toile.voile(0xFFFFFFFF, .07f + .05f * k));
            t.icone("chercher", px + 60, 236, 26, 2, Ui.GRIS);
            float fx = cherche.isEmpty() ? px + 84 : t.texte(t.coupe(cherche, 21, 400, pw - 180), px + 84, 236, 21, 400, 0xFFFFFFFF);
            if (cherche.isEmpty()) t.texte("Rechercher", px + 86, 236, 21, 300, Ui.GRIS);
            if (ecrit && ui.temps % 1 < .55f) t.rect(fx + 1, 223, 2, 26, Ui.OR);
            if (!cherche.isEmpty()) ui.rondIcone("efface", "croix", px + pw - 58, 236, 17, Ui.CLAIR, () -> { cherche = ""; defile.zero(); });
            y0 += 84;
            hh -= 84;
        }
        List<Ligne> vues = lignes;
        if (!cherche.isEmpty()) {
            vues = new ArrayList<>();
            for (Ligne l : lignes) if (l.correspond(cherche.toLowerCase())) vues.add(l);
        }
        float total = 24;
        for (Ligne l : vues) total += l.hauteur();
        ui.defile("dp", defile, px + pw - 18, y0 + 24, hh - 48, total - 48);
        t.entre(px, y0 + (c.cherche ? 0 : 4), pw, hh - (c.cherche ? 4 : 8));
        float y = y0 + 12 - defile.pos;
        String aide = null;
        for (int i = 0; i < vues.size(); i++) {
            Ligne l = vues.get(i);
            float lh = l.hauteur();
            if (y + lh > y0 && y < y0 + hh) {
                l.dessine(ui, "l" + choix + "/" + (cherche.isEmpty() ? i : lignes.indexOf(l)), px + 44, y, pw - 88);
                if (l.trait() && i + 1 < vues.size() && vues.get(i + 1).trait()) t.trait(px + 44, y + lh, pw - 88, 0x12FFFFFF);
                if (ui.mx > px && ui.mx < px + pw && ui.my >= Math.max(y, y0) && ui.my < Math.min(y + lh, y0 + hh)) aide = l.aide.get();
            }
            y += lh;
        }
        if (vues.isEmpty()) t.texte("Rien ne correspond à cette recherche.", px + 44, y0 + 40, 22, 300, Ui.GRIS);
        t.sort();
        t.alpha = a;
        if (aide != null && !aide.isBlank()) {
            List<String> ls = t.lignes(aide.strip(), 19, 300, Math.min(620, pw - 80));
            if (ls.size() > 8) ls = ls.subList(0, 8);
            float l = 0, ht = ls.size() * 27 + 26;
            for (String s : ls) l = Math.max(l, t.largeur(s, 19, 300));
            float ax = Math.max(px, Math.min(ui.mx + 20, t.w - l - 60)), ay = ui.my + 30 + ht > t.h - 10 ? ui.my - ht - 14 : ui.my + 30;
            t.ombre(ax, ay + 4, l + 36, ht, 14, 14, 0x73000000);
            t.rond(ax, ay, l + 36, ht, 14, 0xF7202632);
            for (int i = 0; i < ls.size(); i++) t.texte(ls.get(i), ax + 18, ay + 13 + 27 * i + 13, 19, 300, 0xFFE1E3E8);
        }
    }

    @Override public boolean molette(double d) { return souris < 545 ? liste.molette(d) : defile.molette(d); }

    @Override
    public boolean caractere(char c) {
        if (!categories.get(choix).cherche || c < 32 || c == 127) return false;
        if (cherche.length() < 40 && (ecrit || c != ' ')) { cherche += c; ecrit = true; defile.zero(); }
        return true;
    }

    @Override
    public boolean touche(int code, int scan, boolean maj) {
        if (!categories.get(choix).cherche || cherche.isEmpty() && !ecrit) return false;
        if (code == 259 && !cherche.isEmpty()) { cherche = cherche.substring(0, cherche.offsetByCodePoints(cherche.length(), -1)); defile.zero(); return true; } // retour arrière
        if (code == 256) { cherche = ""; ecrit = false; defile.zero(); return true; } // Échap : ferme d'abord la recherche
        return code != 265 && code != 264 && code != 258 && code != 257;
    }

    @Override public void ferme() { quitte(); }
}
