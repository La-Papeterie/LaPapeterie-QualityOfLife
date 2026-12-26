package com.minephone.client.pc.sites;

import com.minephone.client.pc.Navigateur;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;

/** Page d'un site du mod, dans le navigateur de l'ordinateur ou du téléphone. Thème clair, avec la couleur du site. */
public abstract class Page {
    protected Navigateur n;
    protected Toile t;
    protected Ui ui;

    public abstract String titre();
    /** Couleur principale : boutons, liens, sélection. */
    public int couleur() { return 0xFF2563EB; }
    public void ouverte() {}
    /** Dessine la page à partir de (x, y), sur la largeur w ; rend le bas. {@code h} : hauteur visible. */
    protected abstract float dessine(float x, float y, float w, float h);

    public final float rend(Navigateur nav, float x, float y, float w, float h) {
        n = nav;
        t = nav.t;
        ui = nav.ui;
        return dessine(x, y, w, h);
    }

    /** Affichage étroit : téléphone ou petite fenêtre. */
    protected static boolean etroit(float w) { return w < 700; }

    /** Marge de part et d'autre d'une colonne centrée. */
    protected static float marge(float w, float max) { return Math.max(etroit(w) ? 16 : 36, (w - max) / 2); }

    protected void gros(String s, float x, float y) { t.texte(s, x, y, 26, 600, Planche.TEXTE); }

    protected void champ(String id, String nom, PcField f, float x, float y, float w) { n.champ(id, nom, f, x, y, w); }

    /** Pied de page. */
    protected float pied(String s, float x, float y, float w) {
        t.rect(x, y + 20, w, 60, 0xFFE9EDF4);
        t.centre(t.coupe(s, 15, 400, w - 30), x + w / 2, y + 50, 15, 400, Planche.DOUX);
        return y + 80;
    }

    /** Onglets d'un site ; rend le bas. */
    protected float onglets(String id, String[][] l, String actuel, float x, float y, float w, java.util.function.Consumer<String> pris) {
        float cx = x;
        for (String[] o : l) {
            float ow = t.largeur(o[1], 17, 600) + 32;
            if (cx + ow > x + w && cx > x) {
                cx = x;
                y += 46;
            }
            boolean ici = o[0].equals(actuel);
            float k = ui.anim(id + o[0], ui.zone(id + o[0], cx, y, ow, 40, () -> pris.accept(o[0])));
            t.rond(cx, y, ow, 40, 20, ici ? Planche.BLEU : Toile.melange(0xFFFFFFFF, Planche.CARTE2, k));
            if (!ici) t.centre(o[1], cx + ow / 2, y + 20, 17, 500, Planche.TEXTE);
            else t.centre(o[1], cx + ow / 2, y + 20, 17, 600, 0xFFFFFFFF);
            cx += ow + 8;
        }
        return y + 54;
    }
}
