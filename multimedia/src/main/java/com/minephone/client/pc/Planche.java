package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Logiciel de l'ordinateur dessiné en lettres et formes lissées (celles des menus du mod). N'appelle pas Minecraft : se dessine
 * aussi hors du jeu (tools/apercu_pc). {@link PlancheWin} le met dans une fenêtre.
 */
public abstract class Planche {
    public static final int FOND = 0xFF0E131C, PANNEAU = 0xFF161D29, CARTE = 0xFF1E2736, CARTE2 = 0xFF283447, BORD = 0xFF2C384B,
            TEXTE = 0xFFF2F5F9, DOUX = 0xFFA3B0C2, PALE = 0xFF6F7D92, BLEU = 0xFF3B82F6, VERT = 0xFF22C55E, ORANGE = 0xFFF59E0B, ROUGE = 0xFFEF4444;

    /** Ce qui se dessine sous l'interface : la carte du monde et des traits de toute direction. Unités de la toile. */
    public interface Crayon {
        void carte(float x, float y, float w, float h, double cx, double cz, float ppb);
        /** Ligne brisée à bouts ronds : x0, y0, x1, y1… */
        void trait(float[] xy, float largeur, int couleur);
        void cadre(float x, float y, float w, float h);
        void fin();
    }

    protected Ui ui;
    protected Toile t;
    protected float X, Y, W, H;
    /** Champ en cours de saisie. */
    public PcField foyer;

    public final void rend(Ui ui, Crayon c, float x, float y, float w, float h) {
        this.ui = ui;
        t = ui.t;
        X = x;
        Y = y;
        W = w;
        H = h;
        t.entre(x, y, w, h);
        c.cadre(x, y, w, h);
        fond(c);
        c.fin();
        dessine();
        menu();
        t.sort();
    }

    protected void fond(Crayon c) {}
    protected abstract void dessine();

    // ---------------------------------------------------------------- souris et clavier

    /** Clic : l'interface d'abord, puis la carte. */
    public void clic(float sx, float sy, int bouton) {
        foyer = null;
        if (bouton == 0 && ui.clic(sx, sy)) return;
        if (menuId == null) appui(sx / t.u, sy / t.u, bouton);
    }

    protected void appui(float x, float y, int bouton) {}
    public void bouge(float x, float y) {}
    public void lache(float x, float y, int bouton) {}
    /** Molette ; d > 0 vers le haut. */
    public void molette(float x, float y, double d) {}
    public boolean touche(int code) { return false; }
    public void tic() {}
    public void ferme() {}

    protected boolean dans(float x, float y, float w, float h) { return ui.mx >= x && ui.my >= y && ui.mx < x + w && ui.my < y + h; }

    // ---------------------------------------------------------------- éléments

    protected void panneau(float x, float y, float w, float h) {
        t.rond(x, y, w, h, 14, BORD);
        t.rond(x + 1, y + 1, w - 2, h - 2, 13, PANNEAU);
    }

    /** Bouton. Genre 0 : principal, 1 : ordinaire, 2 : danger. */
    protected void bouton(String id, String label, float x, float y, float w, float h, int genre, Runnable r) {
        float k = r == null ? 0 : ui.anim(id, ui.zone(id, x, y, w, h, r));
        int fond = genre == 0 ? Toile.melange(BLEU, 0xFF62A0FF, k) : genre == 2 ? Toile.melange(0x26EF4444, 0x50EF4444, k) : Toile.melange(CARTE2, 0xFF35445C, k);
        t.rond(x, y, w, h, 10, r == null ? CARTE : fond);
        t.centre(t.coupe(label, 19, 600, w - 16), x + w / 2, y + h / 2, 19, genre == 0 ? 600 : 500, r == null ? PALE : genre == 2 ? 0xFFFFA3A3 : TEXTE);
    }

    protected void icone(String id, String icone, float cx, float cy, float r, int couleur, Runnable clic) {
        float k = ui.anim(id, ui.zone(id, cx - r, cy - r, 2 * r, 2 * r, clic));
        t.rond(cx - r, cy - r, 2 * r, 2 * r, 10, Toile.melange(0xF0202B3B, 0xFF35445C, k));
        t.icone(icone, cx, cy, r * 1.15f, 2.2f, couleur);
    }

    protected void titre(String s, float x, float y) { t.texte(s, x, y, 26, 600, TEXTE); }

    protected float section(String s, float x, float y, float w) {
        t.texte(s, x, y + 14, 17, 600, DOUX);
        float l = t.largeur(s, 17, 600) + 12;
        t.rect(x + l, y + 14, w - l, 1, BORD);
        return y + 34;
    }

    /** Champ avec son nom au-dessus ; rend le bas. */
    protected float champ(String id, String nom, PcField f, float x, float y, float w) {
        if (nom != null) {
            t.texte(t.coupe(nom, 16, 400, w), x, y + 9, 16, 400, DOUX);
            y += 22;
        }
        boolean on = foyer == f;
        float k = ui.anim(id, ui.zone(id, x, y, w, 40, () -> foyer = f));
        t.rond(x, y, w, 40, 9, on ? BLEU : Toile.melange(BORD, 0xFF45566F, k));
        t.rond(x + 1.5f, y + 1.5f, w - 3, 37, 8, 0xFF0F1520);
        t.entre(x + 8, y, w - 14, 40);
        if (f.value.isEmpty() && !on) t.texte(t.coupe(f.placeholder, 18, 400, w - 24), x + 12, y + 20, 18, 400, PALE);
        else {
            float l = t.largeur(f.value, 19, 400), glisse = on ? Math.max(0, l - w + 34) : 0;
            t.texte(on ? f.value : t.coupe(f.value, 19, 400, w - 24), x + 12 - glisse, y + 20, 19, 400, TEXTE);
            if (on && ui.temps % 1 < .55f) t.rect(x + 13 + l - glisse, y + 10, 2, 20, BLEU);
        }
        t.sort();
        return y + 50;
    }

    private String menuId;
    private float menuX, menuY, menuW;
    private List<String> menuChoix;
    private int menuActuel;
    private IntConsumer menuPris;
    private final Ui.Defile menuDefile = new Ui.Defile();

    /** Liste déroulante ; rend le bas. */
    protected float choix(String id, String nom, List<String> choix, int actuel, float x, float y, float w, IntConsumer pris) {
        t.texte(nom, x, y + 9, 16, 400, DOUX);
        y += 22;
        float haut = y;
        float k = ui.anim(id, ui.zone(id, x, y, w, 40, () -> {
            menuId = id;
            menuX = x;
            menuY = haut + 44;
            menuW = w;
            menuChoix = choix;
            menuActuel = actuel;
            menuPris = pris;
            menuDefile.zero();
        }));
        t.rond(x, y, w, 40, 9, id.equals(menuId) ? BLEU : Toile.melange(BORD, 0xFF45566F, k));
        t.rond(x + 1.5f, y + 1.5f, w - 3, 37, 8, 0xFF0F1520);
        t.texte(t.coupe(actuel < 0 ? "Choisir" : choix.get(actuel), 19, 400, w - 48), x + 12, y + 20, 19, 400, actuel < 0 ? PALE : TEXTE);
        t.icone("bas", x + w - 22, y + 20, 20, 2, DOUX);
        return y + 50;
    }

    private void menu() {
        if (menuId == null) return;
        ui.zone("menu/dehors", X, Y, W, H, () -> menuId = null);
        float h = Math.min(menuChoix.size() * 38 + 12, 390), y = menuY + h > Y + H - 8 ? Math.max(Y + 8, menuY - 50 - h) : menuY;
        t.ombre(menuX, y + 8, menuW, h, 12, 24, 0x90000000);
        t.rond(menuX, y, menuW, h, 12, 0xFF3A4960);
        t.rond(menuX + 1, y + 1, menuW - 2, h - 2, 11, 0xFF1A2331);
        t.entre(menuX, y + 4, menuW, h - 8);
        ui.defile("menu/barre", menuDefile, menuX + menuW - 12, y + 6, h - 12, menuChoix.size() * 38);
        for (int i = 0; i < menuChoix.size(); i++) {
            int n = i;
            float ly = y + 6 + i * 38 - menuDefile.pos;
            if (ly < y - 40 || ly > y + h) continue;
            boolean s = ui.zone("menu/" + i, menuX + 4, ly, menuW - 20, 38, () -> {
                IntConsumer p = menuPris;
                menuId = null;
                p.accept(n);
            });
            if (s || i == menuActuel) t.rond(menuX + 6, ly + 1, menuW - 22, 36, 8, i == menuActuel ? 0x553B82F6 : 0x22FFFFFF);
            t.texte(t.coupe(menuChoix.get(i), 19, 400, menuW - 44), menuX + 16, ly + 19, 19, 400, TEXTE);
        }
        t.sort();
    }

    protected boolean menuOuvert() { return menuId != null; }

    protected boolean moletteMenu(double d) { return menuId != null && (menuDefile.molette(d) || true); }

    protected float bascule(String id, String nom, boolean on, float x, float y, float w, Runnable r) {
        float k = ui.anim(id + "/s", ui.zone(id, x, y, w, 34, r)), a = ui.anim(id, on);
        t.rond(x, y + 4, 46, 26, 13, Toile.melange(Toile.melange(0xFF3A4658, 0xFF4B5A70, k), VERT, a));
        t.disque(x + 13 + 20 * a, y + 17, 10, 0xFFFFFFFF);
        t.texte(t.coupe(nom, 18, 400, w - 60), x + 58, y + 17, 18, 400, on ? TEXTE : DOUX);
        return y + 42;
    }

    /** Onglets sur une ligne ; rend la droite. */
    protected float onglets(String id, String[] noms, int actuel, float x, float y, float h, IntConsumer pris) {
        for (int i = 0; i < noms.length; i++) {
            int n = i;
            float w = t.largeur(noms[i], 20, 600) + 36, k = ui.anim(id + i, ui.zone(id + i, x, y, w, h, () -> pris.accept(n))), a = ui.anim(id + i + "/a", i == actuel);
            t.rond(x, y, w, h, 10, Toile.melange(Toile.voile(0xFFFFFFFF, .07f * k), 0xFF2A4A7D, a));
            t.centre(noms[i], x + w / 2, y + h / 2, 20, i == actuel ? 600 : 500, Toile.melange(DOUX, TEXTE, Math.max(k, a)));
            x += w + 6;
        }
        return x;
    }

    protected void pastille(String s, float droite, float cy, int couleur) {
        float w = t.largeur(s, 17, 600) + 26;
        t.rond(droite - w, cy - 15, w, 30, 15, Toile.voile(couleur, .18f));
        t.centre(s, droite - w / 2, cy, 17, 600, couleur);
    }

    /** Paragraphe ; rend le bas. */
    protected float texte(String s, float x, float y, float w, int couleur) {
        for (String l : t.lignes(s, 18, 400, w)) {
            t.texte(l, x, y + 12, 18, 400, couleur);
            y += 25;
        }
        return y + 4;
    }

    /** Jauge de 0 à 1. */
    protected void jauge(float x, float y, float w, float h, double v, int couleur) {
        t.rond(x, y, w, h, h / 2, 0xFF0F1520);
        if (v > 0.004) t.rond(x, y, (float) Math.max(h, w * Math.min(1, v)), h, h / 2, couleur);
    }

    // ---------------------------------------------------------------- carte

    /** Une vue de la carte : centre, échelle et cadre. */
    protected static final class Vue {
        public double cx, cz;
        /** Unités de la toile par bloc. */
        public float ppb = 3;
        public float x, y, w, h;
        private float px, pz;
        private boolean tient;
        public float bouge;

        public Vue() {}

        public float ex(double wx) { return (float) (x + w / 2 + (wx + 0.5 - cx) * ppb); }
        public float ez(double wz) { return (float) (y + h / 2 + (wz + 0.5 - cz) * ppb); }
        public double mx(float sx) { return cx + (sx - x - w / 2) / ppb; }
        public double mz(float sy) { return cz + (sy - y - h / 2) / ppb; }
        public boolean dans(float sx, float sy) { return sx >= x && sy >= y && sx < x + w && sy < y + h; }

        public void prend(float sx, float sy) {
            tient = true;
            px = sx;
            pz = sy;
            bouge = 0;
        }

        public boolean glisse(float sx, float sy) {
            if (!tient) return false;
            bouge += Math.abs(sx - px) + Math.abs(sy - pz);
            cx -= (sx - px) / ppb;
            cz -= (sy - pz) / ppb;
            px = sx;
            pz = sy;
            return true;
        }

        /** Vrai si la carte n'a pas bougé : c'était un clic. */
        public boolean pose() {
            boolean c = tient && bouge < 6;
            tient = false;
            return c;
        }

        public void zoome(float sx, float sy, double k) {
            double wx = mx(sx), wz = mz(sy);
            ppb = (float) Math.max(0.08, Math.min(24, ppb * k));
            cx = wx - (sx - x - w / 2) / ppb;
            cz = wz - (sy - y - h / 2) / ppb;
        }

        /** Cadre ces points, avec une marge. */
        public void cadre(double x0, double z0, double x1, double z1) {
            cx = (x0 + x1) / 2;
            cz = (z0 + z1) / 2;
            ppb = (float) Math.max(0.08, Math.min(8, Math.min(w / (x1 - x0 + 30), h / (z1 - z0 + 30)) * .8));
        }
    }

    /** Nom sur la carte, sur fond sombre. */
    protected void etiquette(String s, float cx, float cy, int couleur) {
        float w = t.largeur(s, 16, 600) + 18;
        t.rond(cx - w / 2, cy - 13, w, 26, 8, 0xC80B0F16);
        t.centre(s, cx, cy, 16, 600, couleur);
    }
}
