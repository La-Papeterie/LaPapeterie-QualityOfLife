package fr.lapapeterie.vehicules.bord;

import java.util.Locale;

/** Calculs de l'ordinateur de bord, sans classe de Minecraft (voir TrajetTest). Un bloc vaut un mètre ; les volumes sont en mB. */
public final class Trajet {
    /** L'autonomie suit la consommation des deux derniers kilomètres environ. */
    private static final double MEMOIRE = 2000;
    /** En dessous de cette vitesse, la consommation du moment se donne à l'heure. */
    private static final double LENT = 8 / 3.6;

    /** Depuis la dernière remise à zéro. */
    public double metres, secondes, mb;
    /** Distance et volume récents, qui s'oublient en roulant : base de l'autonomie, gardée à la remise à zéro. */
    public double recentM, recentMb;
    private double vite, debit;

    /** Un pas de temps au volant, moteur allumé. */
    public void avance(double m, double s, double volume) {
        metres += m;
        secondes += s;
        mb += volume;
        // moyenne glissante d'une seconde, pour un chiffre lisible
        double a = Math.min(1, s);
        vite += (m / s - vite) * a;
        debit += (volume / s - debit) * a;
        if (m / s < 1) return; // à l'arrêt, le ralenti fausserait l'autonomie
        double k = Math.exp(-m / MEMOIRE);
        recentM = recentM * k + m;
        recentMb = recentMb * k + volume;
    }

    public void zero() {
        metres = secondes = mb = 0;
    }

    public boolean aLHeure() {
        return vite < LENT;
    }

    /** L/100 km en roulant, L/h presque à l'arrêt ({@link #aLHeure}). */
    public double instantanee(double mbParLitre) {
        return aLHeure() ? debit * 3600 / mbParLitre : debit / vite * 100_000 / mbParLitre;
    }

    /** L/100 km depuis la remise à zéro ; négatif avant 100 m. */
    public double moyenne(double mbParLitre) {
        return metres < 100 ? -1 : mb / metres * 100_000 / mbParLitre;
    }

    /** Kilomètres possibles avec ce qui reste ; négatif tant que la consommation n'est pas connue. */
    public double autonomie(double reste) {
        return recentM < 100 || recentMb <= 0 ? -1 : reste * recentM / recentMb / 1000;
    }

    // ------------------------------------------------------------ textes

    /** Une décimale sous 100, aucune au-dessus ; « -- » si inconnu. */
    public static String nombre(double n) {
        return n < 0 ? "--" : n >= 99.95 ? String.valueOf(Math.round(Math.min(n, 9999))) : String.format(Locale.FRENCH, "%.1f", n);
    }

    public static String unite(boolean electrique, boolean heure) {
        return heure ? electrique ? "kW" : "L/h" : electrique ? "kWh/100 km" : "L/100 km";
    }

    public static String km(double km) {
        return km < 0 ? "--" : Math.round(Math.min(km, 9999)) + " km";
    }

    public static String distance(double metres) {
        return metres < 1000 ? Math.round(metres) + " m" : nombre(metres / 1000) + " km";
    }

    public static String duree(long secondes) {
        long m = secondes / 60;
        return m < 60 ? m + " min" : m / 60 + " h " + String.format("%02d", m % 60);
    }
}
