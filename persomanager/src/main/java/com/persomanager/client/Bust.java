package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

import java.util.HashMap;
import java.util.Map;

/**
 * Poitrine à la manière de MCA : un seul volume sur toute la largeur du torse, incliné vers le bas,
 * texturé avec la zone poitrine du skin (UV 18,21). Le skin, le soutien-gorge et les hauts s'y appliquent donc tels quels.
 * La taille agit sur la largeur, la hauteur et la profondeur.
 */
final class Bust {
    private Bust() {}

    private static final Map<Float, ModelPart> CACHE = new HashMap<>();

    private static ModelPart get(float inflate) {
        return CACHE.computeIfAbsent(inflate, f -> {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("b", CubeListBuilder.create().texOffs(18, 21)
                    .addBox(-3f, 0f, -3f, 6, 3, 3, new CubeDeformation(f)), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64).bakeRoot();
        });
    }

    static void render(ModelPart body, float size, float inflate, PoseStack ps, VertexConsumer vc, int light, int overlay) {
        render(body, size, inflate, ps, vc, light, overlay, 1f, 1f, 1f);
    }

    static void render(ModelPart body, float size, float inflate, PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float bl) {
        float s = Math.max(0f, Math.min(1f, size));
        ModelPart root = get(inflate);
        // repère du buste appliqué à part, pose neutre : sinon Smooth Player Animations le redéforme comme une armure
        ps.pushPose();
        body.translateAndRotate(ps);
        root.resetPose();
        ModelPart b = root.getChild("b");
        b.setPos(0f, 2.3f + 0.3f * (1 - s), -1.85f);
        b.xRot = 0.5f + 0.15f * s;
        b.yRot = 0f; b.zRot = 0f;
        b.xScale = 0.95f + 0.32f * s;
        b.yScale = 0.9f + 0.25f * s;
        b.zScale = 0.35f + 0.8f * s;
        root.render(ps, vc, light, overlay, r, g, bl, 1f);
        ps.popPose();
    }
}
