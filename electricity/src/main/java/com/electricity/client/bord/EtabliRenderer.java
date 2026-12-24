package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.EtabliEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** Le moteur sur son berceau. Pendant le montage, ses pièces descendent l'une après l'autre et le bras de l'établi les suit. */
final class EtabliRenderer implements BlockEntityRenderer<EtabliEntity> {
    @Override
    public void render(EtabliEntity be, float partial, PoseStack m, MultiBufferSource b, int light, int overlay) {
        if (be.getLevel() == null) return;
        int haut = net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());
        float t = Math.max(0, Math.min(1, (be.getLevel().getGameTime() - be.debut + partial) / EtabliEntity.MONTAGE));
        boolean monte = !be.moteur.isEmpty() && t < 1;
        Dessin.oriente(m, be.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        m.pushPose();
        Dessin.pivote(m, 2.2, 14, 12.6, Axis.YP.rotationDegrees(monte ? 38 + 14 * (float) Math.sin(t * 22) : 0));
        Dessin.piece(m, b, "motor_bench_bras", "motor_bench", haut);
        m.popPose();
        if (!be.moteur.isEmpty()) {
            boolean arbre = be.moteur.is(ElectricityMod.ARBRE.asItem());
            m.translate(0.5, arbre ? 0.92 : 1.36, 0.46);
            m.scale(0.6F, 0.6F, 0.6F);
            m.mulPose(Axis.YP.rotationDegrees(arbre ? 90 : 0));
            m.translate(-0.5, 0, -0.5);
            if (arbre) {
                tombe(m, t, 0.0F);
                Dessin.piece(m, b, "shaft_motor", "shaft_motor", haut);
                m.popPose();
            } else {
                tombe(m, t, 0.0F);
                Dessin.piece(m, b, "outboard_motor", "outboard_motor", haut);
                m.popPose();
                tombe(m, t, 0.3F);
                Dessin.piece(m, b, "outboard_motor_tete", "outboard_motor", haut);
                m.popPose();
                tombe(m, t, 0.6F);
                Dessin.pivote(m, 8, -11.2, 3.2, Axis.ZP.rotationDegrees(monte ? (1 - t) * 1400 : 0));
                Dessin.piece(m, b, "outboard_motor_helice", "outboard_motor", haut);
                m.popPose();
            }
        }
        m.popPose();
    }

    /** Pièce qui arrive par le haut entre {@code d} et {@code d + 0,35} du montage. */
    private static void tombe(PoseStack m, float t, float d) {
        float x = Math.max(0, Math.min(1, (t - d) / 0.35F)), r = 1 - x;
        m.pushPose();
        m.translate(0, 0.9F * r * r * r, 0);
        float s = Math.max(0.001F, Math.min(1, x * 4));
        m.translate(0.5, 0.3, 0.5);
        m.scale(s, s, s);
        m.translate(-0.5, -0.3, -0.5);
    }
}
