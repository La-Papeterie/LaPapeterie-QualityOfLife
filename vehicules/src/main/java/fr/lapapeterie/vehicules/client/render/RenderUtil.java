package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;

/** Petits outils de dessin pour les afficheurs (rectangles colorés, boîtes, texte lumineux). */
public final class RenderUtil {
    public static final int FULL_BRIGHT = 0xF000F0;

    private RenderUtil() {}

    /**
     * Oriente le repère : origine au centre du bas du bloc, axe X vers la droite de celui
     * qui regarde la face avant, Y vers le haut, Z vers l'observateur.
     */
    public static void faceFront(PoseStack pose, Direction facing) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.mulPose(Axis.YP.rotationDegrees(180));
    }

    /** Rectangle plein dans le plan XY (z constant), visible des deux côtés. */
    public static void rect(PoseStack pose, MultiBufferSource buffers, float x1, float y1, float x2, float y2, float z, int argb, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        int a = argb >>> 24;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
    }

    /** Boîte pleine (6 faces) avec un léger ombrage pour donner du relief. */
    public static void box(PoseStack pose, MultiBufferSource buffers, float x1, float y1, float z1, float x2, float y2, float z2, int argb, int light) {
        int side = shade(argb, 0.8F);
        int top = shade(argb, 1.0F);
        int bottom = shade(argb, 0.55F);
        rect(pose, buffers, x1, y1, x2, y2, z2, argb, light); // avant
        rect(pose, buffers, x1, y1, x2, y2, z1, shade(argb, 0.7F), light); // arrière
        // côtés gauche / droit
        pose.pushPose();
        pose.translate(x1, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        rect(pose, buffers, -z2, y1, -z1, y2, 0, side, light);
        pose.popPose();
        pose.pushPose();
        pose.translate(x2, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        rect(pose, buffers, -z2, y1, -z1, y2, 0, side, light);
        pose.popPose();
        // dessus / dessous
        pose.pushPose();
        pose.translate(0, y2, 0);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        rect(pose, buffers, x1, z1, x2, z2, 0, top, light);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, y1, 0);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        rect(pose, buffers, x1, z1, x2, z2, 0, bottom, light);
        pose.popPose();
    }

    public static int shade(int argb, float factor) {
        int a = argb >>> 24;
        int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((argb & 0xFF) * factor));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Texte dans le plan avant (z), ancré en haut à gauche (x, y en blocs), hauteur de ligne {@code size} blocs.
     * @param align 0 = gauche, 1 = centré, 2 = droite
     */
    public static void text(PoseStack pose, MultiBufferSource buffers, Font font, String text, float x, float y, float z,
                            float size, int rgb, int align, int light) {
        float scale = size / 9.0F;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, -scale, scale);
        float width = font.width(text);
        float dx = align == 1 ? -width / 2 : align == 2 ? -width : 0;
        font.drawInBatch(text, dx, 0, 0xFF000000 | rgb, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
