package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

/** Bouche ouverte quand le joueur parle dans Simple Voice Chat (voir {@link MouthState}) : une ellipse sombre posée sur le visage. */
public class MouthLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public MouthLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        float open = MouthState.open(p.getUUID());
        if (open < 0.03f || p.isInvisible() || (!getParentModel().head.visible && !getParentModel().head.skipDraw)) return;
        CharacterData d = CharacterStore.of(p);
        if (d == null || d.headMode != 1) return;

        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        // mêmes repères que FaceHD : face avant de 8 unités = 32 px HD
        float cy = -8 + Math.min(7.6f, 5.5f + 0.5f * d.mouthY) * 1f + 0.15f, hw = 1.0f, hh = 0.15f + 0.55f * open;
        float z = -4.02f;
        int rows = 6;
        for (int i = 0; i < rows; i++) {
            float y0 = cy - hh + 2 * hh * i / rows, y1 = cy - hh + 2 * hh * (i + 1) / rows;
            float t = (y0 + y1) / 2 - cy;
            float w = hw * (float) Math.sqrt(Math.max(0, 1 - t * t / (hh * hh)));
            int a = 235;
            quad(vc, m, -w / 16f, y0 / 16f, w / 16f, y1 / 16f, z / 16f, 0x30, 0x10, 0x12, a, light);
        }
        ps.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int r, int g, int b, int a, int light) {
        vc.vertex(m, x0, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y0, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x0, y0, z).color(r, g, b, a).uv2(light).endVertex();
    }
}
