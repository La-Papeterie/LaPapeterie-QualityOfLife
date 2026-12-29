package fr.lapapeterie.vehicules.livraison;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Où poser un véhicule livré : calculs sans Minecraft. Lacet en degrés, sens de MTS : l'avant est (sin, cos) en (x, z). */
public final class Places {
    /** Rue du GPS : points {x, y, z}. @param sens 0 : double sens ; 1 : dans l'ordre des points ; -1 : à l'envers */
    public record Voie(double[][] points, double largeur, int sens) {}

    public record Place(double x, double y, double z, double lacet) {}

    /** Demi-longueur, demi-largeur et hauteur d'un véhicule, et ce qu'il descend sous son origine. */
    public record Gabarit(double l, double w, double h, double bas) {}

    public interface Route {
        boolean est(int x, int z);
    }

    private static final double PAS = 3, BOUT = 6, MARGE = .3;

    private Places() {}

    /** Bloc de chaussée FlenixRoads (route, marquage, rue), pas un trottoir. */
    public static boolean chaussee(String id) {
        if (!id.startsWith("flenixroads:")) return false;
        String n = id.substring(12);
        return n.startsWith("road_block") || n.startsWith("street_block") || n.startsWith("line_block")
                || n.startsWith("double_line_block") || n.startsWith("icon_");
    }

    /** Places au bord droit des rues, dans le sens de la circulation, de la plus proche à la plus lointaine. */
    public static List<Place> rues(List<Voie> voies, double x, double y, double z, Gabarit g, double rayon) {
        List<Place> l = new ArrayList<>();
        for (Voie v : voies) {
            double total = 0, fait = 0;
            for (int i = 1; i < v.points.length; i++) total += longueur(v.points[i - 1], v.points[i]);
            double bout = total > 2 * BOUT + PAS ? BOUT : 0; // jamais dans un carrefour
            for (int i = 1; i < v.points.length; i++) {
                double[] a = v.points[i - 1], b = v.points[i];
                double d = longueur(a, b);
                if (d < .01) continue;
                double ux = (b[0] - a[0]) / d, uz = (b[2] - a[2]) / d;
                double ici = (x - a[0]) * ux + (z - a[2]) * uz; // le joueur, projeté sur la rue
                for (double s = ici - Math.floor(ici / PAS) * PAS; s <= d; s += PAS) {
                    if (fait + s < bout || fait + s > total - bout) continue;
                    double cx = a[0] + ux * s, cz = a[2] + uz * s, cy = a[1] + (b[1] - a[1]) * s / d;
                    if (Math.hypot(cx - x, cz - z) > rayon || Math.abs(cy - y) > 24) continue;
                    if (v.sens >= 0) l.add(bord(cx, cy, cz, ux, uz, v.largeur, g));
                    if (v.sens <= 0) l.add(bord(cx, cy, cz, -ux, -uz, v.largeur, g));
                }
                fait += d;
            }
        }
        l.sort(Comparator.comparingDouble(p -> Math.hypot(p.x - x, p.z - z)));
        return l;
    }

    private static double longueur(double[] a, double[] b) {
        return Math.hypot(b[0] - a[0], b[2] - a[2]);
    }

    /** Vers le sud (0, 1), la droite est à l'ouest (-1, 0). */
    private static Place bord(double x, double y, double z, double ux, double uz, double largeur, Gabarit g) {
        double e = Math.max(0, largeur / 2 - g.w - MARGE);
        return new Place(x - uz * e, y, z + ux * e, Math.toDegrees(Math.atan2(ux, uz)));
    }

    /** Sans rue enregistrée : sur les blocs de route eux-mêmes, dans leur longueur. */
    public static List<Place> blocs(Route r, double x, double y, double z, Gabarit g, int rayon) {
        int cx = (int) Math.floor(x), cz = (int) Math.floor(z), n = 2 * rayon + 1, tour = (int) Math.ceil(g.l) + 1;
        boolean[][] vu = new boolean[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) vu[i][j] = r.est(cx - rayon + i, cz - rayon + j);
        List<Place> l = new ArrayList<>();
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            if (!vu[i][j]) continue;
            int mieux = 0, lacet = 0;
            for (int k = 0; k < 8; k++) {
                double ux = Math.sin(Math.toRadians(k * 22.5)), uz = Math.cos(Math.toRadians(k * 22.5));
                int c = Math.min(suite(vu, i, j, ux, uz, 12), suite(vu, i, j, -ux, -uz, 12));
                if (c <= mieux) continue;
                mieux = c;
                lacet = k;
            }
            if (mieux >= tour) l.add(new Place(cx - rayon + i + .5, y, cz - rayon + j + .5, lacet * 22.5));
        }
        l.sort(Comparator.comparingDouble(p -> Math.hypot(p.x - x, p.z - z)));
        return l;
    }

    private static int suite(boolean[][] vu, int i, int j, double ux, double uz, int max) {
        for (int k = 1; k <= max; k++) {
            int a = (int) Math.round(i + ux * k), b = (int) Math.round(j + uz * k);
            if (a < 0 || b < 0 || a >= vu.length || b >= vu.length || !vu[a][b]) return k - 1;
        }
        return max;
    }

    /** Deux rectangles au sol se touchent-ils ? */
    public static boolean touche(double x1, double z1, double lacet1, double l1, double w1, double x2, double z2, double lacet2, double l2, double w2) {
        double[][] axes = {axe(lacet1), axe(lacet1 + 90), axe(lacet2), axe(lacet2 + 90)};
        for (double[] a : axes) {
            double d = Math.abs((x2 - x1) * a[0] + (z2 - z1) * a[1]);
            if (d > portee(a, axes[0], axes[1], l1, w1) + portee(a, axes[2], axes[3], l2, w2)) return false;
        }
        return true;
    }

    private static double[] axe(double lacet) {
        return new double[]{Math.sin(Math.toRadians(lacet)), Math.cos(Math.toRadians(lacet))};
    }

    private static double portee(double[] a, double[] long_, double[] travers, double l, double w) {
        return l * Math.abs(a[0] * long_[0] + a[1] * long_[1]) + w * Math.abs(a[0] * travers[0] + a[1] * travers[1]);
    }
}
