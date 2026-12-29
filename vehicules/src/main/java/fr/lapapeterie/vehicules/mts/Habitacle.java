package fr.lapapeterie.vehicules.mts;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.baseclasses.RotationMatrix;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Écran central et glaces des rétroviseurs de chaque véhicule, dans son repère. Relevés sur les modèles des packs par
 * {@code vehicules/tools/habitacles} : un véhicule absent du fichier n'a ni l'un ni les autres.
 */
public final class Habitacle {
    /** @param coins haut gauche, haut droit, bas droit, bas gauche, vus du conducteur ; @param pose tablette ajoutée : elle a besoin d'une coque */
    public record Ecran(Point3D[] coins, boolean pose, float forme) {}

    /** @param cote g, c ou d ; @param forme contour (x, y) dans le plan de la glace ; @param toit hauteur du toit si ce rétroviseur est ajouté (il a besoin d'une coque), sinon 0 ; @param guidon s'il tourne avec le guidon */
    public record Glace(char cote, Point3D centre, Point3D droite, Point3D haut, float[] forme, float x0, float y0, float x1, float y1, double toit, double[] guidon) {
        /** La même glace, tournée avec le guidon ({@code guidon} : pivot y, z puis axe y, z). */
        public Glace braque(double angle) {
            if (guidon == null) return this;
            Point3D p = new Point3D(0, guidon[0], guidon[1]);
            return new Glace(cote, tourne(centre.copy().subtract(p), angle).add(p), tourne(droite, angle), tourne(haut, angle), forme, x0, y0, x1, y1, toit, guidon);
        }

        private Point3D tourne(Point3D q, double angle) {
            org.joml.Vector3d v = new org.joml.Vector3d(q.x, q.y, q.z).rotateAxis(angle, 0, guidon[2], guidon[3]);
            return new Point3D(v.x, v.y, v.z);
        }

        public float proportion() {
            return (x1 - x0) / (y1 - y0);
        }
    }

    /** Compteur du tableau de bord. @param fond emplacement d'origine plus grand que lui, à couvrir de noir, ou null ; @param caches instruments du pack qu'il remplace */
    public record Compteur(Ecran ecran, Ecran fond, int[] caches) {}

    private static Map<String, Habitacle> tous;
    /** Déjà cherché pour ce modèle, trouvé ou non : demandé pour chaque instrument de chaque voiture, à chaque image. */
    private static final Map<Object, java.util.Optional<Habitacle>> PAR_MODELE = new java.util.concurrent.ConcurrentHashMap<>();

    public final Ecran ecran;
    /** Grand écran des places arrière, ou null ; {@code fond} : l'emplacement d'origine, à couvrir de noir. */
    public final Ecran grand, fond;
    /** Null : pas de compteur sur le tableau de bord. */
    public final Compteur compteur;
    public final List<Glace> glaces = new ArrayList<>();
    /** Arrière du véhicule. */
    public final double arriere;

    private Habitacle(JsonObject o) {
        arriere = o.get("ar").getAsDouble();
        ecran = ecran(o, "ecran");
        grand = ecran(o, "grand");
        fond = ecran(o, "fond");
        if (o.has("compteur")) {
            JsonObject c = o.getAsJsonObject("compteur");
            JsonArray i = c.getAsJsonArray("c");
            int[] caches = new int[i.size()];
            for (int k = 0; k < caches.length; k++) caches[k] = i.get(k).getAsInt();
            Ecran q = ecran(c, "q");
            compteur = new Compteur(new Ecran(q.coins(), c.has("p"), q.forme()), ecran(c, "m"), caches);
        } else compteur = null;
        for (String z : new String[]{"g", "c", "d"}) {
            if (!o.has(z)) continue;
            JsonObject q = o.getAsJsonObject(z);
            JsonArray f = q.getAsJsonArray("f");
            float[] p = new float[f.size()];
            float x0 = 9, y0 = 9, x1 = -9, y1 = -9;
            for (int i = 0; i < p.length; i++) {
                p[i] = f.get(i).getAsFloat();
                if (i % 2 == 0) {
                    x0 = Math.min(x0, p[i]);
                    x1 = Math.max(x1, p[i]);
                } else {
                    y0 = Math.min(y0, p[i]);
                    y1 = Math.max(y1, p[i]);
                }
            }
            glaces.add(new Glace(z.charAt(0), point(q, "o"), point(q, "x"), point(q, "y"), p, x0, y0, x1, y1, q.has("toit") ? q.get("toit").getAsDouble() : 0,
                    q.has("t") ? new double[]{q.getAsJsonArray("t").get(0).getAsDouble(), q.getAsJsonArray("t").get(1).getAsDouble(), q.getAsJsonArray("t").get(2).getAsDouble(), q.getAsJsonArray("t").get(3).getAsDouble()} : null));
        }
    }

    private static Ecran ecran(JsonObject o, String n) {
        if (!o.has(n)) return null;
        JsonArray a = o.getAsJsonArray(n);
        Point3D[] c = new Point3D[4];
        for (int i = 0; i < 4; i++) c[i] = new Point3D(a.get(i * 3).getAsDouble(), a.get(i * 3 + 1).getAsDouble(), a.get(i * 3 + 2).getAsDouble());
        return new Ecran(c, n.equals("ecran") && o.has("pose"), (float) (c[0].distanceTo(c[1]) / c[0].distanceTo(c[3])));
    }

    private static Point3D point(JsonObject o, String n) {
        JsonArray a = o.getAsJsonArray(n);
        return new Point3D(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    public static Habitacle de(EntityVehicleF_Physics v) {
        java.util.Optional<Habitacle> h = PAR_MODELE.get(v.definition);
        if (h == null) PAR_MODELE.put(v.definition, h = java.util.Optional.ofNullable(cherche(v.definition.packID + ":" + v.definition.systemName)));
        return h.orElse(null);
    }

    private static synchronized Habitacle cherche(String type) {
        if (tous == null) {
            tous = new HashMap<>();
            try (var in = new InputStreamReader(Habitacle.class.getResourceAsStream("/assets/lapapeterie_vehicules/habitacles.json"), StandardCharsets.UTF_8)) {
                for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) tous.putIfAbsent(e.getKey().split("#")[0], new Habitacle(e.getValue().getAsJsonObject())); // « #modèle » : deux tôleries sous le même nom
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Habitacles illisibles : ni CarPlay ni rétroviseurs", e);
            }
        }
        return tous.get(type);
    }

    // ------------------------------------------------------------ repère du véhicule

    /** Place du véhicule à cet instant de l'image, comme MTS le dessine. */
    public record Pose(Point3D pos, RotationMatrix sens, Point3D echelle) {
        public static Pose de(EntityVehicleF_Physics v, float pt) {
            RotationMatrix r = new RotationMatrix();
            v.getInterpolatedOrientation(r, pt);
            return new Pose(v.prevPosition.copy().interpolate(v.position, pt), r, v.prevScale.copy().interpolate(v.scale, pt));
        }

        public Vec3 monde(Point3D l) {
            Point3D p = l.copy().multiply(echelle).rotate(sens).add(pos);
            return new Vec3(p.x, p.y, p.z);
        }

        public Vec3 direction(double x, double y, double z) {
            Point3D p = new Point3D(x, y, z).rotate(sens);
            return new Vec3(p.x, p.y, p.z);
        }
    }

    /** Point visé sur l'écran depuis cet œil : {distance, x de 0 à 1, y de 0 à 1}, ou null. */
    public static double[] vise(Ecran e, Pose p, Vec3 oeil, Vec3 regard) {
        Vec3 a = p.monde(e.coins[0]), u = p.monde(e.coins[1]).subtract(a), v = p.monde(e.coins[3]).subtract(a), n = u.cross(v);
        double k = regard.dot(n);
        if (Math.abs(k) < 1e-6) return null;
        double t = a.subtract(oeil).dot(n) / k;
        if (t <= 0 || t > 3.5) return null;
        Vec3 q = oeil.add(regard.scale(t)).subtract(a);
        double x = q.dot(u) / u.lengthSqr(), y = q.dot(v) / v.lengthSqr();
        return x < 0 || y < 0 || x > 1 || y > 1 ? null : new double[]{t, x, y};
    }
}
