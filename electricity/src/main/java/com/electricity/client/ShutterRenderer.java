package com.electricity.client;

import com.electricity.block.DeviceBlock;
import com.electricity.block.ShutterBlockEntity;
import com.electricity.client.model.Models;
import com.electricity.maison.Course;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.qualityoflife.client.Champ;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Volet roulant : coffre, coulisses aux deux bouts de la rangée, et les lames qui sortent du coffre une à une. */
public final class ShutterRenderer implements BlockEntityRenderer<ShutterBlockEntity> {
    private static final String TEXTURE = "roller_shutter";
    /** Hauteur d'une lame et de la lame finale, joint compris. */
    private static final float LAME = 1F / 16, FINALE = 1.6F / 16;

    @Override
    public void render(ShutterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockPos pos = be.getBlockPos();
        // L'ombre des shaders a besoin du volet même hors de l'image : sans elle, le soleil le traverserait.
        if (!Champ.ombre() && !Champ.voit(new AABB(pos).expandTowards(0, 1 - be.rows, 0))) return;
        Direction f = be.getBlockState().getValue(DeviceBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - f.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        VertexConsumer v = buffers.getBuffer(RenderType.cutoutMipped());
        // Fermée, une case ne laisse plus entrer la lumière : on prend celle de la case devant.
        int[] lights = new int[be.rows];
        for (int i = 0; i < be.rows; i++) lights[i] = LevelRenderer.getLightColor(level, pos.below(i).relative(f));
        put(pose, v, "roller_shutter", 0, lights[0]);
        // Modèle face au nord : sa droite (x grand) est à l'est, donc du côté horaire.
        boolean left = be.beside(f.getCounterClockWise(), 1) == null, right = be.beside(f.getClockWise(), 1) == null;
        for (int i = 0; i < be.rows; i++) {
            if (left) put(pose, v, "roller_shutter_gauche", -i, lights[i]);
            if (right) put(pose, v, "roller_shutter_droite", -i, lights[i]);
        }
        float bottom = Course.COFFRE - Course.sortie(be.open(partial), be.rows);
        put(pose, v, "roller_shutter_finale", bottom, at(lights, bottom));
        for (float y = bottom + FINALE; y < Course.COFFRE; y += LAME) put(pose, v, "roller_shutter_lame", y, at(lights, y));
        pose.popPose();
    }

    private static int at(int[] lights, float y) { return lights[Math.max(0, Math.min(lights.length - 1, -(int) Math.floor(y)))]; }

    private static void put(PoseStack pose, VertexConsumer v, String mesh, float y, int light) {
        pose.pushPose();
        pose.translate(0, y, 0);
        for (BakedQuad q : Models.quads(mesh, TEXTURE)) v.putBulkData(pose.last(), q, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override public boolean shouldRenderOffScreen(ShutterBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 128; }
}
