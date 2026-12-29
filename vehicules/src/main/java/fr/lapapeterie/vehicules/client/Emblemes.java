package fr.lapapeterie.vehicules.client;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

import static fr.lapapeterie.vehicules.client.CompteurArt.rond;

/** Emblèmes des marques sur les compteurs, simplifiés. Mêmes tracés que les clés ({@code tools/modeles/cles.py}). x, y : centre ; r : demi-hauteur. */
final class Emblemes {
    private static final Color CHROME = new Color(0xE6EBF0), NOIR = new Color(0x0B0C0E), OR = new Color(0xE2B24A), ROUGE = new Color(0xC2202A), BLEU = new Color(0x1C69D4);
    private static final float[] ECU = {0, 1, .33f, .72f, .64f, .3f, .78f, -.2f, .78f, -.86f, .39f, -.93f, 0, -1, -.39f, -.93f, -.78f, -.86f, -.78f, -.2f, -.64f, .3f, -.33f, .72f};
    private static final float[] CHEVAL = {-.10f, .95f, .06f, .95f, .10f, .55f, .30f, .28f, .44f, .60f, .36f, .92f, .54f, .92f, .62f, .55f, .52f, .10f, .44f, -.10f, .62f, -.34f, .80f, -.30f, .70f, -.52f, .46f, -.46f, .30f, -.24f,
            .10f, -.42f, -.02f, -.74f, -.12f, -.96f, -.20f, -.84f, -.46f, -.66f, -.42f, -.54f, -.22f, -.56f, -.24f, -.30f, -.52f, -.40f, -.66f, -.20f, -.56f, -.14f, -.44f, -.26f, -.26f, -.08f, -.52f, .02f, -.56f, .22f, -.46f, .22f,
            -.40f, .08f, -.12f, .14f, -.06f, .50f};
    private static final float[] T = {0, 1, .20f, -.30f, .26f, -.52f, .50f, -.50f, .66f, -.36f, .72f, -.52f, .62f, -.66f, .30f, -.72f, 0, -.60f, -.30f, -.72f, -.62f, -.66f, -.72f, -.52f, -.66f, -.36f, -.50f, -.50f, -.26f, -.52f, -.20f, -.30f};

    private Emblemes() {}

    private static Path2D trace(float[] p, float x, float y, float l, float h) {
        Path2D t = new Path2D.Float();
        for (int i = 0; i < p.length; i += 2) {
            if (i == 0) t.moveTo(x + p[0] * l, y + p[1] * h);
            else t.lineTo(x + p[i] * l, y + p[i + 1] * h);
        }
        t.closePath();
        return t;
    }

    private static void plein(Graphics2D g, Color c, java.awt.Shape s) {
        g.setColor(c);
        g.fill(s);
    }

    private static void cercle(Graphics2D g, Color c, float x, float y, float r, float e) {
        g.setColor(c);
        g.setStroke(new BasicStroke(e));
        g.draw(rond(x, y, r));
    }

    static void audi(Graphics2D g, float x, float y, float r) {
        for (int i = -3; i <= 3; i += 2) cercle(g, CHROME, x + i * r * .75f, y, r, r * .2f);
    }

    static void mercedes(Graphics2D g, float x, float y, float r) {
        float[] e = new float[12];
        for (int k = 0; k < 6; k++) {
            double t = Math.toRadians(-90 + 60 * k), d = k % 2 == 0 ? .97 : .17;
            e[2 * k] = (float) (Math.cos(t) * d);
            e[2 * k + 1] = (float) (Math.sin(t) * d);
        }
        plein(g, CHROME, trace(e, x, y, r, r));
        cercle(g, CHROME, x, y, r, r * .11f);
    }

    static void bmw(Graphics2D g, float x, float y, float r) {
        plein(g, NOIR, rond(x, y, r));
        float q = r * .62f;
        for (int k = 0; k < 4; k++) plein(g, k % 2 == 0 ? Color.WHITE : BLEU, new Arc2D.Float(x - q, y - q, 2 * q, 2 * q, 90 * k, 90, Arc2D.PIE));
        cercle(g, CHROME, x, y, r, r * .08f);
        cercle(g, CHROME, x, y, q, r * .06f);
    }

    static void porsche(Graphics2D g, float x, float y, float r) {
        Path2D ecu = trace(ECU, x, y, r, r);
        plein(g, OR, ecu);
        var avant = g.getClip();
        g.clip(ecu);
        for (int k = 0; k < 5; k++) {
            float d = r * (.1f + k * .15f), l = r * .1f;
            g.setColor(k % 2 == 0 ? ROUGE : NOIR);
            g.fill(new Rectangle2D.Float(x + d, y - r * .68f, l, r * .66f));
            g.fill(new Rectangle2D.Float(x - d - l, y + r * .02f, l, r * .9f));
        }
        g.setClip(avant);
        g.setColor(NOIR);
        g.setStroke(new BasicStroke(r * .07f));
        g.draw(ecu);
        plein(g, OR, trace(ECU, x, y, r * .44f, r * .42f));
        plein(g, NOIR, trace(CHEVAL, x, y, r * .3f, r * .33f));
    }

    static void tesla(Graphics2D g, float x, float y, float r) {
        plein(g, CHROME, trace(T, x, y, r, r));
        g.setStroke(new BasicStroke(r * .11f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        Path2D t = new Path2D.Float();
        t.moveTo(x - .8f * r, y - .74f * r);
        t.quadTo(x, y - 1.12f * r, x + .8f * r, y - .74f * r);
        g.draw(t);
    }
}
