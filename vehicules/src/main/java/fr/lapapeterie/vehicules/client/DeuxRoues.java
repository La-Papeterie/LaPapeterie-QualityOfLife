package fr.lapapeterie.vehicules.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.persomanager.client.Joints;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import mcinterface1201.WrapperPlayer;
import minecrafttransportsimulator.baseclasses.ComputedVariable;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Vélos et motos, côté client : le pédalier qui tourne quand on pédale, et le pilote assis dessus, mains au guidon et pieds sur les pédales. */
public final class DeuxRoues {
    /** Un pixel du modèle de joueur, en blocs. */
    private static final float PIXEL = .9375f / 16;
    private static final int BRAS = 4, AVANT_BRAS = 5, CUISSE = 6, MOLLET = 6;

    /** Cotes en blocs, dans le repère du véhicule ; (y, z) sauf {@code poignee} (x, y, z). */
    private record Cotes(float[] selle, float[] poignee, float[] pied, float[] bas, float[] haut, float manivelle, float buste) {}

    private static final class Etat {
        double ici, avant;
        boolean pret;
    }

    private static Map<String, Cotes> cotes;
    private static final Map<EntityVehicleF_Physics, Etat> ETATS = new WeakHashMap<>();

    private DeuxRoues() {}

    private static Cotes de(EntityVehicleF_Physics v) {
        if (cotes == null) {
            cotes = new HashMap<>();
            try (var in = new InputStreamReader(DeuxRoues.class.getResourceAsStream("/assets/lapapeterie_vehicules/deux_roues.json"), StandardCharsets.UTF_8)) {
                for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    boolean velo = o.has("man");
                    cotes.put(e.getKey(), new Cotes(lit(o, "selle"), lit(o, "poignee"), lit(o, velo ? "bb" : "pied"), lit(o, "d0"), lit(o, "d1"), velo ? o.get("man").getAsFloat() : 0, o.get("buste").getAsFloat()));
                }
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Cotes des deux-roues illisibles : pas de pose du pilote", e);
            }
        }
        return "lapapeterie_engins".equals(v.definition.packID) ? cotes.get(v.definition.systemName) : null;
    }

    private static float[] lit(JsonObject o, String n) {
        JsonArray a = o.getAsJsonArray(n);
        float[] r = new float[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsFloat();
        return r;
    }

    /** Angle du guidon en radians, le même que dans les animations du modèle. */
    static double braquage(EntityVehicleF_Physics v, float pt) {
        return Math.toRadians(-.75 * v.getOrCreateVariable("rudder").computeValue(pt));
    }

    /** À chaque tick : le pédalier avance avec le vélo tant qu'on pédale, et reste immobile en roue libre. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(mc.level)) {
            Cotes c = de(v);
            if (c == null || c.manivelle == 0) continue;
            Etat e = ETATS.computeIfAbsent(v, k -> new Etat());
            if (!e.pret) {
                v.getOrCreateVariable("velo_manivelle").setFunctionTo(new ComputedVariable(v, "velo_manivelle", p -> angle(e, p), true));
                e.pret = true;
            }
            e.avant = e.ici;
            if (v.throttleVar.currentValue <= .02 || MtsBridge.driver(v) == null) continue;
            double pas = v.axialVelocity * v.speedFactor; // blocs parcourus dans ce tick
            // un tour de manivelle fait 3 m au départ, 6 m à pleine vitesse : la cadence reste celle d'un cycliste
            e.ici += 360 * pas / Mth.clamp(3 + Math.abs(pas) * 9, 3, 6);
            if (Math.abs(e.ici) > 36000) {
                double d = Math.signum(e.ici) * 36000;
                e.ici -= d;
                e.avant -= d;
            }
        }
    }

    private static double angle(Etat e, double p) {
        return p == 0 ? e.ici : e.avant + (e.ici - e.avant) * p;
    }

    /** Assoit le joueur sur sa selle. Les angles sont recalculés à chaque image à partir des vraies places du guidon et des pédales. */
    public static boolean pose(PlayerModel<?> m, LivingEntity e) {
        if (!(e instanceof Player joueur) || !e.isPassenger()) return false;
        if (!(WrapperPlayer.getWrapperFor(joueur).getEntityRiding() instanceof APart siege) || siege.vehicleOn == null) return false;
        EntityVehicleF_Physics v = siege.vehicleOn;
        Cotes c = de(v);
        if (c == null) return false;
        boolean pilote = siege.placementDefinition.isController;
        float pt = Minecraft.getInstance().getFrameTime();
        float buste = pilote ? c.buste : .06f;
        // le bassin reste sur la selle, c'est le haut du corps qui part vers l'avant
        float y = 12 - 12 * Mth.cos(buste), z = -12 * Mth.sin(buste);
        m.body.setRotation(buste, 0, 0);
        m.body.setPos(0, y, z);
        m.head.y = y;
        m.head.z = z;
        double tourne = pilote ? braquage(v, pt) : 0;
        Etat et = ETATS.get(v);
        double man = et == null ? 0 : Math.toRadians(angle(et, pt));
        for (int cote = -1; cote <= 1; cote += 2) { // -1 à droite, 1 à gauche
            ModelPart bras = cote < 0 ? m.rightArm : m.leftArm, jambe = cote < 0 ? m.rightLeg : m.leftLeg;
            bras.setPos(cote * 5, y + 2 * Mth.cos(buste), z + 2 * Mth.sin(buste));
            jambe.setPos(cote * 2.1f, 12, 0);
            Vector3f main, pied;
            if (pilote) {
                main = new Vector3f(cote * c.poignee[0], c.poignee[1], c.poignee[2]);
                Vector3f axe = new Vector3f(0, c.haut[0] - c.bas[0], c.haut[1] - c.bas[1]).normalize(), pivot = new Vector3f(0, c.bas[0], c.bas[1]);
                main.sub(pivot).rotateAxis((float) tourne, axe.x, axe.y, axe.z).add(pivot);
                // manivelle gauche en haut à l'angle zéro
                double a = man + (cote > 0 ? 0 : Math.PI);
                pied = new Vector3f(cote * .15f, c.pied[0] + c.manivelle * (float) Math.cos(a) + .02f, c.pied[1] + c.manivelle * (float) Math.sin(a) - .03f);
                if (c.manivelle == 0) pied.x = cote * .19f;
                versModele(main, c.selle);
                versModele(pied, c.selle);
            } else { // derrière : mains sur la taille du pilote, pieds sur les cale-pieds arrière
                main = new Vector3f(cote * 3.6f, 9, -7.5f);
                pied = new Vector3f(cote * 3.4f, 12 + 7.4f, -3.2f);
            }
            membre(bras, main, BRAS, AVANT_BRAS, -1, new Vector3f(cote * .75f, .75f, .35f));
            membre(jambe, pied, CUISSE, MOLLET, 1, new Vector3f(cote * .16f, 0, -1));
        }
        return true;
    }

    /** Du repère du véhicule à celui du modèle de joueur : le bassin (hauteur 12) est sur la selle, l'avant est vers -z et le bas vers +y. */
    private static void versModele(Vector3f p, float[] selle) {
        p.set(p.x / PIXEL, 12 - (p.y - selle[0]) / PIXEL, -(p.z - selle[1]) / PIXEL);
    }

    /**
     * Place le bout d'un membre à deux os sur un point.
     * @param sens sens du pli de l'articulation, comme {@link Joints#bend} : -1 pour un coude, 1 pour un genou
     * @param pole côté vers lequel part l'articulation
     */
    private static void membre(ModelPart q, Vector3f cible, float l1, float l2, int sens, Vector3f pole) {
        Vector3f t = new Vector3f(cible).sub(q.x, q.y, q.z);
        float d = Mth.clamp(t.length(), Math.abs(l1 - l2) + .5f, l1 + l2 - .02f);
        float pli = sens * (float) Math.acos(Mth.clamp((d * d - l1 * l1 - l2 * l2) / (2 * l1 * l2), -1, 1));
        // le membre au repos pend vers +y : direction de son bout, et côté où sort l'articulation
        Vector3f bout = new Vector3f(0, l1 + l2 * Mth.cos(pli), l2 * Mth.sin(pli)).normalize(), dos = new Vector3f(0, bout.z * sens, -bout.y * sens);
        t.normalize();
        pole.sub(new Vector3f(t).mul(pole.dot(t))).normalize();
        Matrix3f de = new Matrix3f(bout, dos, new Vector3f(bout).cross(dos)), vers = new Matrix3f(t, pole, new Vector3f(t).cross(pole));
        Vector3f a = vers.mul(de.transpose()).getEulerAnglesZYX(new Vector3f());
        q.setRotation(a.x, a.y, a.z);
        Joints.bend(q, pli);
    }
}
