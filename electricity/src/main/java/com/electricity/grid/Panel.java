package com.electricity.grid;

/** Tableau électrique : disjoncteur général et douze disjoncteurs divisionnaires. Un compteur ne dépasse jamais ses calibres. */
public final class Panel {
    public static final int CIRCUITS = 12;
    public static final int[] RATINGS = {10, 16, 20, 32};
    public static final int MAIN_AMPS = 52, TGBT_AMPS = 100, POSTE_AMPS = 400;
    /** Puissances d'abonnement (kVA) et calibres d'un tableau général (A). */
    public static final int[] ABONNEMENTS = {3, 6, 9, 12, 18, 24, 36}, TGBT_RATINGS = {40, 63, 80, 100}, POSTE_RATINGS = {100, 200, 400};
    public static final int LIGHTS = 0, OUTLETS = 1, FURNACE = 2, KITCHEN = 3;

    public static final class Breaker {
        public String name = "";
        public int amps;
        public boolean on = true, tripped;
        /** Bilame : 0 froid, 1 déclenche. */
        public double heat;
        public double load;
        /** Courant qui l'a fait sauter (A). */
        public double peak;

        Breaker(String name, int amps) {
            this.name = name;
            this.amps = amps;
        }

        public boolean closed() { return on && !tripped; }

        /** Coupe tout de suite si le courant dépasse le calibre. Vrai s'il vient de sauter. */
        boolean over(double current) {
            load = current;
            if (!closed() || current <= amps * 1.005) return false;
            trip(current);
            return true;
        }

        /** Poste et tableau général : supportent un dépassement un court moment, pour laisser sauter le compteur en faute. */
        boolean heatUp(double current, double seconds) {
            load = current;
            double r = current / amps;
            if (closed() && r > 1.13) heat += (r * r - 1) * seconds / 12;
            else heat = Math.max(0, heat - seconds / 20);
            if (!closed() || r <= 7 && heat < 1) return false;
            trip(current);
            return true;
        }

        private void trip(double current) {
            heat = load = 0;
            peak = current;
            tripped = true;
            on = false;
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
    /** Compteur : prix du kWh (centimes), limite de consommation (Wh, 0 : aucune), index du dernier relevé (Wh). */
    public int price = 20;
    public double quota, index;
    /** Coupé à distance par le gestionnaire du réseau. */
    public boolean remote;
    /** Puissance consommée par le logement (W). */
    public double load;

    /** Consommation depuis le dernier relevé (Wh). */
    public double used(double energy) { return Math.max(0, energy - index); }

    /** Raison pour laquelle le logement n'est pas alimenté : "", "remote", "quota" ou "main". */
    public String cut(double energy) { return remote ? "remote" : quota > 0 && used(energy) >= quota ? "quota" : !main.closed() ? "main" : ""; }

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
