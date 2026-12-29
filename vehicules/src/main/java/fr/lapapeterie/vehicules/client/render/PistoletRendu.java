package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.block.FacingEntityBlock;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.client.PompiersClient;
import fr.lapapeterie.vehicules.mts.Trappe;
import fr.lapapeterie.vehicules.pompiers.Citerne;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Pistolet de la pompe : accroché, dans la main du client, ou branché au véhicule, avec son tuyau. Il glisse d'une place à l'autre. */
final class PistoletRendu {
    private static final String NS = "lapapeterie_vehicules";
    private static final ResourceLocation BLANC = new ResourceLocation("textures/misc/white.png");
    private static final long GLISSE = 380;

    /** Place dans le monde ; le bec pointe vers le nord du modèle. */
    private record Place(Vec3 pos, Quaternionf sens) {}

    private static final class Suivi {
        int etape;
        long depuis;
        Place depart, vu;
    }

    private static final Map<PompeBlockEntity, Suivi> SUIVIS = new WeakHashMap<>();

    private PistoletRendu() {}

    /** @param pose origine au coin du bloc de la pompe */
    static void dessine(PompeBlockEntity pompe, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        Level l = pompe.getLevel();
        if (l == null) return;
        Vec3 coin = Vec3.atLowerCornerOf(pompe.getBlockPos());
        float lacet = 180 - pompe.getBlockState().getValue(FacingEntityBlock.FACING).toYRot();
        Quaternionf pied = Axis.YP.rotationDegrees(lacet);
        Place range = new Place(point(coin, pied, 16.3f, 14.6f, 8), new Quaternionf(pied).mul(sens(new Vector3f(0, 1, 0), new Vector3f(1, 0, 0))));
        Place but = switch (pompe.getEtape()) {
            case PompeBlockEntity.EN_MAIN, PompeBlockEntity.RETOUR -> main(l, pompe, pt);
            case PompeBlockEntity.BRANCHE -> branche(l, pompe, coin, pt);
            default -> null;
        };
        int etape = but == null ? PompeBlockEntity.RANGE : pompe.getEtape();
        if (but == null) but = range;
        Suivi s = SUIVIS.computeIfAbsent(pompe, k -> new Suivi());
        long t = Util.getMillis();
        if (s.vu == null) { // vue pour la première fois : pas de glissade
            s.etape = etape;
            s.vu = but;
        } else if (s.etape != etape) {
            s.etape = etape;
            s.depart = s.vu;
            s.depuis = t;
        }
        float k = s.depart == null ? 1 : Math.min(1, (t - s.depuis) / (float) GLISSE);
        if (k >= 1) s.depart = null;
        else {
            k = k * k * (3 - 2 * k);
            but = new Place(s.depart.pos.lerp(but.pos, k), new Quaternionf(s.depart.sens).slerp(but.sens, k));
        }
        s.vu = but;

        pose.pushPose();
        if (etape == PompeBlockEntity.RANGE && s.depart == null) {
            pose.pushPose();
            pose.translate(.5, 0, .5);
            pose.mulPose(pied);
            pose.translate(-.5, 0, -.5);
            fr.lapapeterie.mobilier.client.Remplace.piece(NS, "pompe_a_essence", "m_tuyau", pose, buf, light);
            pose.popPose();
        } else {
            Vec3 bout = but.pos.add(vec(new Vector3f(0, -.5f / 16, 3.4f / 16).rotate(but.sens)));
            PompiersClient.trace(pose.last(), buf.getBuffer(RenderType.entitySolid(BLANC)), l, coin, point(coin, pied, 14.8f, 12.4f, 6.6f), bout, .027, 0xFF1C1D20);
        }
        pose.translate(but.pos.x - coin.x, but.pos.y - coin.y, but.pos.z - coin.z);
        pose.mulPose(but.sens);
        int lum = etape == PompeBlockEntity.RANGE ? light : LevelRenderer.getLightColor(l, BlockPos.containing(but.pos));
        fr.lapapeterie.mobilier.client.Remplace.piece(NS, pompe.getDispUnit().equals("kWh") && etape != PompeBlockEntity.RANGE ? "prise" : "pistolet", "m_corps", pose, buf, lum);
        pose.popPose();
    }

    /** Point du modèle de la pompe, en pixels. */
    private static Vec3 point(Vec3 coin, Quaternionf pied, float x, float y, float z) {
        return coin.add(.5, 0, .5).add(vec(new Vector3f(x / 16 - .5f, y / 16, z / 16 - .5f).rotate(pied)));
    }

    private static Place main(Level l, PompeBlockEntity pompe, float pt) {
        Player j = pompe.getClient() == null ? null : l.getPlayerByUUID(pompe.getClient());
        if (j == null) return null;
        Minecraft mc = Minecraft.getInstance();
        double d = j.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (j == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            Vec3 r = j.getViewVector(pt), droite = Vec3.directionFromRotation(0, j.getViewYRot(pt) + 90), haut = droite.cross(r);
            return new Place(j.getEyePosition(pt).add(r.scale(.62)).add(droite.scale(.34 * d)).add(haut.scale(-.27)), sens(r.subtract(droite.scale(.18 * d)).toVector3f(), haut.toVector3f()));
        }
        float corps = Mth.rotLerp(pt, j.yBodyRotO, j.yBodyRot);
        Vec3 r = Vec3.directionFromRotation(20, corps), droite = Vec3.directionFromRotation(0, corps + 90);
        double h = j.isCrouching() ? .55 : j.isPassenger() ? .35 : .72;
        return new Place(j.getPosition(pt).add(0, h * j.getBbHeight() / 1.8, 0).add(droite.scale(.36 * d)).add(r.scale(.12)), sens(r.toVector3f(), new Vector3f(0, 1, 0)));
    }

    private static Place branche(Level l, PompeBlockEntity pompe, Vec3 coin, float pt) {
        EntityVehicleF_Physics v = pompe.getVehicule() == null ? null : Citerne.trouve(l, pompe.getVehicule());
        if (v == null) return null;
        Trappe.Point t = Trappe.de(v, coin.add(.5, 0, .5), pt);
        return new Place(t.pos().add(t.dehors().scale(.27)).add(0, .05, 0), sens(t.dehors().scale(-1).toVector3f(), new Vector3f(0, 1, 0)));
    }

    /** Rotation qui tourne le nord du modèle vers {@code devant}, le dessus au plus près de {@code haut}. */
    private static Quaternionf sens(Vector3f devant, Vector3f haut) {
        Vector3f z = new Vector3f(devant).normalize().negate(), x = new Vector3f(haut).cross(z).normalize(), y = new Vector3f(z).cross(x);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    private static Vec3 vec(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }
}
