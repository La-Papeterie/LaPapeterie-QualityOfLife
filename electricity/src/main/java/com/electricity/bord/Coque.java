package com.electricity.bord;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Ce que la coque déplace d'eau, selon l'enfoncement. L'eau vient de l'extérieur et monte : une case où elle ne peut entrer qu'en passant
 * par plus haut (cale ouverte), ou pas du tout (compartiment fermé), contient de l'air qui porte le bateau.
 * Aucune classe de Minecraft ici : testé par {@code CoqueTest}. Immuable une fois calculée, la physique la lit depuis son propre fil.
 * shortcut: une coque noyée par-dessus bord garde son air, à revoir si l'on veut des naufrages par envahissement.
 */
public final class Coque {
    /** Faces d'une case qui arrêtent l'eau, un bit par direction : bas, haut, nord, sud, ouest, est (ordre de Direction). */
    private static final int[][] VERS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    public static final byte ETANCHE = 63;

    /** Compartiment relié à une pompe : cases par hauteur, et volume d'eau (m³) jusqu'à chaque hauteur. */
    public record Cuve(IntArrayList[] cases, double[] cumul) {
        public double capacite() { return cumul[cumul.length - 1]; }

        /** Hauteur de l'eau (depuis le bas du relevé) pour ce volume. */
        public double niveau(double eau) {
            for (int y = 0; y < cases.length; y++) if (cumul[y + 1] > cumul[y] && eau <= cumul[y + 1]) return y + Math.max(0, eau - cumul[y]) / (cumul[y + 1] - cumul[y]);
            for (int y = cases.length - 1; y >= 0; y--) if (cumul[y + 1] > cumul[y]) return y + 1;
            return 0;
        }
    }

    public final int nx, ny, nz;
    private final byte[] faces, plein;
    private final BitSet mouille;
    /** Volumes cumulés depuis la quille, par bloc de hauteur : blocs seuls, puis blocs et air. */
    private final double[] solide, total;
    /** Première hauteur occupée (dans le relevé), hauteur des blocs, et bord de la coque, sans ses superstructures. */
    public final int quille;
    public final double hauteur, bord;

    /** @param faces voir {@link #VERS} ; {@code plein} : part de la case occupée par le bloc, en seizièmes. Le tour du relevé doit être vide. */
    public Coque(int nx, int ny, int nz, byte[] faces, byte[] plein) {
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.faces = faces;
        this.plein = plein;
        mouille = new BitSet(faces.length);
        eau();
        double[] s = new double[ny], a = new double[ny];
        int bas = ny, haut = 0;
        for (int i = 0; i < faces.length; i++) {
            int y = i / (nx * nz);
            double p = plein[i] / 16.0;
            if (p > 0) {
                bas = Math.min(bas, y);
                haut = Math.max(haut, y + 1);
            }
            s[y] += p;
            // Porte, tuyau ou arbre dans la paroi : il arrête l'eau, mais ne compte que pour lui-même.
            a[y] += mouille.get(i) || faces[i] == ETANCHE ? p : 1;
        }
        quille = bas == ny ? 0 : bas;
        int n = Math.max(1, haut - quille);
        hauteur = n;
        solide = new double[n + 1];
        total = new double[n + 1];
        int large = 0;
        for (int y = 0; y < n && quille + y < ny; y++) {
            solide[y + 1] = solide[y] + s[quille + y];
            total[y + 1] = total[y] + a[quille + y];
            if (a[quille + y] > a[quille + large] + 1e-9) large = y;
        }
        // Une cabine ou une cheminée ne relève pas le bord : il s'arrête là où la coque se rétrécit d'un coup.
        int b = large + 1;
        while (b < n && a[quille + b] >= 0.6 * a[quille + large]) b++;
        bord = b;
    }

    int indice(int x, int y, int z) { return x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz ? -1 : (y * nz + z) * nx + x; }

    private boolean passe(int de, int vers, int d) { return faces[de] != ETANCHE && faces[vers] != ETANCHE && (faces[de] >> d & 1) == 0 && (faces[vers] >> (d ^ 1) & 1) == 0; }

    /** L'eau monte hauteur par hauteur : une case atteinte à sa propre hauteur est dehors, une case atteinte plus tard est à l'abri. */
    private void eau() {
        IntArrayList[] file = new IntArrayList[ny];
        for (int y = 0; y < ny; y++) file[y] = new IntArrayList();
        BitSet vu = new BitSet(faces.length);
        for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++)
            if (x == 0 || z == 0 || y == 0 || x == nx - 1 || z == nz - 1 || y == ny - 1) {
                int i = indice(x, y, z);
                if (faces[i] == ETANCHE) continue;
                vu.set(i);
                file[y].add(i);
            }
        for (int k = 0; k < ny; k++) {
            IntArrayList f = file[k];
            while (!f.isEmpty()) {
                int i = f.popInt(), x = i % nx, z = i / nx % nz, y = i / (nx * nz);
                if (y == k) mouille.set(i);
                for (int d = 0; d < 6; d++) {
                    int j = indice(x + VERS[d][0], y + VERS[d][1], z + VERS[d][2]);
                    if (j < 0 || vu.get(j) || !passe(i, j, d)) continue;
                    vu.set(j);
                    file[Math.max(k, j / (nx * nz))].add(j);
                }
            }
            file[k] = null;
        }
    }

    boolean dehors(int i) { return i < 0 || mouille.get(i); }

    boolean etanche(int i) { return i >= 0 && faces[i] == ETANCHE; }

    /** Case à l'abri de l'eau, où l'on peut verser du ballast. */
    public boolean sec(int i) { return i >= 0 && !mouille.get(i) && faces[i] != ETANCHE; }

    /** Cases à l'abri reliées à ces départs. Des tuyaux relient plusieurs compartiments : l'eau y monte ensemble. */
    public Cuve cuve(List<Integer> departs, BitSet pris) {
        IntArrayList[] c = new IntArrayList[ny];
        for (int y = 0; y < ny; y++) c[y] = new IntArrayList();
        IntArrayList f = new IntArrayList();
        for (int i : departs) if (sec(i) && !pris.get(i)) {
            pris.set(i);
            f.add(i);
        }
        double[] v = new double[ny];
        while (!f.isEmpty()) {
            int i = f.popInt(), x = i % nx, z = i / nx % nz, y = i / (nx * nz);
            c[y].add(i);
            v[y] += 1 - plein[i] / 16.0;
            for (int d = 0; d < 6; d++) {
                int j = indice(x + VERS[d][0], y + VERS[d][1], z + VERS[d][2]);
                if (!sec(j) || pris.get(j) || !passe(i, j, d)) continue;
                pris.set(j);
                f.add(j);
            }
        }
        double[] s = new double[ny + 1];
        for (int y = 0; y < ny; y++) s[y + 1] = s[y] + v[y];
        return new Cuve(c, s);
    }

    private static double lit(double[] t, double w) {
        if (w <= 0) return 0;
        if (w >= t.length - 1) return t[t.length - 1];
        int y = (int) w;
        return t[y] + (t[y + 1] - t[y]) * (w - y);
    }

    /** Eau déplacée (m³) quand la flottaison est à {@code w} blocs au-dessus de la quille. */
    public double deplace(double w) { return lit(total, w); }

    public double blocs(double w) { return lit(solide, w); }

    /** Air que contient la coque (m³). */
    public double air() { return total[total.length - 1] - solide[solide.length - 1]; }

    /** Enfoncement auquel la coque porte ce volume d'eau, ou sa hauteur si elle n'y arrive pas. */
    public double enfoncement(double m3) {
        for (int y = 0; y + 1 < total.length; y++) if (total[y + 1] >= m3) return y + (total[y + 1] > total[y] ? Math.max(0, m3 - total[y]) / (total[y + 1] - total[y]) : 0);
        return total.length - 1;
    }

    /**
     * Le jeu ne fait porter que les blocs plongés : ce facteur y ajoute l'air de la coque et le flotteur, et retire le ballast et le fret,
     * qui comptent comme de la place perdue.
     * @param lest poids ajouté, en m³ d'eau ; {@code flotteur} : portance à la ligne visée, en m³ ; {@code ligne} : flottaison visée
     */
    public double facteur(double w, double lest, double flotteur, double ligne) {
        double s = blocs(w);
        if (s < 1e-3) return 1;
        return Math.max(0, Math.min(200, (deplace(w) - lest + flotteur * Math.min(1.3, w / Math.max(0.5, ligne))) / s));
    }

}
