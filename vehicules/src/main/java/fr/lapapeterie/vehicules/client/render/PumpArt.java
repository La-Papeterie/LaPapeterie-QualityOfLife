package fr.lapapeterie.vehicules.client.render;

import java.util.List;
import java.util.Locale;

/** Pompe entière : carrosserie à la couleur de la station, écran, lecteur de carte, tableau des prix, pistolets. */
public final class PumpArt {
    public static final int DEFAULT_COLOR = 0xFFB03A30;
    private static final int SCREEN = 0xFF0A0C0D;
    private static final int FRAME = 0xFF2B2F33;
    private static final int STEEL = 0xFFAEB4BA;
    private static final int PANEL = 0xFFE9E4DA;
    private static final int LED = 0xFFB52E;
    private static final String[] NOZZLE_NAMES = {"B7", "E10", "E5", "E85", "ÉLEC"};
    private static final String[] NOZZLE_SUB = {"Gazole", "SP95", "SP98", "Éthanol", "kWh"};
    private static final int[] NOZZLE_COLORS = {0xFFE8B21E, 0xFF2E9E3F, 0xFF176B2A, 0xFF1F6FD0, 0xFF19A7C9};

    public record State(String station, String amount, String units, String unit, boolean dispensing, boolean blink,
                        String product, int color, List<TotemArt.Row> rows) {}

    private PumpArt() {}

    /** Carrosserie (2 blocs de haut) ; {@code color} remplace le rouge d'origine. */
    public static void body(Canvas c, int color) {
        c.box(-0.44F, 0F, -0.31F, 0.44F, 0.125F, 0.31F, 0xFF5A5C5E);
        c.box(-0.375F, 0.125F, -0.25F, 0.375F, 1.875F, 0.25F, color);
        c.box(-0.385F, 0.125F, -0.255F, 0.385F, 0.19F, 0.251F, Canvas.shade(color, 0.6F));
        c.box(-0.41F, 1.875F, -0.28F, 0.41F, 1.99F, 0.28F, Canvas.shade(color, 0.7F));
        c.box(-0.39F, 1.99F, -0.26F, 0.39F, 2F, 0.26F, STEEL);
    }

    /** {@code z} : plan de la façade avant. */
    public static void draw(Canvas c, float z, State s) {
        float tz = z + 0.004F;
        // Enseigne
        c.rect(-0.35F, 1.826F, 0.35F, 1.873F, z + 0.001F, Canvas.shade(s.color(), 0.55F), false);
        if (!s.station().isEmpty()) {
            String name = c.cut(s.station().toUpperCase(Locale.ROOT), 0.66F, 0.036F);
            c.text(name, 0F, 1.868F, z + 0.003F, 0.036F, 0xFFFFFF, 1);
        }

        // Affichage du prix (à gauche), visière à la couleur de la station
        c.rect(-0.35F, 1.27F, 0.10F, 1.81F, z, FRAME, false);
        c.frame(-0.35F, 1.27F, 0.10F, 1.81F, z + 0.001F, 0.018F, STEEL);
        c.rect(-0.325F, 1.295F, 0.075F, 1.785F, z + 0.002F, SCREEN, false);
        c.box(-0.36F, 1.805F, z, 0.11F, 1.825F, z + 0.05F, Canvas.shade(s.color(), 0.8F));
        int value = LED;
        c.text("MONTANT", -0.30F, 1.755F, tz, 0.042F, 0xA0A0A0, 0);
        c.text(s.amount(), 0.055F, 1.69F, tz, c.fit(s.amount(), 0.35F, 0.09F), value, 2);
        c.rect(-0.31F, 1.56F, 0.06F, 1.564F, tz, 0xFF2A3035, true);
        c.text(s.unit().equals("kWh") ? "KWH" : "LITRES", -0.30F, 1.535F, tz, 0.042F, 0xA0A0A0, 0);
        c.text(s.units(), 0.055F, 1.47F, tz, c.fit(s.units(), 0.35F, 0.09F), value, 2);
        if (s.dispensing() && s.blink()) {
            c.rect(-0.30F, 1.32F, -0.265F, 1.355F, tz, 0xFF2FBF5A, true);
        }

        card(c, z);

        // Tableau des prix (le carburant servi est surligné)
        float top = 1.2F;
        float line = Math.min(0.07F, 0.28F / Math.max(1, s.rows().size()));
        float size = line * 0.78F;
        if (!s.rows().isEmpty()) {
            float bottom = top - s.rows().size() * line - 0.02F;
            c.rect(-0.32F, bottom, 0.32F, top + 0.02F, z, 0xFF14181C, false);
            c.frame(-0.33F, bottom - 0.01F, 0.33F, top + 0.03F, z + 0.001F, 0.012F, STEEL);
            for (TotemArt.Row row : s.rows()) {
                if (s.dispensing() && row.name().equals(s.product())) {
                    c.rect(-0.31F, top - line + 0.01F, 0.31F, top + 0.008F, z + 0.002F, 0xFF1E5E2E, true);
                }
                c.text(c.cut(row.name(), 0.42F, size), -0.29F, top, tz, size, 0xE0E0E0, 0);
                c.text(row.price(), 0.29F, top, tz, size, LED, 2);
                top -= line;
            }
        }

        nozzles(c, z, s);
    }

    /** Emplacement pour la carte bancaire, à droite de l'affichage du prix. */
    private static void card(Canvas c, float z) {
        c.rect(0.125F, 1.27F, 0.355F, 1.81F, z + 0.001F, STEEL, false);
        c.frame(0.125F, 1.27F, 0.355F, 1.81F, z + 0.003F, 0.01F, 0xFF8A9096);
        c.rect(0.145F, 1.69F, 0.335F, 1.785F, z + 0.004F, SCREEN, false);
        c.text("CB  )))", 0.24F, 1.765F, z + 0.006F, 0.042F, 0x9FD6FF, 1);
        for (int col = 0; col < 3; col++) {
            for (int row = 0; row < 4; row++) {
                float x = 0.155F + col * 0.06F;
                float y = 1.50F + row * 0.042F;
                int color = row == 0 && col == 2 ? 0xFF2E9E3F : row == 0 && col == 0 ? 0xFFC0392B : 0xFF3A3F45;
                c.box(x, y, z + 0.002F, x + 0.048F, y + 0.03F, z + 0.016F, color);
            }
        }
        // Fente d'insertion avec la carte, puis ticket
        c.box(0.15F, 1.41F, z + 0.002F, 0.33F, 1.465F, z + 0.026F, FRAME);
        c.rect(0.165F, 1.433F, 0.315F, 1.443F, z + 0.028F, SCREEN, false);
        c.box(0.19F, 1.385F, z + 0.026F, 0.29F, 1.438F, z + 0.032F, 0xFF1F4FA0);
        c.rect(0.202F, 1.40F, 0.222F, 1.418F, z + 0.034F, 0xFFE3C25A, false);
        c.rect(0.17F, 1.335F, 0.31F, 1.347F, z + 0.004F, SCREEN, false);
        c.text("TICKET", 0.24F, 1.322F, z + 0.006F, 0.028F, 0x33373C, 1);
    }

    /** Un pistolet par carburant (absent pendant qu'il sert), avec son flexible, et la prise électrique. */
    private static void nozzles(Canvas c, float z, State s) {
        float bottom = 0.22F;
        float top = 0.86F;
        c.rect(-0.35F, bottom, 0.35F, top, z + 0.002F, PANEL, false);
        c.frame(-0.36F, bottom - 0.01F, 0.36F, top + 0.01F, z + 0.003F, 0.014F, s.color());
        float width = 0.68F / NOZZLE_NAMES.length;
        for (int i = 0; i < NOZZLE_NAMES.length; i++) {
            float x1 = -0.34F + i * width + 0.01F;
            float x2 = x1 + width - 0.02F;
            float cx = (x1 + x2) / 2;
            int color = NOZZLE_COLORS[i];
            c.rect(x1, top - 0.12F, x2, top - 0.02F, z + 0.004F, color, false);
            c.text(NOZZLE_NAMES[i], cx, top - 0.027F, z + 0.006F, c.fit(NOZZLE_NAMES[i], x2 - x1 - 0.008F, 0.055F), 0xFFFFFF, 1);
            c.text(NOZZLE_SUB[i], cx, top - 0.085F, z + 0.006F, c.fit(NOZZLE_SUB[i], x2 - x1 - 0.008F, 0.028F), 0xFFFFFF, 1);
            // Logement
            c.rect(x1 + 0.006F, top - 0.35F, x2 - 0.006F, top - 0.13F, z + 0.004F, 0xFF1A1C1F, false);
            if (s.dispensing() && matches(s.product(), NOZZLE_NAMES[i])) {
                continue;
            }
            if (NOZZLE_NAMES[i].equals("ÉLEC")) {
                plug(c, z, cx, bottom, top, color);
                continue;
            }
            // Bec, corps coloré, poignée, gâchette et flexible
            c.box(cx - 0.008F, top - 0.18F, z + 0.01F, cx + 0.008F, top - 0.14F, z + 0.035F, STEEL);
            c.box(cx - 0.032F, top - 0.26F, z + 0.006F, cx + 0.032F, top - 0.18F, z + 0.055F, color);
            c.box(cx - 0.018F, top - 0.36F, z + 0.01F, cx + 0.018F, top - 0.26F, z + 0.045F, Canvas.shade(color, 0.7F));
            c.box(cx + 0.02F, top - 0.35F, z + 0.02F, cx + 0.032F, top - 0.26F, z + 0.032F, 0xFF222222);
            c.box(cx + 0.008F, top - 0.36F, z + 0.02F, cx + 0.032F, top - 0.35F, z + 0.032F, 0xFF222222);
            c.box(cx - 0.012F, bottom + 0.07F, z + 0.008F, cx + 0.012F, top - 0.36F, z + 0.032F, 0xFF222222);
            c.box(cx - 0.03F, bottom + 0.04F, z + 0.008F, cx + 0.012F, bottom + 0.07F, z + 0.032F, 0xFF222222);
        }
    }

    /** Connecteur de recharge (type 2) et câble spiralé. */
    private static void plug(Canvas c, float z, float cx, float bottom, float top, int color) {
        c.box(cx - 0.038F, top - 0.23F, z + 0.006F, cx + 0.038F, top - 0.15F, z + 0.05F, 0xFF3A3F45);
        c.box(cx - 0.026F, top - 0.22F, z + 0.05F, cx + 0.026F, top - 0.16F, z + 0.058F, color);
        c.box(cx - 0.02F, top - 0.34F, z + 0.01F, cx + 0.02F, top - 0.23F, z + 0.042F, 0xFF2B2F33);
        for (int i = 0; i < 9; i++) {
            float y = top - 0.375F - i * 0.026F;
            float dx = i % 2 == 0 ? -0.02F : 0.004F;
            c.box(cx + dx, y, z + 0.008F, cx + dx + 0.018F, y + 0.034F, z + 0.028F, color);
        }
    }

    private static boolean matches(String product, String nozzle) {
        String p = product.toUpperCase(Locale.ROOT);
        return switch (nozzle) {
            case "E85" -> p.contains("E85") || p.contains("THANOL") && !p.contains("E10");
            case "E10" -> p.contains("E10") || p.contains("95") && !p.contains("E5");
            case "E5" -> p.contains("98") || p.contains("E5");
            case "B7" -> p.contains("GAZOLE") || p.contains("B7") || p.contains("DIESEL");
            default -> p.contains("LEC");
        };
    }
}
