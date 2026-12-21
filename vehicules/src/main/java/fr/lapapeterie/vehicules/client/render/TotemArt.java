package fr.lapapeterie.vehicules.client.render;

import java.util.List;

/** Dessin du totem de prix : socle, montants, enseigne, lignes de prix à afficheurs, chapeau. */
public final class TotemArt {
    private static final int BODY = 0xFF4E5257;
    private static final int PILLAR = 0xFFB9BEC4;
    private static final int STONE = 0xFF76716A;
    private static final int DARK = 0xFF23262A;
    private static final int LED_BG = 0xFF0A0A0A;
    private static final int LED = 0xFF4A3D;
    private static final int BOLT = 0xFF6D7278;

    public record Row(String price, String name) {}

    private TotemArt() {}

    /** Structure (identique devant et derrière). {@code w} x {@code h} en blocs, x de -0,5 à w-0,5. */
    public static void body(Canvas c, int w, int h, int accent) {
        float left = -0.5F;
        float right = w - 0.5F;
        // Socle en pierre à deux marches avec joints
        c.box(left - 0.03F, 0F, -0.53F, right + 0.03F, 0.16F, 0.53F, Canvas.shade(STONE, 0.75F));
        c.box(left, 0.16F, -0.5F, right, 0.36F, 0.5F, STONE);
        // Corps en retrait entre deux montants en aluminium
        c.box(left + 0.06F, 0.36F, -0.44F, right - 0.06F, h - 0.2F, 0.44F, BODY);
        for (float x : new float[] {left, right - 0.1F}) {
            c.box(x, 0.36F, -0.49F, x + 0.1F, h - 0.2F, 0.49F, PILLAR);
            c.box(x - 0.01F, 0.36F, -0.5F, x + 0.11F, 0.46F, 0.5F, DARK);
        }
        // Corniche, chapeau de couleur et liseré lumineux
        c.box(left - 0.02F, h - 0.2F, -0.51F, right + 0.02F, h - 0.16F, 0.51F, DARK);
        c.box(left - 0.03F, h - 0.16F, -0.53F, right + 0.03F, h - 0.04F, 0.53F, accent);
        c.box(left, h - 0.04F, -0.5F, right, h, 0.5F, Canvas.shade(accent, 0.7F));
    }

    /** Une face (avant ou arrière) : montants boulonnés, enseigne, prix, plaque de pied. */
    public static void face(Canvas c, int w, int h, int accent, String station, List<Row> rows) {
        float left = -0.5F;
        float right = w - 0.5F;
        float x1 = left + 0.12F;
        float x2 = right - 0.12F;
        float width = x2 - x1;
        float cx = (x1 + x2) / 2;
        float z = 0.446F;

        for (float px : new float[] {left + 0.05F, right - 0.05F}) {
            c.rect(px - 0.008F, 0.5F, px + 0.008F, h - 0.26F, 0.492F, Canvas.shade(PILLAR, 0.8F), false);
            for (float y = 0.56F; y < h - 0.3F; y += 0.7F) {
                c.rect(px - 0.02F, y, px + 0.02F, y + 0.04F, 0.494F, BOLT, false);
            }
        }

        // Enseigne : caisson, logo goutte, nom
        float signTop = h - 0.24F;
        float signH = Math.max(0.46F, Math.min(1.0F, h * 0.17F));
        float signBottom = signTop - signH;
        c.rect(x1, signBottom, x2, signTop, z, DARK, false);
        c.frame(x1, signBottom, x2, signTop, z + 0.003F, 0.022F, PILLAR);
        float nameLeft = x1 + 0.04F;
        if (w > 1) {
            float r = signH * 0.3F;
            drop(c, x1 + 0.08F + r, (signTop + signBottom) / 2 - r * 0.25F, r, z + 0.006F, accent);
            nameLeft = x1 + 0.12F + 2 * r;
        }
        float nameW = x2 - 0.04F - nameLeft;
        String name = station.toUpperCase();
        float nameSize = c.fit(name, nameW, signH * 0.5F);
        c.text(name, nameLeft + nameW / 2, (signTop + signBottom) / 2 + nameSize / 2, z + 0.008F, nameSize, 0xFFFFFF, 1);

        // Bandeau « CARBURANTS » entre deux filets
        float bandH = Math.min(0.28F, signH * 0.45F);
        float bandTop = signBottom - 0.05F;
        float bandBottom = bandTop - bandH;
        c.rect(x1, bandBottom, x2, bandTop, z, accent, false);
        c.rect(x1, bandTop - 0.018F, x2, bandTop, z + 0.003F, Canvas.shade(accent, 1.35F), false);
        c.rect(x1, bandBottom, x2, bandBottom + 0.018F, z + 0.003F, Canvas.shade(accent, 0.65F), false);
        float bandSize = c.fit("CARBURANTS", width - 0.08F, bandH * 0.55F);
        c.text("CARBURANTS", cx, bandTop - (bandH - bandSize) / 2 - 0.005F, z + 0.006F, bandSize, 0xFFFFFF, 1);

        // Plaque de pied
        float footBottom = 0.44F;
        // Petit totem : pas de plaque de pied, la place revient aux prix
        boolean plate = h >= 3;
        float footTop = plate ? footBottom + 0.14F : footBottom - 0.02F;
        if (plate) {
            c.rect(x1, footBottom, x2, footTop, z, DARK, false);
            String foot = w > 1 ? "OUVERT 24H/24  •  CB" : "24H/24";
            float footSize = c.fit(foot, width - 0.06F, 0.07F);
            c.text(foot, cx, footBottom + (0.14F + footSize) / 2, z + 0.004F, footSize, 0x9FD6FF, 1);
        }

        if (rows.isEmpty()) {
            return;
        }
        float top = bandBottom - 0.06F;
        float rowH = Math.min(0.9F, (top - footTop - 0.04F) / rows.size());
        if (rowH < 0.08F) {
            return;
        }
        float ledRight = x1 + width * 0.56F;
        for (Row row : rows) {
            float y1 = top - rowH + 0.02F;
            float y2 = top - 0.02F;
            c.rect(x1, y1, x2, y2, z, Canvas.shade(BODY, 0.72F), false);
            c.rect(x1 + 0.015F, y1 + 0.012F, ledRight, y2 - 0.012F, z + 0.003F, LED_BG, false);
            c.frame(x1 + 0.015F, y1 + 0.012F, ledRight, y2 - 0.012F, z + 0.005F, 0.01F, BOLT);
            c.rect(ledRight + 0.015F, y1 + 0.012F, ledRight + 0.035F, y2 - 0.012F, z + 0.003F, accent, true);
            float ledSize = c.fit(row.price(), ledRight - x1 - 0.08F, rowH * 0.6F);
            c.text(row.price(), (x1 + ledRight) / 2, (y1 + y2 + ledSize) / 2, z + 0.008F, ledSize, LED, 1);
            String label = row.name().toUpperCase();
            float labelW = x2 - ledRight - 0.07F;
            float labelSize = c.fit(label, labelW, rowH * 0.4F);
            c.text(label, ledRight + 0.055F, (y1 + y2 + labelSize) / 2, z + 0.008F, labelSize, 0xFFFFFF, 0);
            top -= rowH;
        }
    }

    /** Logo : une goutte de carburant en bandes horizontales. */
    private static void drop(Canvas c, float cx, float cy, float r, float z, int color) {
        float[] half = {0.55F, 0.85F, 1.0F, 1.0F, 0.9F, 0.7F, 0.5F, 0.32F, 0.16F};
        float step = r * 2.4F / half.length;
        float y = cy - r;
        for (float f : half) {
            c.rect(cx - r * f, y, cx + r * f, y + step, z, color, true);
            y += step;
        }
        c.rect(cx - r * 0.55F, cy - r * 0.35F, cx - r * 0.3F, cy + r * 0.25F, z + 0.002F, Canvas.shade(color, 1.6F), true);
    }
}
