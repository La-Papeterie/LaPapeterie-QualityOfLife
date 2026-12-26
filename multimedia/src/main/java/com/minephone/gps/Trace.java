package com.minephone.gps;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Forme d'une route : ouvrages posés dessus et hauteur du sol. Sans classe de Minecraft, testé par TraceTest. */
public final class Trace {
    public static final String PONT = "pont", TUNNEL = "tunnel";
    /** Un relevé du sol tous les PAS blocs ; un point de plus si la ligne droite s'écarte du sol de plus d'ECART. */
    static final int PAS = 4;
    static final double ECART = 0.8;
    /** Longueur la plus courte d'un ouvrage (blocs). */
    public static final int COURT = 3;

    private Trace() {}

    /** Pont ou tunnel posé sur une route, entre deux distances (blocs) comptées depuis son premier point. */
    public record Ouvrage(String kind, int a, int b) {}

    /** Point d'une route. {@code auto} : ajouté pour suivre le sol, refait à chaque enregistrement. */
    public record Point(int x, int y, int z, boolean auto) {}

    /** Hauteur du bloc de surface. */
    public interface Sol { int y(int x, int z); }

    /** Bornes remises dans l'ordre et dans la route ; là où deux ouvrages se chevauchent, le dernier posé gagne. */
    public static List<Ouvrage> propres(List<Ouvrage> in, int longueur) {
        List<Ouvrage> out = new ArrayList<>();
        for (Ouvrage o : in) {
            int a = Math.max(0, Math.min(o.a, o.b)), b = Math.min(longueur, Math.max(o.a, o.b));
            if (!o.kind.equals(PONT) && !o.kind.equals(TUNNEL) || b - a < COURT) continue;
            List<Ouvrage> garde = new ArrayList<>();
            for (Ouvrage p : out) {
                if (p.b <= a || p.a >= b) garde.add(p);
                else {
                    if (a - p.a >= COURT) garde.add(new Ouvrage(p.kind, p.a, a));
                    if (p.b - b >= COURT) garde.add(new Ouvrage(p.kind, b, p.b));
                }
            }
            garde.add(new Ouvrage(o.kind, a, b));
            out = garde;
        }
        out.sort(Comparator.comparingInt(Ouvrage::a));
        return out;
    }

    public static String a(List<Ouvrage> l, double s) {
        for (Ouvrage o : l) if (s >= o.a && s <= o.b) return o.kind;
        return "";
    }

    /** Distance de chaque point depuis le premier, à plat. */
    public static double[] distances(List<int[]> pts) {
        double[] d = new double[pts.size()];
        for (int i = 1; i < d.length; i++) d[i] = d[i - 1] + Math.hypot(pts.get(i)[0] - pts.get(i - 1)[0], pts.get(i)[2] - pts.get(i - 1)[2]);
        return d;
    }

    /**
     * Pose un tracé sur le sol : garde les points donnés et en ajoute là où le terrain monte ou descend entre eux.
     * Sur un pont ou dans un tunnel, la route va droit d'un bout à l'autre au lieu de suivre le sol.
     *
     * @param pts x, y, z ; y = {@link Integer#MIN_VALUE} : à la surface
     */
    public static List<Point> pose(List<int[]> pts, List<Ouvrage> ouvrages, Sol sol) {
        double[] d = distances(pts);
        double total = d[d.length - 1];
        // Relevé du sol, sans la pointe isolée d'un arbre ou d'un poteau
        int n = (int) Math.ceil(total / PAS) + 1;
        double[] s = new double[n], brut = new double[n], h = new double[n];
        for (int i = 0; i < n; i++) {
            s[i] = Math.min(total, i * (double) PAS);
            double[] p = au(pts, d, s[i]);
            brut[i] = sol.y((int) Math.floor(p[0] + 0.5), (int) Math.floor(p[1] + 0.5));
        }
        for (int i = 0; i < n; i++) {
            double a = brut[Math.max(0, i - 1)], b = brut[Math.min(n - 1, i + 1)];
            h[i] = i > 0 && i < n - 1 && brut[i] - Math.max(a, b) > 5 ? (a + b) / 2 : brut[i];
        }
        // Points donnés : leur hauteur fait foi
        double[] y = new double[pts.size()];
        for (int i = 0; i < y.length; i++) y[i] = pts.get(i)[1] != Integer.MIN_VALUE ? pts.get(i)[1] : entre(s, h, d[i]);
        for (Ouvrage o : ouvrages) {
            double ya = profil(pts, d, y, s, h, o.a), yb = profil(pts, d, y, s, h, o.b);
            for (int i = 0; i < y.length; i++) if (pts.get(i)[1] == Integer.MIN_VALUE && d[i] > o.a && d[i] < o.b) y[i] = ya + (yb - ya) * (d[i] - o.a) / (o.b - o.a);
        }
        List<Point> out = new ArrayList<>();
        for (int i = 0; i < pts.size(); i++) {
            out.add(new Point(pts.get(i)[0], (int) Math.round(y[i]), pts.get(i)[2], false));
            if (i + 1 == pts.size()) break;
            List<double[]> ligne = new ArrayList<>();
            ligne.add(new double[]{d[i], y[i]});
            for (Ouvrage o : ouvrages) for (int b : new int[]{o.a, o.b}) if (b > d[i] + 1 && b < d[i + 1] - 1) ligne.add(new double[]{b, entre(s, h, b), 1});
            for (int k = 0; k < n; k++) if (s[k] > d[i] + 1 && s[k] < d[i + 1] - 1 && a(ouvrages, s[k]).isEmpty()) ligne.add(new double[]{s[k], h[k]});
            ligne.add(new double[]{d[i + 1], y[i + 1]});
            ligne.sort(Comparator.comparingDouble(v -> v[0]));
            boolean[] garde = new boolean[ligne.size()];
            for (int k = 0, a = 0; k < garde.length; k++) if (k == garde.length - 1 || ligne.get(k).length > 2) { // bouts d'ouvrage toujours gardés
                garde[k] = true;
                simplifie(ligne, a, k, garde);
                a = k;
            }
            int[] dernier = {pts.get(i)[0], pts.get(i)[2]};
            for (int k = 1; k + 1 < garde.length; k++) if (garde[k]) {
                double[] p = au(pts, d, ligne.get(k)[0]);
                int x = (int) Math.floor(p[0] + 0.5), z = (int) Math.floor(p[1] + 0.5);
                if (x == dernier[0] && z == dernier[1]) continue;
                out.add(new Point(x, (int) Math.round(ligne.get(k)[1]), z, true));
                dernier = new int[]{x, z};
            }
        }
        return out;
    }

    /** Douglas-Peucker sur la hauteur. */
    private static void simplifie(List<double[]> l, int a, int b, boolean[] garde) {
        if (b - a < 2) return;
        double[] p = l.get(a), q = l.get(b);
        int pire = -1;
        double e = ECART;
        for (int i = a + 1; i < b; i++) {
            double y = p[1] + (q[1] - p[1]) * (l.get(i)[0] - p[0]) / Math.max(1e-6, q[0] - p[0]), k = Math.abs(l.get(i)[1] - y);
            if (k > e) {
                e = k;
                pire = i;
            }
        }
        if (pire < 0) return;
        garde[pire] = true;
        simplifie(l, a, pire, garde);
        simplifie(l, pire, b, garde);
    }

    /** Hauteur de la route à la distance s : celle du point donné s'il y en a un juste là, sinon le sol. */
    private static double profil(List<int[]> pts, double[] d, double[] y, double[] s, double[] h, double at) {
        for (int i = 0; i < d.length; i++) if (Math.abs(d[i] - at) <= 1.5) return y[i];
        return entre(s, h, at);
    }

    private static double entre(double[] s, double[] h, double at) {
        for (int i = 1; i < s.length; i++) if (at <= s[i]) {
            double l = s[i] - s[i - 1];
            return l < 1e-6 ? h[i] : h[i - 1] + (h[i] - h[i - 1]) * (at - s[i - 1]) / l;
        }
        return h[h.length - 1];
    }

    /** Position (x, z) à la distance {@code at}. */
    public static double[] au(List<int[]> pts, double[] d, double at) {
        for (int i = 1; i < d.length; i++) if (at <= d[i] || i == d.length - 1) {
            double l = d[i] - d[i - 1], k = l < 1e-6 ? 0 : Math.max(0, Math.min(1, (at - d[i - 1]) / l));
            int[] a = pts.get(i - 1), b = pts.get(i);
            return new double[]{a[0] + (b[0] - a[0]) * k, a[2] + (b[2] - a[2]) * k};
        }
        return new double[]{pts.get(0)[0], pts.get(0)[2]};
    }
}
