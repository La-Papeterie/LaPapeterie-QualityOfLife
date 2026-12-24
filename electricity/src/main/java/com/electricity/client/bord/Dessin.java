package com.electricity.client.bord;

import com.electricity.client.model.Models;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Pièces mobiles faites dans Blender. */
final class Dessin {
    private Dessin() {}

    /** Place le repère sur le modèle face au nord. À refermer avec popPose. */
    static void oriente(PoseStack m, Direction f) {
        m.pushPose();
        m.translate(0.5, 0, 0.5);
        m.mulPose(Axis.YP.rotationDegrees(180 - f.toYRot()));
        m.translate(-0.5, 0, -0.5);
    }

    static void piece(PoseStack m, MultiBufferSource b, String maille, String texture, int light) { piece(m, b, maille, texture, light, 0xFFFFFF); }

    static void piece(PoseStack m, MultiBufferSource b, String maille, String texture, int light, int couleur) {
        VertexConsumer v = b.getBuffer(RenderType.cutoutMipped());
        float r = (couleur >> 16 & 255) / 255F, g = (couleur >> 8 & 255) / 255F, l = (couleur & 255) / 255F;
        for (BakedQuad q : Models.quads(maille, texture)) v.putBulkData(m.last(), q, r, g, l, light, OverlayTexture.NO_OVERLAY);
    }

    static void voyant(PoseStack m, MultiBufferSource b, String maille, int couleur, int light, boolean on) { piece(m, b, maille, "voyant", on ? LightTexture.FULL_BRIGHT : light, couleur); }

    /** Rotation autour d'un point donné en pixels. */
    static void pivote(PoseStack m, double x, double y, double z, org.joml.Quaternionf q) {
        m.translate(x / 16, y / 16, z / 16);
        m.mulPose(q);
        m.translate(-x / 16, -y / 16, -z / 16);
    }

    static org.joml.Quaternionf autour(Vec3 axe, double degres) { return new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(degres), (float) axe.x, (float) axe.y, (float) axe.z); }
}
