package com.electricity.client;

import com.electricity.client.model.Models;
import com.electricity.eau.CompteurEauBlock;
import com.electricity.eau.CompteurEauEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.qualityoflife.client.Champ;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

/** Compteur d'eau : corps, manette de la vanne (en travers quand il est fermé) et chiffres du cadran. */
public final class EauRenderer implements BlockEntityRenderer<CompteurEauEntity> {
    @Override
    public void render(CompteurEauEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        Direction f = be.getBlockState().getValue(CompteurEauBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        // Modèle : l'eau va du nord au sud, cadran vers le haut. Vertical : cadran tourné vers celui qui l'a posé.
        if (f.getAxis().isVertical()) {
            pose.mulPose(Axis.YP.rotationDegrees(-be.cadran.toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            if (f == Direction.UP) pose.mulPose(Axis.YP.rotationDegrees(180));
        } else pose.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
        pose.translate(-0.5, -0.5, -0.5);
        VertexConsumer v = buffers.getBuffer(RenderType.cutoutMipped());
        quads(pose, v, "water_meter", light);
        pose.pushPose();
        pose.translate(0.5, 0, 12.6 / 16);
        if (!be.getBlockState().getValue(CompteurEauBlock.OPEN)) pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.translate(-0.5, 0, -12.6 / 16);
        quads(pose, v, "water_meter_manette", light);
        pose.popPose();
        if (!Champ.ombre() && be.getBlockPos().distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 64) chiffres(be, pose, buffers, light, f);
        pose.popPose();
    }

    /** Mètres cubes, puis les litres après la virgule. Toujours à l'endroit, même sur un compteur montant (le modèle y est retourné). */
    private static void chiffres(CompteurEauEntity be, PoseStack pose, MultiBufferSource buffers, int light, Direction f) {
        Font font = Minecraft.getInstance().font;
        String s = String.format("%05d,%03d", (long) (be.litres / 1000) % 100000, (long) be.litres % 1000);
        float k = 4 / 16F / font.width(s);
        pose.pushPose();
        pose.translate(0.5, 11.44 / 16, 7.18 / 16);
        if (f == Direction.UP) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(k, k, k);
        font.drawInBatch(s, -font.width(s) / 2F, -4, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    private static void quads(PoseStack pose, VertexConsumer v, String mesh, int light) {
        for (BakedQuad q : Models.quads(mesh, "water_meter")) v.putBulkData(pose.last(), q, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }

    @Override public int getViewDistance() { return 64; }
}
