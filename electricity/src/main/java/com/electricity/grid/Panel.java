package com.electricity.grid;

/** Tableau électrique : disjoncteur général et douze disjoncteurs divisionnaires. */
public final class Panel {
    public static final int CIRCUITS = 12;
    public static final int[] RATINGS = {10, 16, 20, 32};
    public static final int MAIN_AMPS = 60;
    public static final int LIGHTS = 0, OUTLETS = 1, FURNACE = 2, KITCHEN = 3;

    public static final class Breaker {
        public String name = "";
        public int amps;
        public boolean on = true, tripped;
        /** Bilame : 0 froid, 1 déclenche. */
        public double heat;
        public double load;

        Breaker(String name, int amps) {
            this.name = name;
            this.amps = amps;
        }

        public boolean closed() { return on && !tripped; }

        /**
         * Courbe C : déclenchement magnétique immédiat au-delà de 7 fois le calibre, thermique au-delà de 1,13 fois.
         * @return vrai si le disjoncteur vient de déclencher
         */
        boolean heatUp(double current, double seconds) {
            load = current;
            if (!closed()) {
                heat = Math.max(0, heat - seconds / 20);
                return false;
            }
            double r = current / amps;
            if (r > 1.13) heat += (r * r - 1) * seconds / 12;
            else heat = Math.max(0, heat - seconds / 20);
            if (r > 7 || heat >= 1) {
                heat = 0;
                tripped = true;
                on = false;
                load = 0;
                return true;
            }
            return false;
        }

        public void set(boolean on) {
            this.on = on;
            if (on) tripped = false;
        }
    }

    public final Breaker main = new Breaker("Général", MAIN_AMPS);
    public final Breaker[] circuits = new Breaker[CIRCUITS];
    /** Tension d'arrivée (V). */
    public double volts;

    public Panel() {
        String[] names = {"Éclairage", "Prises", "Four", "Cuisine"};
        int[] amps = {10, 16, 32, 20};
        for (int i = 0; i < CIRCUITS; i++) circuits[i] = new Breaker(i < names.length ? names[i] : "", i < amps.length ? amps[i] : 16);
    }

    /** Circuit proposé à un appareil neuf. */
    public static int circuitFor(Node.Kind k) {
        return switch (k) {
            case LAMP, STRIP -> LIGHTS;
            case FURNACE -> FURNACE;
            case FURNITURE -> KITCHEN;
            default -> OUTLETS;
        };
    }
}
