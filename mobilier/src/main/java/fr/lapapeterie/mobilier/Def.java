package fr.lapapeterie.mobilier;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Un meuble du catalogue ({@code mobilier/catalogue.json}, écrit par tools/catalogue.py). Cotes en pixels, face avant au nord. */
public final class Def {
    /** Porte ou tiroir : pivot vertical (y), pivot horizontal (x), tiroir (z) ou glissière (g). */
    public static final class Piece {
        public String g, m;
        public float a;
        public float[] p, c;
    }

    private static final class Fichier {
        String[] categories;
        List<Def> meubles;
    }

    public String id, nom, modele, son, atelier, geste, bouton = "";
    public int cat, teinte = -1, cases, lumiere;
    public float assise, couche;
    public boolean dort, canape, courant, chaleur, four, eau, bain, douche, verre, laver, coffre, jette, repare, gonfle, bac, passe, toilettes, cafe, etal, petit;
    public double[][] boites;
    public double[][] etageres = {};
    public int[][] parties = {};
    /** Luminaire à ampoule du réseau électrique : style d'Electricity le plus proche, pose (sol, plafond, mur, tout), nombre d'ampoules et foyer en pixels. */
    public String lampe, pose;
    public int ampoules = 1;
    public double[] foyer;
    public Piece[] pieces = {};
    public Map<String, Integer> cout;

    public static final String[] CATEGORIES;
    public static final List<Def> TOUS;

    static {
        try (var in = new InputStreamReader(Def.class.getResourceAsStream("/mobilier/catalogue.json"), StandardCharsets.UTF_8)) {
            Fichier f = new Gson().fromJson(in, Fichier.class);
            CATEGORIES = f.categories;
            TOUS = f.meubles;
        } catch (Exception e) {
            throw new IllegalStateException("Catalogue de meubles illisible", e);
        }
    }

    private static final Map<String, Def> PAR_ID = new java.util.HashMap<>();

    static {
        for (Def d : TOUS) PAR_ID.put(d.id, d);
    }

    public static Def de(String id) {
        return PAR_ID.get(id);
    }

    /** Le bouton marche/arrêt ne prend pas la place des tiroirs : il n'est que sur une zone. */
    public boolean surBouton(double x, double y, boolean dessus) {
        return switch (bouton) {
            case "tout" -> true;
            case "haut" -> dessus || y > 15;
            case "bandeau" -> dessus || y > 11.7;
            case "droite" -> x > 11.4;
            default -> false;
        };
    }

    /** Rangement ou plateau que l'on manie à la main avec Diegesis. */
    public boolean station() {
        return cases > 0 && (pieces.length > 0 || etal);
    }

    /** Appareil raccordé à l'arrivée d'eau et à l'évacuation. */
    public boolean plomberie() {
        return eau || laver || toilettes;
    }

    public boolean allumable() {
        return !bouton.isEmpty() && !repare && !gonfle;
    }

    /** Pièces qui cachent une étagère : on n'atteint celle-ci que si l'une d'elles est ouverte. Vide : rien ne la cache. */
    public int devant(int etagere) {
        int m = 0;
        double[] e = etageres[etagere];
        for (int i = 0; i < pieces.length; i++) {
            float[] c = pieces[i].c;
            if (c[0] < e[2] && c[3] > e[0] && c[1] <= e[4] + 2 && c[4] > e[4] + .5) m |= 1 << i;
        }
        return m;
    }

    private final Map<Long, VoxelShape> formes = new java.util.concurrent.ConcurrentHashMap<>();

    /** Forme vue depuis un des blocs occupés ({@code dx, dy, dz} : décalage dans le monde depuis le bloc maître). */
    public VoxelShape forme(Direction f, int dx, int dy, int dz) {
        return formes.computeIfAbsent((long) f.get2DDataValue() << 12 | (dx + 8) << 8 | (dy + 8) << 4 | dz + 8, k -> {
            VoxelShape s = Shapes.empty();
            for (double[] b : boites) {
                double[] p = tourne(b[0] - 8, b[2] - 8, f), q = tourne(b[3] - 8, b[5] - 8, f);
                s = Shapes.or(s, Shapes.create(Math.min(p[0], q[0]) / 16 + .5 - dx, b[1] / 16 - dy, Math.min(p[1], q[1]) / 16 + .5 - dz,
                        Math.max(p[0], q[0]) / 16 + .5 - dx, b[4] / 16 - dy, Math.max(p[1], q[1]) / 16 + .5 - dz));
            }
            return s.optimize();
        });
    }

    /** Repère du meuble (avant au nord) vers le monde. */
    public static double[] tourne(double x, double z, Direction f) {
        return switch (f) {
            case SOUTH -> new double[]{-x, -z};
            case EAST -> new double[]{-z, x};
            case WEST -> new double[]{z, -x};
            default -> new double[]{x, z};
        };
    }

    /** Monde vers le repère du meuble. */
    public static double[] detourne(double x, double z, Direction f) {
        return switch (f) {
            case SOUTH -> new double[]{-x, -z};
            case EAST -> new double[]{z, -x};
            case WEST -> new double[]{-z, x};
            default -> new double[]{x, z};
        };
    }
}
