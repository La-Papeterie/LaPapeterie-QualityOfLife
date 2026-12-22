package com.persomanager.client;

/**
 * Forme du corps : muscles, poitrine et fessiers, en pixels de modèle (1/16 de bloc) ajoutés à la surface d'un membre.
 * Calcul pur, sans classe de Minecraft. La même forme sert à la peau, aux vêtements et aux armures : chaque couche garde ainsi
 * son écart avec celle du dessous et rien ne traverse. Tout à zéro = corps d'origine, sans aucun déplacement.
 */
final class BodyShape {
    static final int NONE = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
    /** Précision des valeurs : la forme n'est recalculée que lorsqu'une valeur change de palier. */
    static final int STEPS = 40;

    final float arms, shoulders, pecs, back, legs, glutes, bust;
    final boolean female;
    /** Tombé du tissu : 0 = peau, 1 = armure (surface plus lisse, creux comblés). Jamais plus creux que la couche du dessous. */
    final float drape;

    /** @param bust réglage du personnage ; en dessous de 10 %, pas de poitrine (comme avant) */
    BodyShape(float arms, float shoulders, float pecs, float back, float legs, float glutes, float bust, boolean female, float drape) {
        this(arms, shoulders, pecs, back, legs, glutes, female && bust > 0.1f ? bust : 0f, female, drape, true);
    }

    private BodyShape(float arms, float shoulders, float pecs, float back, float legs, float glutes, float bust, boolean female, float drape, boolean checked) {
        this.arms = q(arms); this.shoulders = q(shoulders); this.pecs = q(pecs); this.back = q(back);
        this.legs = q(legs); this.glutes = q(glutes); this.bust = q(bust);
        this.female = female; this.drape = Math.round(drape * 10) / 10f;
    }

    private static float q(float v) { return Math.round(Math.max(0f, Math.min(1f, v)) * STEPS) / (float) STEPS; }

    BodyShape draped(float d) { return new BodyShape(arms, shoulders, pecs, back, legs, glutes, bust, female, d, true); }

    /** Volume réduit sous une armure au modèle spécial, qui ne peut pas prendre la forme du corps. */
    BodyShape reduced(boolean upper, boolean lower) {
        float u = upper ? 0.3f : 1f, l = lower ? 0.3f : 1f;
        return new BodyShape(arms * u, shoulders * u, pecs * u, back * u, legs * l, glutes * l, upper ? Math.min(bust, 0.1f) : bust, female, drape, true);
    }

    boolean flat(int zone) {
        return switch (zone) {
            case BODY -> pecs == 0 && back == 0 && glutes == 0 && bust == 0;
            case RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG -> false; // bras et jambes ont toujours leur forme (biceps, avant-bras, mollet)
            default -> true;
        };
    }

    /** Seules les valeurs utiles à ce membre, pour partager les maillages entre joueurs. */
    long key(int zone) {
        long k = zone * 2L + (female ? 1 : 0);
        k = k * 11 + Math.round(drape * 10);
        for (float v : switch (zone) {
            case BODY -> new float[]{pecs, back, glutes, bust, legs};
            case RIGHT_ARM, LEFT_ARM -> new float[]{arms, shoulders};
            default -> new float[]{legs, glutes};
        }) k = k * (STEPS + 1) + Math.round(v * STEPS);
        return k;
    }

    // ------------------------------------------------------------------ Volumes

    private float muscle() { return female ? 0.6f : 1f; }

    /** Bosse douce : 1 au centre, 0 à la distance w. */
    private static float bump(float v, float c, float w) {
        float t = Math.abs(v - c) / w;
        return t >= 1 ? 0 : 0.5f + 0.5f * (float) Math.cos(Math.PI * t);
    }

    private static float smooth(float a, float b, float v) {
        float t = Math.max(0, Math.min(1, (v - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Deux lobes de part et d'autre du milieu du corps ; valley = hauteur au milieu, edge = au bord. */
    private static float lobes(float x, float valley, float edge) {
        float a = Math.abs(x);
        return a < 2 ? mix(valley, 1, smooth(0, 1.7f, a)) : mix(1, edge, smooth(2.4f, 4.2f, a));
    }

    private float pecs(float x, float y) {
        if (pecs == 0) return 0;
        float h = pecs * muscle() * lobes(x, mix(0.45f, 0.8f, drape), 0.3f);
        // plat en haut, arrondi puis pli net en bas ; chez la femme, seulement le haut, sous la poitrine
        return bust > 0 ? h * 0.55f * bump(y, 2.2f, 2.2f) : h * 1.05f * smooth(0.2f, 3f, y) * (1 - smooth(4.4f, 6f + 0.8f * drape, y));
    }

    private float bust(float x, float y) {
        if (bust == 0) return 0;
        float a = 0.45f + 1.75f * bust, cy = 4.0f + 0.35f * bust;
        float dx = Math.abs(x) - 1.95f, dy = y - cy;
        dx /= dx < 0 ? 2.35f * (1 + 1.6f * drape) : 2.2f;                                   // creux du milieu comblé par le tissu
        dy /= dy < 0 ? 3.9f : 2.15f + 0.25f * bust + 1.1f * drape;                       // pente douce en haut, arrondi en bas
        float r = dx * dx + dy * dy;
        return r >= 1 ? 0 : a * (float) Math.pow(1 - r, 1.15);
    }

    private float lats(float x, float y) {
        return back == 0 ? 0 : back * muscle() * 0.75f * lobes(x, mix(0.35f, 0.75f, drape), 0.7f) * smooth(0, 2.2f, y) * (1 - smooth(4f, 9f, y));
    }

    /** Fessiers : à cheval sur le bas du tronc et le haut des cuisses ; y compté depuis le haut du tronc. */
    private float glutes(float x, float y) {
        if (glutes == 0) return 0;
        float a = glutes * (female ? 1.85f : 0.6f);
        return a * lobes(x, mix(0.5f, 0.9f, drape), 0.5f) * (y < 13 ? seat(y) : bump(y, 13f, 2.9f + 0.6f * drape));
    }

    /** Montée vers les hanches, avec un palier : haut du pantalon et bas du t-shirt s'y recouvrent sans se traverser. */
    private static float seat(float y) { return y > 10 ? 1 : bump(y, 10, 3f); }

    private float hips(float y) { return glutes == 0 ? 0 : glutes * (female ? 0.4f : 0.12f) * (y < 13 ? seat(y) : bump(y, 13f, 3f)); }

    private float quads(float y) { return legs * muscle() * 0.85f * bump(y, 3.9f, 4.1f); }
    private float thighOut(float y) { return legs * muscle() * (0.5f * bump(y, 3.9f, 4.1f) + 0.25f * bump(y, 8.3f, 2.6f)); }
    private float thighBack(float y) { return legs * muscle() * (0.4f * bump(y, 4.4f, 3.6f) + 0.7f * bump(y, 8.2f, 2.9f)); }

    // Forme naturelle, même sans sport : biceps, coude, avant-bras et poignet ; cuisse, genou, mollet et cheville
    private float armForm(float y) {
        return (female ? 0.12f : 0.26f) * bump(y, 4.2f, 2.6f) - 0.16f * bump(y, 6.3f, 1.4f) + (female ? 0.08f : 0.16f) * bump(y, 8, 1.9f) - 0.42f * bump(y, 10.6f, 1.5f);
    }
    private static float legForm(float y) { return 0.2f * bump(y, 2.6f, 3) - 0.14f * bump(y, 6.4f, 1.5f) - 0.4f * bump(y, 10.6f, 1.6f); }
    private static float calf(float y) { return 0.42f * bump(y, 8.2f, 2.2f); }

    /**
     * Déplacement d'un point de la surface.
     * @param nx, nz position sur le membre, de -1 à 1 (nz = -1 devant)
     * @param y      hauteur en pixels depuis le haut du membre (0 à 12) ; au-delà de 12 pour une jupe posée sur le tronc
     */
    void displace(int zone, float nx, float y, float nz, float[] out) {
        float front = Math.max(0, -nz), rear = Math.max(0, nz), dx = 0, dy = 0, dz = 0;
        float roundX = 1 - 0.45f * nx * nx, roundZ = 1 - 0.45f * nz * nz;
        switch (zone) {
            case BODY -> {
                float x = nx * 4;
                if (y <= 12) {
                    float ch = bust(x, y);
                    dz = -front * (ch + pecs(x, y)) + rear * (lats(x, y) + glutes(x, y));
                    dx = nx * (back * muscle() * 0.4f * bump(y, 3.4f, 3.6f) + hips(y));
                } else { // jupe, robe, bas de manteau : le tissu tombe droit depuis le point le plus large
                    float t = y - 12, fall = 1 - 0.05f * t;
                    dz = -front * quads(Math.min(t, 3.9f)) * fall
                            + rear * Math.max(glutes(x, 12.2f) * fall, thighBack(Math.min(t, 4.4f)));
                    dx = nx * (hips(12) + thighOut(Math.min(t, 3.9f))) * fall;
                }
            }
            case RIGHT_ARM, LEFT_ARM -> {
                float out1 = zone == RIGHT_ARM ? -nx : nx, loose = 1 + 0.08f * drape;     // armure à bras larges sur des bras fins
                float a = arms * muscle() * loose, s = shoulders * muscle() * loose;
                float f = a * (0.9f * bump(y, 4.8f, 2.9f) + 0.35f * bump(y, 8.3f, 2.5f)) + s * 0.55f * bump(y, 1.7f, 3.2f);
                float b = a * (0.75f * bump(y, 4.4f, 3.2f) + 0.3f * bump(y, 8.1f, 2.5f)) + s * 0.5f * bump(y, 1.7f, 3.2f);
                float o = a * (0.45f * bump(y, 4.8f, 3.1f) + 0.4f * bump(y, 7.9f, 2.7f)) + s * 1.05f * bump(y, 1.8f, 3.3f);
                float in = a * 0.2f * bump(y, 5f, 3f);
                float form = armForm(y);
                dz = (-front * (f + form) + rear * (b + 0.7f * form)) * roundX;
                dx = nx * ((out1 > 0 ? o : in) + 0.7f * form) * roundZ;
                dy = -s * 0.4f * smooth(1.2f, 0, y) * (1 - 0.7f * nx * nx) * roundZ;
            }
            case RIGHT_LEG, LEFT_LEG -> {
                float side = zone == RIGHT_LEG ? -1 : 1, out1 = nx * side;
                dz = -front * quads(y) * roundX + rear * (thighBack(y) * roundX + glutes(side * 1.9f + 2.1f * nx, y + 12));
                float form = legForm(y);
                dz += (-front * form + rear * (form + calf(y))) * roundX;
                dx = (out1 > 0 ? nx * (thighOut(y) * roundZ + hips(y + 12)) : 0) + nx * 0.7f * form * roundZ * (y < 2.6f ? out1 > 0 ? 1 : 0 : 1);
            }
            default -> { }
        }
        out[0] = dx; out[1] = dy; out[2] = dz;
    }

    /** Recul d'une cape ou d'élytres, en pixels ; free = place déjà laissée au niveau des hanches. */
    float behind(float free) {
        return Math.max(back * muscle() * 0.75f, glutes * (female ? 1.85f : 0.6f) - free);
    }

    // ------------------------------------------------------------------ Relief dessiné sur la peau

    /** Trait d'ombre doux autour de d = 0. */
    private static float line(float d, float w) { return (float) Math.exp(-d * d / (w * w)); }

    /** Relief peint : facteur de lumière d'un point de la peau (1 = inchangé). Mêmes coordonnées que {@link #displace}. */
    float shade(int zone, float nx, float y, float nz) {
        boolean front = nz <= -0.999f, rear = nz >= 0.999f;
        float soft = female ? 0.55f : 1f, k = 0;
        switch (zone) {
            case BODY -> {
                float x = nx * 4, a = Math.abs(x);
                if (front && pecs > 0) {
                    float p = pecs * soft;
                    if (bust == 0) {
                        float fold = 5.0f - 0.09f * (a - 1.9f) * (a - 1.9f);             // pli sous le pectoral
                        k -= p * 0.20f * line(y - fold, 0.38f) * smooth(4f, 3.2f, a);
                        k += p * 0.07f * bump(a, 2f, 1.7f) * bump(y, 3f, 1.9f);
                    }
                    k -= p * 0.16f * line(x, 0.3f) * smooth(0.8f, 1.8f, y) * (1 - smooth(4.4f, 5.2f, y)); // sternum
                    k -= p * 0.10f * line(y - (1.0f - 0.12f * a), 0.28f) * smooth(0.3f, 0.9f, a) * smooth(3.8f, 3f, a); // clavicules
                }
                if (rear && back > 0) {
                    float p = back * soft;
                    k -= p * 0.18f * line(x, 0.32f) * smooth(0.6f, 1.6f, y) * (1 - smooth(8.5f, 10.5f, y)); // colonne
                    k -= p * 0.14f * line(y - (4.2f + 0.45f * (a - 2f)), 0.4f) * smooth(0.7f, 1.3f, a) * smooth(3.7f, 2.9f, a); // omoplates
                    k -= p * 0.12f * line(a - (3.6f - 0.33f * (y - 5f)), 0.4f) * smooth(4.8f, 5.6f, y) * (1 - smooth(8.5f, 10f, y)); // grand dorsal
                    k += p * 0.06f * bump(a, 2.1f, 1.5f) * bump(y, 2.6f, 1.6f);
                }
            }
            case RIGHT_ARM, LEFT_ARM -> {
                float a = arms * soft, s = shoulders * soft;
                boolean outer = !front && !rear && (zone == RIGHT_ARM ? nx < 0 : nx > 0);
                if (front) {
                    k += a * 0.08f * bump(y, 4.6f, 1.8f) * bump(nx, 0, 0.9f);
                    k -= a * 0.17f * line(y - (6.7f - 0.5f * nx * nx), 0.35f);
                } else if (rear) {
                    k += a * 0.06f * bump(y, 3.9f, 1.8f);
                    k -= a * 0.13f * line(y - (6.3f - 1.1f * Math.abs(nx)), 0.4f);
                } else if (outer) k -= a * 0.13f * line(nz + 0.1f, 0.18f) * smooth(3.9f, 4.7f, y) * (1 - smooth(6f, 7f, y));
                if (front || rear || outer) {
                    float t = outer ? nz : nx;
                    k -= s * 0.17f * line(y - (outer ? 4.1f - 1.0f * t * t : 3.2f - 0.5f * t * t), 0.35f);
                    k += s * 0.07f * bump(y, 1.6f, 1.6f);
                }
            }
            case RIGHT_LEG, LEFT_LEG -> {
                float l = legs * soft, in = zone == RIGHT_LEG ? nx : -nx;                 // +1 vers l'autre jambe
                if (front) {
                    k += l * 0.06f * bump(y, 4f, 2.4f) * bump(nx, 0, 1f);
                    k -= l * 0.15f * line(in - (0.05f + 0.10f * (y - 4f)), 0.16f) * smooth(2f, 3.4f, y) * (1 - smooth(6f, 7f, y)); // entre les vastes
                    k -= l * 0.16f * line(y - (7.2f - 0.7f * nx * nx), 0.35f);            // au-dessus du genou
                } else if (rear) {
                    k -= l * 0.12f * line(nx, 0.16f) * smooth(7f, 7.8f, y) * (1 - smooth(9f, 9.8f, y));
                    k -= l * 0.15f * line(y - (9.9f - 0.8f * Math.abs(nx)), 0.4f);
                    k += l * 0.06f * bump(y, 8.1f, 1.6f);
                }
            }
            default -> { }
        }
        return 1 + k;
    }
}
