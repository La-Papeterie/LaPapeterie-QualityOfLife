package com.persomanager.client;

/** Pose le relief des muscles sur une texture au format skin. Calcul pur, sans classe de Minecraft. */
final class BodyPaint {
    private BodyPaint() {}

    interface Pixel { void light(int x, int y, float k); }

    /** Coin (u, v) de chaque membre dans le skin 64x64, dans l'ordre de {@link BodyShape} à partir du tronc. */
    private static final int[][] UV = {{16, 16}, {40, 16}, {32, 48}, {0, 16}, {16, 48}};

    /** @param s taille d'un pixel du skin 64x64 dans l'image (4 pour une image de 256) */
    static void relief(BodyShape shape, boolean slim, int s, Pixel out) {
        for (int zone = BodyShape.BODY; zone <= BodyShape.LEFT_LEG; zone++) {
            if (shape.flat(zone)) continue;
            boolean arm = zone == BodyShape.RIGHT_ARM || zone == BodyShape.LEFT_ARM;
            int w = zone == BodyShape.BODY ? 8 : arm && slim ? 3 : 4, d = 4, u = UV[zone - 1][0], v = UV[zone - 1][1] + d;
            for (int face = 0; face < 4; face++) { // côté droit du personnage, devant, côté gauche, dos
                int fw = face % 2 == 0 ? d : w, fu = u + (face == 0 ? 0 : face == 1 ? d : face == 2 ? d + w : 2 * d + w);
                for (int y = 0; y < 12 * s; y++) for (int x = 0; x < fw * s; x++) {
                    float a = 2 * (x + 0.5f) / (fw * s) - 1, h = (y + 0.5f) / s;
                    float k = switch (face) {
                        case 0 -> shape.shade(zone, -1, h, -a);
                        case 1 -> shape.shade(zone, a, h, -1);
                        case 2 -> shape.shade(zone, 1, h, a);
                        default -> shape.shade(zone, -a, h, 1);
                    };
                    if (k != 1) out.light(fu * s + x, v * s + y, k);
                }
            }
        }
    }
}
