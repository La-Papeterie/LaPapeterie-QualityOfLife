package com.minephone.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Une application du téléphone. Elle dessine dans la zone de l'écran (x, y, w, h) ; la barre d'état
 * occupe les {@link #TOP} premiers pixels. Les zones cliquables se déclarent pendant le rendu avec
 * {@link PhoneScreen#hit}.
 */
public abstract class App {
    public static final int TOP = 16;
    protected PhoneScreen os;
    protected Font font;
    protected int x, y, w, h;

    public void attach(PhoneScreen os, int x, int y, int w, int h) {
        this.os = os;
        this.font = Ui.font();
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    /** Ouverture (arg : page à afficher, ex. "conv:0612345678"). */
    public void open(String arg) {}

    public void tick() {}

    public abstract void render(GuiGraphics g, int mx, int my, float pt);

    public boolean scroll(double mx, double my, double d) {
        return false;
    }

    public boolean drag(double mx, double my, double dx, double dy) {
        return false;
    }

    public void release(double mx, double my) {}

    public boolean key(int key, int scan, int mods) {
        return false;
    }

    public boolean chr(char c) {
        return false;
    }

    /** Retour (Échap / geste) : true si l'app a géré (page précédente), sinon retour à l'accueil. */
    public boolean back() {
        return false;
    }

    /** Barre d'accueil claire (trait blanc en bas) ? À préciser quand le bas de l'écran n'a pas la couleur du haut. */
    public boolean lightHome() {
        return lightStatus();
    }

    /** Barre d'état claire (texte blanc) ? */
    public boolean lightStatus() {
        return Ui.dark();
    }

    public void close() {}

    /** L'écran peut passer en paysage (vidéos, photos) ? */
    public boolean landscapeOk() {
        return false;
    }

    // ---------- Composants communs ----------

    /** Hauteur de la barre d'onglets, barre d'accueil comprise. */
    protected static final int TABS = 36;

    /** Barre de navigation : retour à gauche, titre centré, action à droite (« @nom » = pictogramme). */
    protected void navBar(GuiGraphics g, String title, String backLabel, Runnable onBack, String action, Runnable onAction) {
        int ny = y + TOP;
        g.fill(x, y, x + w, ny + 18, bar());
        g.fill(x, ny + 18, x + w, ny + 19, Ui.sep());
        int side = 0;
        float k = Ui.snap(g, Ui.SMALL);
        String back = null;
        if (backLabel != null) {
            back = Ui.cut(font, backLabel, (int) (Math.max(10, w / 3 - 12) / k));
            side = (int) (font.width(back) * k) + 14;
        }
        boolean pic = action != null && action.startsWith("@");
        if (pic) side = Math.max(side, 20);
        String act = action == null || pic ? null : Ui.cut(font, action, (int) (Math.max(10, w / 3 - 8) / k));
        if (act != null) side = Math.max(side, (int) (font.width(act) * k) + 10);
        int tw = w - 2 * side - 4;
        if (tw >= 20 && title != null && !title.isEmpty()) Ui.fit(g, title, x + w / 2f, ny + 5, tw, title.length() > 14 ? Ui.SMALL : 1f, Ui.fg(), true);
        if (back != null) {
            Icons.draw(g, "left", x + 7, ny + 9, 10, Ui.BLUE);
            Ui.scaled(g, back, x + 13, ny + 6, Ui.SMALL, Ui.BLUE, false);
            os.hit(x, ny, Math.max(30, side + 4), 18, onBack);
        }
        if (pic) {
            Icons.draw(g, action.substring(1), x + w - 12, ny + 9, 12, Ui.BLUE);
            os.hit(x + w - 22, ny, 22, 18, onAction);
        }
        if (act != null) {
            int aw = Ui.smallRight(g, act, x + w - 7, ny + 6, Ui.BLUE);
            os.hit(x + w - aw - 11, ny, aw + 11, 18, onAction);
        }
    }

    /** Fond des barres (titre, onglets). */
    protected static int bar() {
        return Ui.dark() ? 0xFF121214 : 0xFFF9F9FB;
    }

    /** Barre d'onglets en bas : {identifiant, pictogramme, nom} par onglet. */
    protected void tabBar(GuiGraphics g, String[][] tabs, String current, java.util.function.Consumer<String> pick) {
        tabBar(g, tabs, current, Ui.BLUE, pick);
    }

    protected void tabBar(GuiGraphics g, String[][] tabs, String current, int accent, java.util.function.Consumer<String> pick) {
        int ty = y + h - TABS, n = tabs.length;
        g.fill(x, ty, x + w, y + h, bar());
        g.fill(x, ty, x + w, ty + 1, Ui.sep());
        for (int i = 0; i < n; i++) {
            String id = tabs[i][0];
            int x0 = x + w * i / n, x1 = x + w * (i + 1) / n;
            int col = id.equals(current) ? accent : Ui.GRAY;
            Icons.draw(g, tabs[i][1], (x0 + x1) / 2f, ty + 10, 13, col);
            Ui.fit(g, tabs[i][2], (x0 + x1) / 2f, ty + 19, x1 - x0 - 2, 0.7f, col, true);
            os.hit(x0, ty, x1 - x0, TABS - 10, () -> pick.accept(id));
        }
    }

    /** Écran vide : pictogramme, titre et une explication (facultative). */
    protected void empty(GuiGraphics g, String icon, String title, String text, int cy) {
        Icons.draw(g, icon, x + w / 2f, cy - 18, 26, Ui.faint());
        Ui.fit(g, title, x + w / 2f, cy, w - 20, 1f, Ui.sub(), true);
        if (text == null) return;
        float k = Ui.snap(g, Ui.SMALL);
        int ly = cy + 13;
        for (String l : Ui.wrap(font, text, (int) ((w - 28) / k))) {
            Ui.scaled(g, l, x + w / 2f, ly, Ui.SMALL, Ui.sub(), true);
            ly += 9;
        }
    }

    /** Chargement : roue qui tourne et texte. */
    protected void loading(GuiGraphics g, String text, int cy, int color) {
        spinner(g, x + w / 2f, cy - 12, 7, color);
        Ui.fit(g, text, x + w / 2f, cy + 4, w - 20, 1f, color, true);
    }

    public static void spinner(GuiGraphics g, float cx, float cy, float r, int color) {
        int head = (int) (System.currentTimeMillis() / 90 % 8);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            float d = r * 0.36f, px = cx + (float) Math.cos(a) * r, py = cy + (float) Math.sin(a) * r;
            Ui.round(g, px - d / 2, py - d / 2, d, d, d / 2, Ui.alpha(color, 0.2f + 0.1f * ((i - head + 15) % 8)), Ui.alpha(color, 0.2f + 0.1f * ((i - head + 15) % 8)));
        }
    }

    /** Choix entre quelques options côte à côte ; {@code sel} = position choisie. */
    protected void segmented(GuiGraphics g, String[] labels, int sel, int bx, int by, int bw, java.util.function.IntConsumer pick) {
        Ui.roundRect(g, bx, by, bw, 16, 5, Ui.field());
        for (int i = 0; i < labels.length; i++) {
            int x0 = bx + bw * i / labels.length, x1 = bx + bw * (i + 1) / labels.length, k = i;
            if (i == sel) Ui.roundRect(g, x0 + 1, by + 1, x1 - x0 - 2, 14, 4, Ui.dark() ? 0xFF636366 : 0xFFFFFFFF);
            Ui.fit(g, labels[i], (x0 + x1) / 2f, by + 4, x1 - x0 - 6, 0.85f, Ui.fg(), true);
            os.hit(x0, by, x1 - x0, 16, () -> pick.accept(k));
        }
    }

    // Cases de liste : dessinées l'une après l'autre, elles forment des cartes aux coins arrondis.
    // Le voisinage est connu grâce à l'image précédente.
    private java.util.Set<Integer> tops = new java.util.HashSet<>(), bottoms = new java.util.HashSet<>(),
            newTops = new java.util.HashSet<>(), newBottoms = new java.util.HashSet<>();
    private int cellFrame;

    /** Fond d'une case de liste ; {@code scroll} = défilement de la page. Renvoie true si une autre case suit. */
    protected boolean cell(GuiGraphics g, int cx, int cy, int cw, int ch, int scroll) {
        if (cellFrame != os.frame) {
            cellFrame = os.frame;
            tops = newTops;
            bottoms = newBottoms;
            newTops = new java.util.HashSet<>();
            newBottoms = new java.util.HashSet<>();
        }
        int t = cy + scroll, b = t + ch, r = 8;
        newTops.add(t);
        newBottoms.add(b);
        boolean first = !bottoms.contains(t), last = !tops.contains(b);
        int c = Ui.card();
        if (first && last) Ui.roundRect(g, cx, cy, cw, ch, r, c);
        else if (!first && !last) g.fill(cx, cy, cx + cw, cy + ch, c);
        else {
            Ui.roundRect(g, cx, cy, cw, ch, r, c);
            if (first) g.fill(cx, cy + r, cx + cw, cy + ch, c);
            else g.fill(cx, cy, cx + cw, cy + ch - r, c);
        }
        return !last;
    }

    /** Hauteur d'une ligne de réglage. */
    protected static final int ROW = 22;

    /**
     * Ligne de liste : pictogramme sur pastille (facultatif), libellé, valeur à droite, chevron si {@code go}.
     * {@code room} = place à garder à droite (interrupteur…).
     */
    protected void listRow(GuiGraphics g, int cy, int scroll, int color, String icon, String label, String value, boolean go, int room, Runnable click) {
        int x0 = x + 6, x1 = x + w - 6;
        boolean more = cell(g, x0, cy, x1 - x0, ROW, scroll);
        int tx = x0 + 8;
        if (icon != null) {
            Ui.roundRect(g, x0 + 5, cy + 4, 14, 14, 4, color);
            Icons.draw(g, icon, x0 + 12, cy + 11, 10, 0xFFFFFFFF);
            tx = x0 + 25;
        }
        int right = x1 - 7 - room;
        if (go) {
            Icons.draw(g, "right", right - 2, cy + 11, 8, Ui.faint());
            right -= 8;
        }
        if (value != null && !value.isEmpty()) {
            float k = Ui.snap(g, Ui.SMALL);
            int lw = Math.min((int) (font.width(label) * k), (right - tx) * 3 / 5);
            String v = Ui.clip(font, value, (int) (Math.max(10, right - tx - lw - 6) / k));
            right -= Ui.smallRight(g, v, right, cy + 8, Ui.sub()) + 6;
        }
        Ui.label(g, label, tx, cy + 8, right - tx, Ui.fg());
        if (more) g.fill(tx, cy + ROW - 1, x1, cy + ROW, Ui.sep());
        if (click != null) os.hit(x0, cy, x1 - x0, ROW, click);
    }

    /** Ligne d'action (sans valeur ni chevron), dans la couleur donnée. */
    protected void actionRow(GuiGraphics g, int cy, int scroll, String icon, String label, int color, Runnable click) {
        boolean more = cell(g, x + 6, cy, w - 12, ROW, scroll);
        Icons.draw(g, icon, x + 18, cy + 11, 11, color);
        Ui.label(g, label, x + 31, cy + 8, w - 48, color);
        if (more) g.fill(x + 31, cy + ROW - 1, x + w - 6, cy + ROW, Ui.sep());
        os.hit(x + 6, cy, w - 12, ROW, click);
    }

    /** Bouton carré : pictogramme au-dessus d'un petit nom. */
    protected void tile(GuiGraphics g, String icon, String label, int bx, int by, int bw, int bh, int bg, int color, Runnable click) {
        Ui.roundRect(g, bx, by, bw, bh, 8, bg);
        Icons.draw(g, icon, bx + bw / 2f, by + bh / 2f - 5, 13, color);
        Ui.fit(g, label, bx + bw / 2f, by + bh - 11, bw - 4, 0.7f, color, true);
        os.hit(bx, by, bw, bh, click);
    }

    /** Bouton rond posé en haut à droite d'un grand titre. */
    protected void titleButton(GuiGraphics g, String icon, int fromRight, Runnable click) {
        int cx = x + w - 15 - fromRight * 22, cy = y + TOP + 13;
        Ui.circle(g, cx, cy, 9, Ui.field());
        Icons.draw(g, icon, cx, cy, 11, Ui.BLUE);
        os.hit(cx - 11, cy - 11, 22, 22, click);
    }

    /** Titre de section, en petites capitales. */
    protected void sectionTitle(GuiGraphics g, String s, int ty) {
        Ui.small(g, s.toUpperCase(java.util.Locale.ROOT), x + 14, ty, w - 28, Ui.sub());
    }

    /** Texte d'explication sous une liste ; renvoie sa hauteur. */
    protected int hint(GuiGraphics g, String s, int ty) {
        float k = Ui.snap(g, Ui.SMALL);
        int n = 0;
        for (String l : Ui.wrap(font, s, (int) ((w - 28) / k))) Ui.scaled(g, l, x + 14, ty + 9 * n++, Ui.SMALL, Ui.sub(), false);
        return n * 9;
    }

    /** Grand titre iOS. */
    protected void largeTitle(GuiGraphics g, String title, int ty) {
        Ui.scaled(g, title, x + 8, ty, 1.6f, Ui.fg(), false);
    }

    protected void toggle(GuiGraphics g, int tx, int ty, boolean on, Runnable click) {
        Ui.roundRect(g, tx, ty, 22, 12, 6, on ? Ui.GREEN : (Ui.dark() ? 0xFF39393D : 0xFFE5E5EA));
        Ui.circle(g, on ? tx + 16 : tx + 6, ty + 6, 5, 0xFFFFFFFF);
        os.hit(tx - 2, ty - 2, 26, 16, click);
    }

    protected void button(GuiGraphics g, String label, int bx, int by, int bw, int bh, int color, Runnable click) {
        Ui.pill(g, label, bx, by, bw, bh, color, 0xFFFFFFFF);
        os.hit(bx, by, bw, bh, click);
    }

    /** Curseur horizontal 0..100. */
    protected int slider(GuiGraphics g, int sx, int sy, int sw, int value, java.util.function.IntConsumer set) {
        Ui.round(g, sx, sy + 2.5f, sw, 3, 1.5f, Ui.sep(), Ui.sep());
        float k = sx + sw * value / 100f;
        Ui.round(g, sx, sy + 2.5f, k - sx, 3, 1.5f, Ui.BLUE, Ui.BLUE);
        Ui.round(g, k - 5.5f, sy - 1.5f, 11, 11, 5.5f, 0x30000000, 0x30000000);
        Ui.round(g, k - 5, sy - 1, 10, 10, 5, 0xFFFFFFFF, 0xFFFFFFFF);
        os.dragHit(sx - 4, sy - 4, sw + 8, 16, (mx, my) -> set.accept((int) Math.max(0, Math.min(100, (mx - sx) * 100 / sw))));
        return value;
    }
}
