package fr.lapapeterie.vehicules.chantier;

/**
 * Géométrie du bras de la pelleteuse, dans le repère du véhicule (x gauche, y haut, z avant), angles en degrés, positifs vers le haut.
 * Les mêmes cotes servent au modèle : tools/chantier/engins.py. Modèle au repos : tout le bras tendu vers l'avant, à l'horizontale.
 */
public final class Bras {
    public static final double X = -0.25, AY = 1.55, AZ = 0.75, FLECHE = 4.3, BRAS = 2.3, GODET = 1.2;
    /** Butées : flèche, bras, godet (chacun par rapport à la pièce qui le porte). */
    public static final double[] MIN = {-48, -152, -138}, MAX = {60, -22, 55};
    public static final double[] REPOS = {42, -128, -95};

    private Bras() {}

    /** Point (x, y, z) de la pièce n (0 tourelle, 1 flèche, 2 bras, 3 godet) donné au repos, une fois les angles appliqués. a = tourelle, flèche, bras, godet. */
    public static double[] point(int n, double x, double y, double z, double[] a) {
        double[] p = {y, z};
        if (n >= 3) p = autour(p, AY, AZ + FLECHE + BRAS, a[3]);
        if (n >= 2) p = autour(p, AY, AZ + FLECHE, a[2]);
        if (n >= 1) p = autour(p, AY, AZ, a[1]);
        double t = Math.toRadians(a[0]), c = Math.cos(t), s = Math.sin(t);
        return new double[]{x * c + p[1] * s, p[0], p[1] * c - x * s};
    }

    private static double[] autour(double[] p, double y, double z, double deg) {
        double t = Math.toRadians(deg), c = Math.cos(t), s = Math.sin(t), dy = p[0] - y, dz = p[1] - z;
        return new double[]{y + dy * c + dz * s, z + dz * c - dy * s};
    }

    /** Points de contact du godet : les dents et le milieu du fond. */
    public static double[][] dents(double[] a) {
        double z = AZ + FLECHE + BRAS;
        double[][] r = new double[5][];
        for (int i = 0; i < 3; i++) r[i] = point(3, X + (i - 1) * .42, AY, z + GODET, a);
        r[3] = point(3, X - .42, AY + .3, z + GODET * .55, a);
        r[4] = point(3, X + .42, AY + .3, z + GODET * .55, a);
        return r;
    }

    public static double[] centreGodet(double[] a) {
        return point(3, X, AY - .1, AZ + FLECHE + BRAS + GODET * .55, a);
    }

    /** Hauteur de la normale de l'ouverture : 1 = godet à plat plein, -1 = retourné. */
    public static double ouverture(double[] a) {
        return -Math.cos(Math.toRadians(a[1] + a[2] + a[3]));
    }

    /** Vérin entre P (sur la pièce qui porte) et Q (sur la pièce qui tourne de deg autour de y, z) : {angle à donner au corps, allongement}. */
    public static double[] verin(double py, double pz, double qy, double qz, double y, double z, double deg) {
        double[] q = autour(new double[]{qy, qz}, y, z, deg);
        double a0 = Math.toDegrees(Math.atan2(qy - py, qz - pz)), a1 = Math.toDegrees(Math.atan2(q[0] - py, q[1] - pz));
        return new double[]{a1 - a0, Math.hypot(q[0] - py, q[1] - pz) - Math.hypot(qy - py, qz - pz)};
    }
}
