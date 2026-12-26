package com.cinematv.client.cinema;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Dessin des panneaux de cinéma, avec la police des menus. Sans classe de Minecraft : les aperçus se font hors du jeu. */
final class SignArt {
    /** Couleurs au choix : or, rouge, orange, vert, turquoise, bleu, violet, blanc. */
    static final int[] COLORS = {0xE3AE4F, 0xE5484D, 0xF0803C, 0x4CC38A, 0x3CC4C4, 0x4C8DFF, 0xA66BFF, 0xF2F0EA};
    private static final int NIGHT = 0x0B0E14, INK = 0x14110A, WHITE = 0xF5F3EE, SOFT = 0xA9AEBB, GREEN = 0x5FD08A, RED = 0xFF6B5E;

    /** Séance montrée par un panneau de salle. {@code part} : avancement de 0 à 1, ou -1. {@code tone} : 0 discret, 1 couleur, 2 vert, 3 rouge.
     * {@code poster} : largeur sur hauteur de l'affiche à droite, ou 0 ; l'image elle-même est posée par-dessus. */
    record Room(String number, String name, String status, int tone, String film, String big, String line, float part, float poster) {}

    record Row(String hour, String film, String hall, String state, int tone) {}

    private static final Font[] FONTS = new Font[3];

    private SignArt() {}

    private static synchronized Font font(int weight, float size) {
        int i = weight >= 700 ? 2 : weight >= 600 ? 1 : 0;
        if (FONTS[i] == null) {
            try (InputStream in = SignArt.class.getResourceAsStream("/assets/lapapeterie_qualityoflife/menu/outfit_" + new int[]{400, 600, 700}[i] + ".ttf")) {
                FONTS[i] = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                FONTS[i] = new Font(Font.SANS_SERIF, i > 0 ? Font.BOLD : Font.PLAIN, 12);
            }
        }
        return FONTS[i].deriveFont(size);
    }

    /** Pinceau et mesures communes. */
    private static final class Pen {
        final BufferedImage img;
        final Graphics2D g;
        final int w, h, accent;

        Pen(int w, int h, int color) {
            this.w = w;
            this.h = h;
            accent = COLORS[Math.floorMod(color, COLORS.length)];
            img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setPaint(new GradientPaint(0, 0, new Color(0x161B26), 0, h, new Color(NIGHT)));
            g.fillRect(0, 0, w, h);
        }

        Color c(int rgb, float a) {
            return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Math.round(a * 255));
        }

        int tone(int t) {
            return t == 1 ? accent : t == 2 ? GREEN : t == 3 ? RED : SOFT;
        }

        float width(String s, int weight, float size) {
            return (float) font(weight, size).getStringBounds(s, g.getFontRenderContext()).getWidth();
        }

        /** Plus grande taille, au plus {@code size}, qui tient dans {@code max}. */
        float size(String s, int weight, float size, float max) {
            float l = width(s, weight, size);
            return l <= max ? size : size * max / l;
        }

        /** {@code align} : 0 gauche, 0.5 centre, 1 droite ; {@code cy} : milieu des capitales. */
        void text(String s, float x, float cy, int weight, float size, Color c, float align) {
            g.setFont(font(weight, size));
            g.setColor(c);
            g.drawString(s, x - width(s, weight, size) * align, cy + size * 0.35f);
        }

        void round(float x, float y, float w, float h, float r, java.awt.Paint p) {
            g.setPaint(p);
            g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r));
        }

        /** Coupe en {@code n} lignes au plus, « … » à la fin s'il manque de la place. */
        List<String> lines(String s, int weight, float size, float max, int n) {
            List<String> out = new ArrayList<>();
            String l = "";
            for (String word : s.split(" ")) {
                String t = l.isEmpty() ? word : l + " " + word;
                if (!l.isEmpty() && width(t, weight, size) > max) {
                    out.add(l);
                    l = word;
                } else l = t;
            }
            out.add(l);
            boolean cut = out.size() > n;
            while (out.size() > n) out.remove(out.size() - 1);
            for (int i = 0; i < out.size(); i++) out.set(i, clip(out.get(i), weight, size, max, cut && i == n - 1));
            return out;
        }

        String clip(String s, int weight, float size, float max, boolean force) {
            if (!force && width(s, weight, size) <= max) return s;
            while (!s.isEmpty() && width(s + "…", weight, size) > max) s = s.substring(0, s.length() - 1);
            return s.stripTrailing() + "…";
        }

        /** Titre sur une ou deux lignes, réduit s'il le faut ; renvoie le bas du texte. */
        float title(String s, float x, float y, float max, float height, float size, float align) {
            List<String> l;
            for (float full = size; ; size *= 0.94f) { // trois lignes au plus, et pas moins de la moitié de la taille voulue
                l = lines(s, 600, size, max, Math.max(1, Math.min(3, (int) (height / (size * 1.12f)))));
                if (!l.get(l.size() - 1).endsWith("…") && l.size() * size * 1.12f <= height || size < full * 0.5f) break;
            }
            for (int i = 0; i < l.size(); i++) text(l.get(i), x, y + size * (0.56f + i * 1.12f), 600, size, c(WHITE, 1), align);
            return y + l.size() * size * 1.12f;
        }

        BufferedImage done() {
            g.dispose();
            return img;
        }
    }

    /** Affiche vide, en chargement ou en erreur. */
    static BufferedImage message(int w, int h, String title, String sub) {
        Pen p = new Pen(w, h, 0);
        float m = Math.min(w, h) * 0.08f, s = Math.min(w * 0.11f, h * 0.12f);
        p.g.setColor(p.c(WHITE, 0.14f));
        p.g.setStroke(new BasicStroke(Math.max(1.5f, m * 0.12f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{m * 0.7f, m * 0.6f}, 0));
        p.g.draw(new RoundRectangle2D.Float(m, m, w - 2 * m, h - 2 * m, m, m));
        List<String> l = p.lines(sub, 400, s * 0.6f, w - 4 * m, 3);
        float y = h / 2f - l.size() * s * 0.4f;
        p.text(title, w / 2f, y, 600, p.size(title, 600, s, w - 4 * m), p.c(p.accent, 1), 0.5f);
        for (int i = 0; i < l.size(); i++) p.text(l.get(i), w / 2f, y + s * (1.15f + i * 0.8f), 400, s * 0.6f, p.c(SOFT, 1), 0.5f);
        return p.done();
    }

    /** Bandeau au-dessus d'une affiche. */
    static BufferedImage band(int w, int h, String text, boolean lit) {
        Pen p = new Pen(w, h, 0);
        String s = text.toUpperCase(java.util.Locale.FRENCH);
        if (lit) {
            p.g.setPaint(new GradientPaint(0, 0, new Color(0xFFF7E6), 0, h, new Color(0xF3DDB4)));
            p.g.fillRect(0, 0, w, h);
        }
        p.text(s, w / 2f, h / 2f, 700, p.size(s, 700, h * 0.62f, w * 0.92f), lit ? p.c(INK, 1) : p.c(p.accent, 1), 0.5f);
        return p.done();
    }

    /** Grand numéro ou nom de salle, seul. */
    static BufferedImage number(int w, int h, String number, String name, int color) {
        Pen p = new Pen(w, h, color);
        plaque(p, 0, 0, w, h, number, name);
        return p.done();
    }

    private static void plaque(Pen p, float x, float y, float w, float h, String number, String name) {
        Color a = p.c(p.accent, 1), b = a.darker();
        p.g.setPaint(new GradientPaint(0, y, a, 0, y + h, new Color((a.getRed() + b.getRed()) / 2, (a.getGreen() + b.getGreen()) / 2, (a.getBlue() + b.getBlue()) / 2)));
        p.g.fill(new Rectangle2D.Float(x, y, w, h));
        boolean sub = !name.isEmpty() && !name.equalsIgnoreCase(number);
        float s = p.size(number, 700, h * (sub ? 0.66f : 0.78f), w * 0.8f);
        p.text(number, x + w / 2, y + h * (sub ? 0.44f : 0.5f), 700, s, p.c(INK, 1), 0.5f);
        if (sub) {
            float k = p.size(name, 600, h * 0.13f, w * 0.84f);
            p.text(name, x + w / 2, y + h * 0.86f, 600, k, p.c(INK, 0.8f), 0.5f);
        }
    }

    /** Côté du numéro : en largeur si le panneau est large, sinon en hauteur. */
    private static float side(float w, float h) { return w >= h * 1.25f ? Math.min(w * 0.36f, h) : h * 0.38f; }

    /** Place de l'affiche, à droite du film : x, y, largeur, hauteur. */
    static float[] poster(float w, float h, float ratio) {
        boolean wide = w >= h * 1.25f;
        float side = side(w, h), bx = wide ? side : 0, by = wide ? 0 : side, bw = w - bx, bh = h - by, m = Math.min(bw, bh) * 0.09f;
        float ph = Math.min(bh - 2 * m, bw * 0.42f / ratio), pw = ph * ratio;
        return new float[]{w - m - pw, by + (bh - ph) / 2, pw, ph};
    }

    /** Panneau à l'entrée d'une salle : numéro, film, heure. En largeur ou en hauteur selon sa forme. */
    static BufferedImage room(int w, int h, Room r, int color) {
        Pen p = new Pen(w, h, color);
        boolean wide = w >= h * 1.25f;
        float side = side(w, h);
        if (wide) plaque(p, 0, 0, side, h, r.number, r.name);
        else plaque(p, 0, 0, w, side, r.number, r.name);
        float bx = wide ? side : 0, by = wide ? 0 : side, bw = w - bx, bh = h - by, m = Math.min(bw, bh) * 0.09f, x = bx + m, in = bw - 2 * m, y = by + m;
        if (r.poster > 0) {
            float cut = poster(w, h, r.poster)[2] + m;
            bw -= cut;
            in -= cut;
        }
        // état de la séance, dans une pastille
        float cs = Math.min(bh * 0.085f, bw * 0.06f), ch = cs * 1.8f;
        cs = p.size(r.status, 600, cs, in - ch);
        int tone = p.tone(r.tone);
        p.round(x, y, p.width(r.status, 600, cs) + ch, ch, ch / 2, p.c(tone, 0.2f));
        p.text(r.status, x + ch / 2, y + ch / 2, 600, cs, p.c(r.tone == 0 ? WHITE : tone, 1), 0);
        y += ch + m * 0.7f;
        float foot = r.part >= 0 ? m * 0.9f : 0, bottom = h - m - foot;
        float hs = r.big.isEmpty() ? 0 : p.size(r.big, 700, Math.min(bh * 0.24f, in * 0.3f), in * (wide ? 0.5f : 1)), ls = Math.min(bh * 0.075f, bw * 0.055f);
        float low = r.big.isEmpty() ? r.line.isEmpty() ? 0 : ls * 1.4f : wide || r.line.isEmpty() ? hs * 0.95f : hs * 0.95f + ls * 1.6f;
        p.title(r.film, x, y, in, bottom - low - m * 0.4f - y, Math.min(bh * 0.2f, bw * 0.12f), 0);
        if (!r.big.isEmpty()) p.text(r.big, x, bottom - low + hs * 0.55f, 700, hs, p.c(p.accent, 1), 0);
        if (!r.line.isEmpty()) {
            float room = wide && !r.big.isEmpty() ? in - p.width(r.big, 700, hs) - m : in;
            float k = p.size(r.line, 400, ls, room);
            if (wide && !r.big.isEmpty()) p.text(r.line, x + in, bottom - low + hs * 0.55f, 400, k, p.c(SOFT, 1), 1);
            else p.text(r.line, x, bottom - ls * 0.5f, 400, k, p.c(SOFT, 1), 0);
        }
        if (r.part >= 0) {
            float t = m * 0.28f, ty = h - m - t;
            p.round(x, ty, in, t, t / 2, p.c(WHITE, 0.16f));
            p.round(x, ty, Math.max(t, in * Math.min(1, r.part)), t, t / 2, p.c(p.accent, 1));
        }
        return p.done();
    }

    /** Programme de toutes les salles, comme dans un hall. */
    static BufferedImage programme(int w, int h, String cinema, String clock, List<Row> rows, int color) {
        Pen p = new Pen(w, h, color);
        float head = Math.min(h * 0.17f, w * 0.13f), m = head * 0.35f, s = head * 0.42f;
        p.g.setPaint(new GradientPaint(0, 0, p.c(p.accent, 0.22f), 0, head, p.c(p.accent, 0.08f)));
        p.g.fill(new Rectangle2D.Float(0, 0, w, head));
        p.g.setColor(p.c(p.accent, 1));
        p.g.fill(new Rectangle2D.Float(0, head, w, Math.max(2, head * 0.03f)));
        float cw = p.width(clock, 600, s);
        p.text(clock, w - m, head / 2, 600, s, p.c(p.accent, 1), 1);
        p.text(p.clip(cinema, 700, s, w - 3 * m - cw, false), m, head / 2, 700, s, p.c(WHITE, 1), 0);
        float top = head * 1.1f, line = Math.max(head * 0.62f, Math.min(head * 0.95f, (h - top) / Math.max(4, rows.size())));
        int n = Math.min(rows.size(), (int) ((h - top) / line));
        if (n == 0) {
            p.text("Aucune séance prévue aujourd'hui", w / 2f, (h + top) / 2, 400, p.size("Aucune séance prévue aujourd'hui", 400, s, w - 2 * m), p.c(SOFT, 1), 0.5f);
            return p.done();
        }
        float f = line * 0.42f, hour = p.width("00h00", 700, f) + m, hall = 0, state = 0;
        for (Row r : rows.subList(0, n)) {
            hall = Math.max(hall, p.width(r.hall, 600, f * 0.8f));
            state = Math.max(state, r.state.isEmpty() ? 0 : p.width(r.state, 600, f * 0.72f));
        }
        hall = Math.min(hall, w * 0.24f);
        state = Math.min(state, w * 0.2f);
        for (int i = 0; i < n; i++) {
            Row r = rows.get(i);
            float y = top + i * line, cy = y + line / 2;
            if (i % 2 == 1) p.round(m * 0.4f, y, w - m * 0.8f, line, line * 0.2f, p.c(WHITE, 0.05f));
            p.text(r.hour, m, cy, 700, p.size(r.hour, 700, f, hour - m * 0.6f), p.c(p.accent, 1), 0);
            float right = w - m;
            if (state > 0) {
                p.text(p.clip(r.state, 600, f * 0.72f, state + 1, false), right, cy, 600, f * 0.72f, p.c(p.tone(r.tone), 1), 1);
                right -= state + m * 0.7f;
            }
            float hs = f * 0.8f, bw = hall + hs;
            p.round(right - bw, cy - hs * 0.9f, bw, hs * 1.8f, hs * 0.45f, p.c(WHITE, 0.1f));
            p.text(p.clip(r.hall, 600, hs, hall + 1, false), right - bw / 2, cy, 600, hs, p.c(WHITE, 1), 0.5f);
            right -= bw + m * 0.7f;
            p.text(p.clip(r.film, 600, f, right - m - hour, false), m + hour, cy, 600, f, p.c(WHITE, 1), 0);
        }
        return p.done();
    }
}
