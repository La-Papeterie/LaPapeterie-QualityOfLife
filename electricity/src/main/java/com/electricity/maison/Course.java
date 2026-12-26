package com.electricity.maison;

/** Course d'un volet roulant. Ouverture : 0 fermé, 1 ouvert. Hauteurs en blocs. */
public final class Course {
    /** Bas du coffre dans sa case. */
    public static final float COFFRE = 10.9F / 16;
    /** Un moteur de volet descend d'un bloc en deux secondes. */
    private static final int PAR_BLOC = 40;

    private Course() {}

    /** Longueur de tablier sorti quand il est fermé. */
    public static float totale(int cases) { return cases - 1 + COFFRE; }

    public static float sortie(float ouverture, int cases) { return (1 - ouverture) * totale(cases); }

    /** Démarrage et arrêt un peu amortis, vitesse constante entre les deux. */
    public static float position(float de, float a, float t) {
        t = Math.max(0, Math.min(1, t));
        float e = 0.06F, v = 1 / (1 - e), u = t < e ? v * t * t / (2 * e) : t > 1 - e ? 1 - v * (1 - t) * (1 - t) / (2 * e) : v * (t - e / 2);
        return de + (a - de) * u;
    }

    /** Durée en ticks. */
    public static int duree(float de, float a, int cases) { return Math.max(4, Math.round(Math.abs(a - de) * totale(cases) * PAR_BLOC)); }

    /** La case n° {@code i} (0 : celle du coffre) est-elle entièrement cachée ? */
    public static boolean couverte(float ouverture, int cases, int i) { return sortie(ouverture, cases) >= i + COFFRE - 0.03F; }
}
