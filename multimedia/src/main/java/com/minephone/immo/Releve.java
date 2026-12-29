package com.minephone.immo;

/** Calculs des compteurs et des factures. Sans classe de Minecraft (testé par ReleveTest). */
public final class Releve {
    private Releve() {}

    /** Consommation depuis la dernière lecture. Un compteur jamais lu, ou remplacé (index plus petit), repart de zéro sans rien compter. */
    public static double ecart(boolean connu, double avant, double lu) {
        return connu && lu > avant ? lu - avant : 0;
    }

    /** Prix en centimes de {@code wh} à {@code prix} centimes le kWh. */
    public static double elec(double wh, int prix) { return wh / 1000 * prix; }

    /** Prix en centimes de {@code litres} à {@code prix} centimes le mètre cube. */
    public static double eau(double litres, int prix) { return litres / 1000 * prix; }
}
