package com.minephone.client.gui;

import com.minephone.client.ClientPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Dessin façon iOS : rectangles arrondis, cercles, couleurs du thème. */
public final class Ui {
    public static final int BLUE = 0xFF0A84FF, GREEN = 0xFF34C759, RED = 0xFFFF3B30, ORANGE = 0xFFFF9500,
            YELLOW = 0xFFFFCC00, GRAY = 0xFF8E8E93, PURPLE = 0xFFAF52DE, SNAP = 0xFFFFFC00;

    private Ui() {}

    public static Font font() {
        return com.minephone.client.Hd.font();
    }

    // ---------- Couleurs du thème ----------
    public static boolean dark() {
        return ClientPhone.dark();
    }

    public static int bg() {
        return dark() ? 0xFF000000 : 0xFFF2F2F7;
    }

    public static int card() {
        return dark() ? 0xFF1C1C1E : 0xFFFFFFFF;
    }

    public static int fg() {
        if (ClientPhone.flag("contrast")) return dark() ? 0xFFFFFFFF : 0xFF000000;
        return dark() ? 0xFFF5F5F7 : 0xFF111111;
    }

    public static int sub() {
        if (ClientPhone.flag("contrast")) return dark() ? 0xFFCFCFD4 : 0xFF3A3A3C;
        return 0xFF8E8E93;
    }

    public static int sep() {
        return dark() ? 0xFF38383A : 0xFFD8D8DC;
    }

    public static int mix(int a, int b, float t) {
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static int shade(int rgb, float f) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * f), g = (int) Math.min(255, ((rgb >> 8) & 255) * f),
                b = (int) Math.min(255, (rgb & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Fond des champs, boutons secondaires et pistes de curseur. */
    public static int field() {
        return dark() ? 0xFF2C2C2E : 0xFFE6E6EB;
    }

    /** Texte ou icône secondaire discret (chevrons, repères). */
    public static int faint() {
        return dark() ? 0xFF5A5A5F : 0xFFC4C4C8;
    }

    // ---------- Mesures communes ----------
    /** Marge des écrans et des cartes. */
    public static final int M = 8;
    /** Échelle des textes secondaires (dates, sous-titres). */
    public static final float SMALL = 0.75f;

    /** Pixels réels de l'écran par unité de dessin. */
    private static float density(GuiGraphics g) {
        float s = Math.abs(g.pose().last().pose().m00());
        if (s < 0.01f) s = 1;
        return Math.max(1, Math.min(8, (float) (s * Minecraft.getInstance().getWindow().getGuiScale())));
    }

    /**
     * Échelle de texte la plus proche qui tombe juste sur les pixels de l'écran : la police de Minecraft
     * garde des traits réguliers. Trop loin de la taille voulue, on garde celle-ci.
     */
    public static float snap(GuiGraphics g, float k) {
        if (com.minephone.client.Hd.lisse()) return k;
        float d = density(g), s = Math.max(1, Math.round(k * d)) / d;
        // Petite fenêtre (échelle 1) : sous un pixel par trait, un petit texte devient illisible. On le garde entier.
        if (d < 1.5f && k >= 0.65f && k * d < 1) return 1 / d;
        return s >= k * 0.82f && s <= k * 1.12f ? s : k;
    }

    // ---------- Formes ----------
    /** Retrait exact du bord d'un coin de rayon r, à la hauteur dy (mesurée depuis le haut). */
    private static float inset(float r, float dy) {
        float d = r - dy;
        return d <= 0 ? 0 : (float) (r - Math.sqrt(Math.max(0, r * r - d * d)));
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer b, org.joml.Matrix4f m, float x0, float y0, float x1, float y1, int top, int bottom) {
        if (x1 <= x0 || y1 <= y0) return;
        b.vertex(m, x0, y0, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, top >>> 24).endVertex();
        b.vertex(m, x0, y1, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, bottom >>> 24).endVertex();
        b.vertex(m, x1, y1, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, bottom >>> 24).endVertex();
        b.vertex(m, x1, y0, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, top >>> 24).endVertex();
    }

    /** Même couleur, opacité multipliée par k. */
    public static int alpha(int c, float k) {
        return (int) ((c >>> 24) * Math.max(0, Math.min(1, k))) << 24 | c & 0xFFFFFF;
    }

    /** Une ligne d'un pixel réel, avec ses deux bouts adoucis. */
    private static void span(com.mojang.blaze3d.vertex.VertexConsumer b, org.joml.Matrix4f m, float x0, float x1, float y0, float y1, float px, int c) {
        float a = (float) Math.ceil(x0 / px - 0.001f) * px, z = (float) Math.floor(x1 / px + 0.001f) * px;
        if (a > z) {
            quad(b, m, x0, y0, x1, y1, c, c);
            return;
        }
        quad(b, m, a, y0, z, y1, c, c);
        if (a - x0 > 0.01f) quad(b, m, a - px, y0, a, y1, alpha(c, (a - x0) / px), alpha(c, (a - x0) / px));
        if (x1 - z > 0.01f) quad(b, m, z, y0, z + px, y1, alpha(c, (x1 - z) / px), alpha(c, (x1 - z) / px));
    }

    /** Rectangle arrondi aux coordonnées libres, lissé au pixel réel de l'écran. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        var b = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        var m = g.pose().last().pose();
        float px = 1 / density(g);
        int n = (int) Math.ceil(r / px - 0.001f);
        boolean flat = top == bottom;
        for (int i = 0; i < n; i++) {
            float y0 = i * px, y1 = Math.min(r, y0 + px), in = inset(r, (y0 + y1) / 2);
            span(b, m, x + in, x + w - in, y + y0, y + y1, px, flat ? top : mix(top, bottom, y0 / h));
            span(b, m, x + in, x + w - in, y + h - y1, y + h - y0, px, flat ? top : mix(top, bottom, 1 - y1 / h));
        }
        quad(b, m, x, y + r, x + w, y + h - r, flat ? top : mix(top, bottom, r / h), flat ? top : mix(top, bottom, 1 - r / h));
        g.flush();
    }

    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        roundRectV(g, x, y, w, h, r, color, color);
    }

    /** Rectangle arrondi avec dégradé vertical. */
    public static void roundRectV(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        round(g, x, y, w, h, r, top, bottom);
    }

    /** Masque les coins d'une zone avec la couleur donnée (pour arrondir l'écran). */
    public static void cornerMask(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        var b = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        var m = g.pose().last().pose();
        float px = 1 / density(g);
        int n = (int) Math.ceil(r / px - 0.001f);
        for (int i = 0; i < n; i++) {
            float y0 = i * px, y1 = Math.min(r, y0 + px), in = inset(r, (y0 + y1) / 2);
            for (int k = 0; k < 2; k++) {
                float a = k == 0 ? y + y0 : y + h - y1, z = k == 0 ? y + y1 : y + h - y0;
                float full = (float) Math.floor(in / px) * px, part = (in - full) / px;
                quad(b, m, x, a, x + full, z, color, color);
                quad(b, m, x + w - full, a, x + w, z, color, color);
                quad(b, m, x + full, a, x + full + px, z, alpha(color, part), alpha(color, part));
                quad(b, m, x + w - full - px, a, x + w - full, z, alpha(color, part), alpha(color, part));
            }
        }
        g.flush();
    }

    public static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        roundRect(g, cx - r, cy - r, r * 2, r * 2, r, color);
    }

    // ---------- Texte ----------
    /**
     * Texte qui tient dans w : s'il est trop long, il défile horizontalement (marquee) au lieu d'être coupé.
     * Les codes de format en tête (§l…) sont conservés.
     */
    public static String clip(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        int p = 0;
        while (p + 1 < s.length() && s.charAt(p) == '§') p += 2;
        String fmt = s.substring(0, p), body = s.substring(p);
        // Au repos, le début suivi de « … » ; de temps en temps, le texte défile jusqu'à la fin.
        String tail = f.plainSubstrByWidth(body, w, true);
        int max = body.length() - tail.length();
        if (max > 60) return cut(f, s, w); // texte long (message) : on ne le fait pas défiler
        long step = 140, rest = 6000, end = 1600;
        long t = (System.currentTimeMillis() + (s.hashCode() & 0xFFF)) % (rest + max * step + end);
        if (t < rest) return cut(f, s, w);
        int off = (int) Math.min(max, (t - rest) / step);
        if (off > 0 && off < body.length() && Character.isLowSurrogate(body.charAt(off))) off++;
        return fmt + f.plainSubstrByWidth(body.substring(off), w);
    }

    /** Coupe avec « … » (sans défilement). */
    public static String cut(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        s = f.plainSubstrByWidth(s, Math.max(0, w - f.width("…")));
        while (!s.isEmpty() && f.width(s + "…") > w) s = s.substring(0, s.length() - 1);
        if (!s.isEmpty() && Character.isHighSurrogate(s.charAt(s.length() - 1))) s = s.substring(0, s.length() - 1);
        return s.stripTrailing() + "…";
    }

    public static List<String> wrap(Font f, String s, int w) {
        List<String> out = new ArrayList<>();
        for (var line : f.split(net.minecraft.network.chat.Component.literal(s), Math.max(10, w))) {
            StringBuilder sb = new StringBuilder();
            line.accept((i, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            out.add(sb.toString());
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    public static void text(GuiGraphics g, String s, int x, int y, int color) {
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, x, y, color, false);
    }

    public static void centered(GuiGraphics g, String s, int cx, int y, int color) {
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, cx - font().width(s) / 2, y, color, false);
    }

    public static void scaled(GuiGraphics g, String s, float x, float y, float scale, int color, boolean center) {
        exact(g, s, x, y, scale, snap(g, scale), color, center);
    }

    /** Dessine à l'échelle k, centré en hauteur sur la ligne prévue pour {@code scale}. */
    private static void exact(GuiGraphics g, String s, float x, float y, float scale, float k, int color, boolean center) {
        g.pose().pushPose();
        g.pose().translate(x, y + (scale - k) * 4, 0);
        g.pose().scale(k, k, 1);
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, center ? -font().width(s) / 2 : 0, 0, color, false);
        g.pose().popPose();
    }

    /** Texte secondaire (petit), aligné à gauche et coupé à {@code maxW} pixels. */
    public static void small(GuiGraphics g, String s, float x, float y, int maxW, int color) {
        float k = snap(g, SMALL);
        scaled(g, cut(font(), s, (int) (maxW / k)), x, y, SMALL, color, false);
    }

    /** Libellé d'une liste ; trop long, il défile de temps en temps. */
    public static void label(GuiGraphics g, String s, float x, float y, int maxW, int color) {
        float k = snap(g, SMALL);
        scaled(g, clip(font(), s, (int) (maxW / k)), x, y, SMALL, color, false);
    }

    /** Texte secondaire aligné à droite sur {@code right} ; renvoie sa largeur en pixels. */
    public static int smallRight(GuiGraphics g, String s, float right, float y, int color) {
        float tw = font().width(s) * snap(g, SMALL);
        scaled(g, s, right - tw, y, SMALL, color, false);
        return (int) Math.ceil(tw);
    }

    /** Bouton arrondi avec son texte centré (sans zone de clic). */
    public static void pill(GuiGraphics g, String s, int x, int y, int w, int h, int bg, int fg) {
        roundRect(g, x, y, w, h, Math.min(9, h / 2), bg);
        fit(g, s, x + w / 2f, y + (h - 6) / 2f, w - 6, SMALL, fg, true);
    }

    /** Texte à l'échelle {@code scale}, réduite si besoin pour tenir dans {@code maxW} pixels. */
    public static void fit(GuiGraphics g, String s, float x, float y, int maxW, float scale, int color, boolean center) {
        int tw = font().width(s);
        float k = snap(g, scale);
        if (tw * k > maxW && tw > 0) {
            float d = density(g), want = Math.max(0.4f, maxW / (float) tw), down = (float) Math.floor(want * d + 0.01f) / d;
            k = !com.minephone.client.Hd.lisse() && down >= 0.6f ? down : want;
        }
        exact(g, s, x, y, scale, k, color, center);
    }

    public static String duration(long ms) {
        long s = ms / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    /** Instant du monde (getDayTime) correspondant à une heure réelle, estimé depuis l'heure du monde actuelle. */
    public static long gt(long ts) {
        var l = Minecraft.getInstance().level;
        if (l == null) return 0;
        return fr.lapapeterie.temps.WorldCalendar.gameTimeAt(ts, l.getDayTime());
    }

    /** Heure du monde « HH:mm » d'un instant du monde. */
    public static String hm(long gt) {
        return fr.lapapeterie.temps.Horloge.text(gt);
    }

    /** Heure Minecraft d'un horodatage réel. */
    public static String time(long ts) {
        return hm(gt(ts));
    }

    /** « 22/03/2010 » (date du monde) d'un horodatage réel. */
    public static String dateNum(long ts) {
        return fr.lapapeterie.temps.WorldCalendar.ofTime(gt(ts)).numeric();
    }

    /** « 22/03 14:05 » (date et heure du monde) d'un horodatage réel. */
    public static String dateTime(long ts) {
        String n = dateNum(ts);
        return n.substring(0, 5) + " " + time(ts);
    }

    /** « Mardi 22 Mars 2010 » d'un horodatage réel. */
    public static String dateFull(long ts) {
        return fr.lapapeterie.temps.WorldCalendar.ofTime(gt(ts)).full();
    }

    /** Heure du monde Minecraft (6:00 au lever du jour). */
    public static String gameTime() {
        var l = Minecraft.getInstance().level;
        if (l == null) return "--:--";
        return fr.lapapeterie.temps.Horloge.text(l);
    }

    /**
     * Heure Minecraft d'un message : « 14:05 » le jour même, sinon « Jour 12 · 14:05 ». Utilise l'heure du monde
     * enregistrée à l'envoi ({@code gt}) ; pour un ancien message sans elle, estimée depuis l'heure réelle.
     */
    public static String gameStamp(net.minecraft.nbt.CompoundTag m) {
        var l = Minecraft.getInstance().level;
        if (l == null) return day(m.getLong("ts"));
        long now = l.getDayTime();
        long gt = m.contains("gt") ? m.getLong("gt") : fr.lapapeterie.temps.WorldCalendar.gameTimeAt(m.getLong("ts"), now);
        if (gt < 0) gt = 0;
        String hm = hm(gt);
        long dayOf = fr.lapapeterie.temps.WorldCalendar.dayOf(gt), today = fr.lapapeterie.temps.WorldCalendar.dayOf(now); // même « Jour N » que l'écran du téléphone
        return dayOf == today ? hm : fr.lapapeterie.temps.WorldCalendar.ofTime(gt).shortText() + " · " + hm;
    }

    /** Date courte d'une liste : « 14:05 » le jour même, « Hier », sinon « 22/03 ». */
    public static String when(long ts) {
        var l = Minecraft.getInstance().level;
        long g = gt(ts);
        if (l == null) return hm(g);
        long d = fr.lapapeterie.temps.WorldCalendar.dayOf(l.getDayTime()) - fr.lapapeterie.temps.WorldCalendar.dayOf(g);
        return d <= 0 ? hm(g) : d == 1 ? "Hier" : fr.lapapeterie.temps.WorldCalendar.ofTime(g).numeric().substring(0, 5);
    }

    /** « 14:05 » le jour même (du monde), sinon « Mar. 22 Mars ». */
    public static String day(long ts) {
        var l = Minecraft.getInstance().level;
        long g = gt(ts);
        if (l != null && fr.lapapeterie.temps.WorldCalendar.dayOf(g) == fr.lapapeterie.temps.WorldCalendar.dayOf(l.getDayTime())) return hm(g);
        return fr.lapapeterie.temps.WorldCalendar.ofTime(g).shortText();
    }

    /** Icône Wi-Fi (éventail, 9 x 7 px). */
    public static void wifiIcon(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 2, y, x + 7, y + 1, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c);
        g.fill(x + 7, y + 1, x + 8, y + 2, c);
        g.fill(x, y + 2, x + 1, y + 3, c);
        g.fill(x + 8, y + 2, x + 9, y + 3, c);
        g.fill(x + 3, y + 3, x + 6, y + 4, c);
        g.fill(x + 2, y + 4, x + 3, y + 5, c);
        g.fill(x + 6, y + 4, x + 7, y + 5, c);
        g.fill(x + 4, y + 5, x + 5, y + 7, c);
    }

    /** Globe barré : pas de connexion. */
    public static void globeOff(GuiGraphics g, int x, int y, int c, int cross) {
        for (int a = 0; a < 32; a++) {
            int px = x + 4 + (int) Math.round(Math.cos(a * Math.PI / 16) * 4), py = y + 4 + (int) Math.round(Math.sin(a * Math.PI / 16) * 4);
            g.fill(px, py, px + 1, py + 1, c);
        }
        g.fill(x, y + 4, x + 9, y + 5, c);
        g.fill(x + 4, y, x + 5, y + 9, c);
        g.fill(x + 1, y + 2, x + 8, y + 3, c);
        g.fill(x + 1, y + 6, x + 8, y + 7, c);
        for (int i = 0; i < 5; i++) {
            g.fill(x + 5 + i, y + 5 + i, x + 6 + i, y + 6 + i, cross);
            g.fill(x + 9 - i, y + 5 + i, x + 10 - i, y + 6 + i, cross);
        }
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- Fonds d'écran ----------
    public static final String[] WALLPAPERS = {"Titane bordeaux", "Océan", "Aurore", "Nuit", "Forêt", "Lavande", "Coucher de soleil", "Graphite"};

    public static void wallpaper(GuiGraphics g, int x, int y, int w, int h) {
        long wp = ClientPhone.settings().getLong("wallPhoto");
        if (wp > 0) {
            var p = com.minephone.client.PhotoCache.get(wp);
            if (p != null) {
                // Remplit l'écran en gardant les proportions (recadrage au centre).
                float s = Math.max(w / (float) p.w(), h / (float) p.h());
                int dw = (int) (p.w() * s), dh = (int) (p.h() * s);
                g.blit(p.tex(), x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0, 0, p.w(), p.h(), p.w(), p.h());
                return;
            }
        }
        int i = ClientPhone.setting("wallpaper", 0);
        if (i >= 0 && i <= 6) {
            com.minephone.client.Hd.cover(g, com.minephone.client.Hd.wall("phone" + i), 720, 1480, x, y, w, h);
            return;
        }
        switch (i) {
            case 0 -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF3A0E16, 0xFF1A0508);
                // Courbes lumineuses façon fond d'écran d'origine
                int r = Math.max(5, w / 7);
                for (int k = 0; k < 4; k++) {
                    int yy = y + h * (2 * k + 1) / 9;
                    int sx = x + (k % 2 == 0 ? w / 3 : w / 5);
                    g.fill(sx + r, yy - 3, x + w, yy + 4, 0x40B04858);
                    g.fill(sx + r, yy, x + w, yy + 1, 0xFFF0B0BC);
                    for (int a = 0; a <= r; a++) {
                        double ang = Math.PI / 2 * a / r;
                        int px = sx + r - (int) Math.round(Math.sin(ang) * r);
                        int py = yy + r - (int) Math.round(Math.cos(ang) * r);
                        g.fill(px - 1, py - 1, px + 2, py + 2, 0x50B04858);
                        g.fill(px, py, px + 1, py + 1, 0xFFF0B0BC);
                    }
                    g.fill(sx - 3, yy + r, sx + 4, yy + h / 9 + r, 0x40B04858);
                    g.fill(sx, yy + r, sx + 1, yy + h / 9 + r, 0xFFF0B0BC);
                }
            }
            case 1 -> g.fillGradient(x, y, x + w, y + h, 0xFF0B4F8A, 0xFF02132B);
            case 2 -> {
                g.fillGradient(x, y, x + w, y + h / 2, 0xFF1D3B5C, 0xFF1C8F7A);
                g.fillGradient(x, y + h / 2, x + w, y + h, 0xFF1C8F7A, 0xFF0A1F2A);
            }
            case 3 -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF0B0B1E, 0xFF000000);
                java.util.Random r;
                r = new java.util.Random(7);
                for (int k = 0; k < 40; k++) {
                    int sx = x + r.nextInt(w), sy = y + r.nextInt(h);
                    g.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFFFF);
                }
            }
            case 4 -> g.fillGradient(x, y, x + w, y + h, 0xFF2E7D32, 0xFF0B2A12);
            case 5 -> g.fillGradient(x, y, x + w, y + h, 0xFFB39DDB, 0xFF4527A0);
            case 6 -> {
                g.fillGradient(x, y, x + w, y + h / 2, 0xFF2B1B5C, 0xFFFF7E5F);
                g.fillGradient(x, y + h / 2, x + w, y + h, 0xFFFF7E5F, 0xFFFEB47B);
            }
            default -> g.fillGradient(x, y, x + w, y + h, 0xFF48484A, 0xFF1C1C1E);
        }
    }
}
