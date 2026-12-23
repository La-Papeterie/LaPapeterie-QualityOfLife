package com.electricity.item;

/** Ampoules à visser dans un luminaire. */
public enum Bulb {
    NONE("", 0, 0, false),
    /** LED connectée : couleur, blancs réglables, intensité. */
    LED("led_bulb", 9, 0, true),
    HALOGEN_WARM("halogen_bulb_warm", 42, 2800, false),
    HALOGEN_COOL("halogen_bulb_cool", 42, 4300, false);

    public final String id;
    public final int watts, kelvin;
    public final boolean smart;

    Bulb(String id, int watts, int kelvin, boolean smart) {
        this.id = id;
        this.watts = watts;
        this.kelvin = kelvin;
        this.smart = smart;
    }

    public static Bulb of(int i) { return i > 0 && i < values().length ? values()[i] : NONE; }

    /** Couleur d'un blanc d'après sa température (approximation du corps noir). */
    public static int white(int kelvin) {
        double t = Math.max(1000, Math.min(12000, kelvin)) / 100.0, r, g, b;
        r = t <= 66 ? 255 : 329.7 * Math.pow(t - 60, -0.1332);
        g = t <= 66 ? 99.47 * Math.log(t) - 161.12 : 288.12 * Math.pow(t - 60, -0.0755);
        b = t >= 66 ? 255 : t <= 19 ? 0 : 138.52 * Math.log(t - 10) - 305.04;
        return clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    /** Température du blanc le plus proche de cette couleur, ou 0 si elle est franchement teintée. */
    public static int kelvin(int rgb) {
        int best = 0, gap = 26;
        for (int k = 2000; k <= 6500; k += 50) {
            int w = white(k), d = Math.max(Math.abs((w >> 16 & 255) - (rgb >> 16 & 255)), Math.max(Math.abs((w >> 8 & 255) - (rgb >> 8 & 255)), Math.abs((w & 255) - (rgb & 255))));
            if (d < gap) {
                gap = d;
                best = k;
            }
        }
        return best;
    }

    private static int clamp(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }
}
