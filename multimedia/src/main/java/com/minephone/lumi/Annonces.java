package com.minephone.lumi;

/** Moment des annonces du GPS : plus on roule vite, plus on prévient tôt. Distances en blocs, vitesses en blocs par seconde. */
public final class Annonces {
    /** Temps qu'il faut pour dire une phrase et la comprendre (s). */
    private static final double PRES = 4, LOIN = 11, DIRE = .8;

    private Annonces() {}

    /** 0 : rien à dire, 1 : prévenir, 2 : c'est maintenant. */
    public static int etape(double distance, double vitesse) { return distance < Math.max(35, vitesse * PRES) ? 2 : distance < Math.max(120, vitesse * LOIN) ? 1 : 0; }

    /** Distance à annoncer : celle qui restera une fois la phrase commencée. */
    public static int dite(double distance, double vitesse) { return (int) Math.max(0, distance - vitesse * DIRE); }

    /** Dire « Maintenant » plutôt qu'une distance. */
    public static boolean tout(double distance, double vitesse) { return distance < Math.max(14, vitesse * 1.6); }

    /** Arrivé : à pied à 8 blocs, plus loin en voiture rapide. */
    public static boolean arrive(double distance, double vitesse) { return distance < Math.max(8, Math.min(30, vitesse * .7)); }

    /** Vitesse lissée, d'après le chemin fait en {@code dt} secondes ; une téléportation ou une longue pause ne compte pas. */
    public static double lisse(double avant, double chemin, double dt) {
        if (dt <= 0) return avant;
        if (dt > 1.5 || chemin / dt > 150) return 0;
        return avant + (chemin / dt - avant) * (1 - Math.exp(-dt / .6));
    }
}
