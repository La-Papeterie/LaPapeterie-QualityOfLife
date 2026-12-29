package fr.lapapeterie.vehicules.client;

import com.minephone.client.CarPlay;
import com.minephone.client.CarPlayScreen;
import com.minephone.client.ClientBt;
import com.minephone.client.Clip;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.qualityoflife.client.Champ;
import fr.lapapeterie.vehicules.mts.Habitacle;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import mcinterface1201.WrapperPlayer;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** CarPlay dans les véhicules : l'écran posé sur le tableau de bord, la visée et le clic. L'interface elle-même est dans {@link CarPlay}. */
public final class CarPlayVue {
    static final ResourceLocation BLANC = new ResourceLocation("textures/misc/white.png");
    private static final int PLEIN = 0xF000F0;

    private static APart siege;
    private static EntityVehicleF_Physics voiture;
    private static String quittee;
    private static int dehors, recentre;
    private static boolean vise;

    private CarPlayVue() {}

    static EntityVehicleF_Physics voiture() {
        return voiture;
    }

    static APart siege() {
        return siege;
    }

    public static void init() {
        CarPlay.cap = () -> voiture == null ? null : (double) -voiture.orientation.angles.y;
        ClientBt.distance = CarPlayVue::distance;
        CarPlay.finImage = Tableau::images;
    }

    public static void oublie() {
        voiture = null;
        siege = null;
        quittee = null;
        vise = false;
        CarPlay.monte(null);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        APart p = WrapperPlayer.getWrapperFor(mc.player).getEntityRiding() instanceof APart a && a.vehicleOn != null && a.vehicleOn.isValid ? a : null;
        EntityVehicleF_Physics v = p == null ? null : p.vehicleOn;
        if (v != voiture) {
            if (v == null) {
                quittee = id(voiture);
                dehors = 0;
            }
            Habitacle h = v == null ? null : Habitacle.de(v);
            CarPlay.monte(h == null || h.ecran == null ? null : decris(v, h.ecran.forme()));
        }
        voiture = v;
        siege = p;
        if (v != null) quittee = null;
        // cinq secondes dehors : le téléphone reprend le son
        if (quittee != null && ++dehors > 100) {
            CarPlay.quitte(quittee);
            quittee = null;
        }
        if (recentre > 0 && siege != null) {
            recentre--;
            siege.riderRelativeOrientation.angles.set(siege.riderRelativeOrientation.angles.x * .6, siege.riderRelativeOrientation.angles.y * .6, 0);
        }
        vise = false;
        Habitacle h = v == null ? null : Habitacle.de(v);
        if (h != null && h.grand != null) Clip.clips(id(v));
        if (v == null || mc.screen != null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        vise = h != null && (vise(h.ecran, v, mc) || vise(h.grand, v, mc));
        if (vise) PointsClient.efface();
    }

    private static boolean vise(Habitacle.Ecran e, EntityVehicleF_Physics v, Minecraft mc) {
        return e != null && Habitacle.vise(e, Habitacle.Pose.de(v, 1), mc.player.getEyePosition(), mc.player.getLookAngle()) != null;
    }

    private static double distance(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (!id.startsWith("mts:") || mc.level == null) return Double.NaN;
        if (voiture != null && id.equals(id(voiture))) return 0;
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(mc.level)) if (id.equals(id(v))) return MtsBridge.position(v).distanceTo(mc.player.position());
        return Double.NaN;
    }

    private static String id(EntityVehicleF_Physics v) {
        return "mts:" + v.uniqueUUID;
    }

    private static CarPlay.Voiture decris(EntityVehicleF_Physics v, float forme) {
        String id = id(v), nom = MtsBridge.modelName(v);
        return new CarPlay.Voiture() {
            @Override public String id() { return id; }
            @Override public String nom() { return nom; }
            @Override public double kmh() { return MtsBridge.speedKmh(v); }
            @Override public double plein() { return MtsBridge.fuelCapacity(v) <= 0 ? -1 : MtsBridge.fuelLevel(v) / MtsBridge.fuelCapacity(v); }
            @Override public float forme() { return forme; }
            @Override public java.util.List<java.util.List<String>> trajet() { return BordClient.lignes(); }
            @Override public boolean conduit() { return siege instanceof minecrafttransportsimulator.entities.instances.PartSeat s && s.placementDefinition.isController; }
            @Override public void trajetZero() { BordClient.zero(); }
        };
    }

    public static String texte() {
        return !vise ? null : CarPlay.relie() ? "Utiliser CarPlay" : CarPlay.autre(id(voiture)) != null ? "CarPlay d'un autre joueur" : "Allumer CarPlay";
    }

    /** Clic du joueur, avant que MTS le lise. Vrai : il était pour l'écran. */
    public static boolean clic() {
        Minecraft mc = Minecraft.getInstance();
        if (!vise || mc.screen != null) return false;
        mc.setScreen(new CarPlayScreen(() -> recentre = 8));
        return true;
    }

    // ---------------------------------------------------------------- dessin

    public static void dessine(WorldRenderContext c) {
        if (Champ.ombre() || c.consumers() == null || c.world() == null) return;
        Vec3 cam = c.camera().getPosition();
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(c.world())) {
            if (MtsBridge.position(v).distanceToSqr(cam) > 40 * 40) continue;
            Habitacle h = Habitacle.de(v);
            if (h == null || h.ecran == null || !Tableau.visible(v)) continue;
            Habitacle.Pose p = Habitacle.Pose.de(v, c.tickDelta());
            if (h.grand != null) grand(c, v, h, p, cam);
            Vec3[] q = coins(h.ecran, p, cam);
            Vec3 n = normale(q);
            if (n.dot(q[0]) > 0 && !h.ecran.pose() || !Champ.voit(new AABB(q[0].add(cam), q[2].add(cam)).inflate(.2))) continue;
            PoseStack.Pose m = c.matrixStack().last();
            if (h.ecran.pose()) coque(c, m, q, n, LevelRenderer.getLightColor(c.world(), BlockPos.containing(q[0].add(cam))));
            if (n.dot(q[0]) > 0) continue;
            boolean mien = v == voiture && CarPlay.voiture() != null;
            ResourceLocation autre = mien && CarPlay.relie() ? null : CarPlay.autre(id(v));
            if (mien && autre == null) {
                CarPlay.visible();
                quad(c.consumers().getBuffer(RenderType.entityCutoutNoCull(CarPlay.TEX)), m, q, n, 0xFFFFFFFF, PLEIN);
            } else if (autre != null) quad(c.consumers().getBuffer(RenderType.entityCutoutNoCull(autre)), m, q, n, 0xFFFFFFFF, PLEIN);
            else quad(c.consumers().getBuffer(RenderType.entitySolid(BLANC)), m, q, n, 0xFF08090B, LevelRenderer.getLightColor(c.world(), BlockPos.containing(q[0].add(cam))));
            if (mien && vise) cadre(c, q);
        }
    }

    static Vec3[] coins(Habitacle.Ecran e, Habitacle.Pose p, Vec3 cam) {
        Vec3[] q = new Vec3[4];
        for (int i = 0; i < 4; i++) q[i] = p.monde(e.coins()[i]).subtract(cam);
        return q;
    }

    static Vec3 normale(Vec3[] q) {
        return q[3].subtract(q[0]).cross(q[1].subtract(q[0])).normalize();
    }

    /** Écran des places arrière : le clip du morceau en cours, sinon la même image que le tableau de bord. */
    private static void grand(WorldRenderContext c, EntityVehicleF_Physics v, Habitacle h, Habitacle.Pose p, Vec3 cam) {
        Vec3[] q = coins(h.grand, p, cam), f = coins(h.fond, p, cam);
        Vec3 n = normale(q);
        if (n.dot(q[0]) > 0 || !Champ.voit(new AABB(f[0].add(cam), f[2].add(cam)).inflate(.2))) return;
        PoseStack.Pose m = c.matrixStack().last();
        String id = id(v);
        boolean mien = v == voiture && CarPlay.voiture() != null && CarPlay.relie();
        Clip.Image clip = Clip.de(id);
        ResourceLocation tex = clip != null ? clip.tex() : mien ? CarPlay.TEX : CarPlay.autre(id);
        quad(c.consumers().getBuffer(RenderType.entitySolid(BLANC)), m, f, n, 0xFF050506, LevelRenderer.getLightColor(c.world(), BlockPos.containing(q[0].add(cam))));
        if (tex == null && v == voiture && CarPlay.voiture() != null) tex = CarPlay.TEX; // « Connecter mon iPhone »
        if (tex != null) {
            if (tex == CarPlay.TEX) CarPlay.visible();
            float forme = clip != null ? clip.forme() : CarPlay.TEX == tex ? CarPlay.forme() : h.ecran.forme(), k = Math.min(1, forme / h.grand.forme()), l = Math.min(1, h.grand.forme() / forme);
            Vec3 o = q[0].add(q[2]).scale(.5), x = q[1].subtract(q[0]).scale(k / 2), y = q[0].subtract(q[3]).scale(l / 2);
            Vec3[] i = {o.subtract(x).add(y), o.add(x).add(y), o.add(x).subtract(y), o.subtract(x).subtract(y)};
            quad(c.consumers().getBuffer(RenderType.entityCutoutNoCull(tex)), m, i, n, 0xFFFFFFFF, PLEIN, clip != null);
        }
        if (v == voiture && vise) cadre(c, q);
    }

    static void quad(VertexConsumer b, PoseStack.Pose m, Vec3[] q, Vec3 n, int rgb, int lum) {
        quad(b, m, q, n, rgb, lum, false);
    }

    /** Coins dans l'ordre de {@link Habitacle.Ecran} ; image de rendu : première ligne en bas ; {@code droite} : première ligne en haut. */
    private static void quad(VertexConsumer b, PoseStack.Pose m, Vec3[] q, Vec3 n, int rgb, int lum, boolean droite) {
        for (int i = 3; i >= 0; i--) sommet(b, m, q[i], n, i == 1 || i == 2 ? 1 : 0, i < 2 != droite ? 1 : 0, rgb, lum);
    }

    /** Face visible des deux côtés : l'ordre des coins ne compte pas. */
    static void face(VertexConsumer b, PoseStack.Pose m, Vec3[] q, Vec3 n, int rgb, int lum) {
        for (int i = 0; i < 4; i++) sommet(b, m, q[i], n, 0, 0, rgb, lum);
        for (int i = 3; i >= 0; i--) sommet(b, m, q[i], n, 0, 0, rgb, lum);
    }

    static void sommet(VertexConsumer b, PoseStack.Pose m, Vec3 p, Vec3 n, float u, float v, int rgb, int lum) {
        b.vertex(m.pose(), (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(lum).normal(m.normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
    }

    /** Coque de la tablette ajoutée : un bord et un dos sombres. */
    static void coque(WorldRenderContext c, PoseStack.Pose m, Vec3[] q, Vec3 n, int lum) {
        VertexConsumer b = c.consumers().getBuffer(RenderType.entitySolid(BLANC));
        Vec3 u = q[1].subtract(q[0]).normalize().scale(.009), w = q[0].subtract(q[3]).normalize().scale(.009);
        Vec3[] a = {q[0].subtract(u).add(w), q[1].add(u).add(w), q[2].add(u).subtract(w), q[3].subtract(u).subtract(w)}, d = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            a[i] = a[i].subtract(n.scale(.002));
            d[i] = a[i].subtract(n.scale(.013));
        }
        quad(b, m, a, n, 0xFF17181C, lum);
        quad(b, m, new Vec3[]{d[1], d[0], d[3], d[2]}, n.scale(-1), 0xFF101114, lum);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            Vec3 bord = a[i].add(a[j]).scale(.5).subtract(a[0].add(a[2]).scale(.5)).normalize();
            quad(b, m, new Vec3[]{d[i], d[j], a[j], a[i]}, bord, 0xFF24262C, lum);
        }
    }

    private static void cadre(WorldRenderContext c, Vec3[] q) {
        VertexConsumer b = c.consumers().getBuffer(PointsClient.lignes());
        PoseStack.Pose m = c.matrixStack().last();
        for (int i = 0; i < 4; i++) {
            Vec3 a = q[i], d = q[(i + 1) % 4], n = d.subtract(a).normalize();
            for (Vec3 p : new Vec3[]{a, d}) b.vertex(m.pose(), (float) p.x, (float) p.y, (float) p.z).color(.93f, .73f, .38f, .9f).normal(m.normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
        }
    }
}
