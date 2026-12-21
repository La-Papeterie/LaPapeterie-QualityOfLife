package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;

/** Dessine la tête redimensionnée (voir {@link ClientEvents#headScale}) ; les couches suivantes relisent son échelle. */
public class HeadLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public HeadLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        M m = getParentModel();
        if (!m.head.skipDraw) return;
        float s = ClientEvents.headScale;
        VertexConsumer vc = buffers.getBuffer(m.renderType(getTextureLocation(p)));
        int ov = LivingEntityRenderer.getOverlayCoords(p, 0f);
        for (ModelPart part : new ModelPart[]{m.head, m.hat}) {
            part.xScale = s; part.yScale = s; part.zScale = s;
            if (part == m.hat && !ClientEvents.hatShown) continue;
            boolean was = part.visible;
            part.visible = true;
            part.skipDraw = false;
            part.render(ps, vc, light, ov);
            part.skipDraw = true;
            part.visible = was;
        }
    }
}
