package com.minephone.server;

import java.util.ArrayList;
import java.util.List;

/** Tournée de collecte : quelles poubelles, dans quel ordre, et combien elle rapporte. Sans Minecraft, pour les tests. */
public final class Tournee {
    private Tournee() {}

    public static final int MIN = 3, MAX = 10, PAR_JOUR = 3;
    /** Écart entre deux poubelles d'une même tournée : une rangée de poubelles n'en compte qu'une. */
    static final int ECART = 12;
    /** Centimes : par poubelle, par tranche de 100 blocs entre elles, et au plus. */
    static final int BAC = 300, CENT_BLOCS = 200, PLAFOND = 6000;

    /** De proche en proche depuis {@code x, z}. Chaque place : {x, z}. Renvoie les numéros, dans l'ordre. */
    public static List<Integer> ordre(double x, double z, List<double[]> places) {
        List<Integer> r = new ArrayList<>();
        while (r.size() < MAX) {
            int mieux = -1;
            double min = Double.MAX_VALUE;
            for (int i = 0; i < places.size(); i++) {
                double[] p = places.get(i);
                if (r.contains(i) || r.stream().anyMatch(j -> d(p, places.get(j)) < ECART)) continue;
                double d = Math.hypot(p[0] - x, p[1] - z);
                if (d < min) {
                    min = d;
                    mieux = i;
                }
            }
            if (mieux < 0) break;
            r.add(mieux);
            x = places.get(mieux)[0];
            z = places.get(mieux)[1];
        }
        return r;
    }

    /** Prix d'une tournée finie, en centimes. */
    public static long gain(List<double[]> trajet) {
        double l = 0;
        for (int i = 1; i < trajet.size(); i++) l += d(trajet.get(i - 1), trajet.get(i));
        return Math.min(PLAFOND, trajet.size() * (long) BAC + (long) (l / 100 * CENT_BLOCS));
    }

    private static double d(double[] a, double[] b) { return Math.hypot(a[0] - b[0], a[1] - b[1]); }
}
