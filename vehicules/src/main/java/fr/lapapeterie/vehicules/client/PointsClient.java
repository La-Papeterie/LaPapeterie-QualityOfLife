package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.lapapeterie.vehicules.mts.Points;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Aide à la visée des véhicules : cadre doré et texte sur le point visé, rien sur les autres. */
public final class PointsClient {
    private static Points.Point vise;

    /** Lignes dessinées par-dessus la carrosserie : la zone cliquable est souvent dedans. */
    private static final class Traits extends RenderType {
        static final RenderType LIGNES = create("lapapeterie_points", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_LINES_SHADER).setLineState(new LineStateShard(java.util.OptionalDouble.of(2))).setLayeringState(VIEW_OFFSET_Z_LAYERING).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Traits() {
            super("", DefaultVertexFormat.POSITION, VertexFormat.Mode.LINES, 0, false, false, () -> {}, () -> {});
        }
    }

    private PointsClient() {}

    static RenderType lignes() {
        return Traits.LIGNES;
    }

    /** L'écran CarPlay est visé : le point derrière lui n'est plus cliquable. */
    static void efface() {
        vise = null;
    }

    /** Une fois par tick : la visée de MTS parcourt toutes les zones de tous les véhicules. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        vise = null;
        if (mc.player == null || mc.level == null || mc.player.isSpectator() || mc.screen != null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        Points.Point p = Points.vise(mc.player);
        if (p != null && (mc.player.isPassenger() || mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK || mc.hitResult.getLocation().distanceTo(mc.player.getEyePosition()) > p.distance())) vise = p;
    }

    /** Texte du viseur, prioritaire sur celui du bloc derrière. */
    public static String texte() {
        return vise == null ? null : vise.texte();
    }

    public static void dessine(WorldRenderContext c) {
        if (vise == null || fr.lapapeterie.qualityoflife.client.Champ.ombre() || c.consumers() == null) return;
        Vec3 cam = c.camera().getPosition();
        // À bord, tout bouge avec le véhicule : on rattrape l'avance de l'image sur le tick.
        Minecraft mc = Minecraft.getInstance();
        Vec3 d = mc.player != null && mc.player.isPassenger() ? mc.player.getPosition(c.tickDelta()).subtract(mc.player.position()) : Vec3.ZERO;
        PoseStack m = c.matrixStack();
        m.pushPose();
        m.translate(d.x - cam.x, d.y - cam.y, d.z - cam.z);
        VertexConsumer v = c.consumers().getBuffer(Traits.LIGNES);
        LevelRenderer.renderLineBox(m, v, vise.boite(), .93f, .73f, .38f, .9f);
        m.popPose();
    }
}
