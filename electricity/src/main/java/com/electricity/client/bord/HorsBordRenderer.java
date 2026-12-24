package com.electricity.client.bord;

import com.electricity.bord.HorsBordBlock;
import com.electricity.bord.HorsBordEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** Hors-bord : la tête pivote avec le volant, l'hélice tourne avec le moteur. */
final class HorsBordRenderer implements BlockEntityRenderer<HorsBordEntity> {
    @Override
    public void render(HorsBordEntity be, float partial, PoseStack m, MultiBufferSource b, int light, int overlay) {
        BordClient.Etat e = BordClient.etat(be);
        BordClient.Etage x = e == null ? null : e.moteur(be.getBlockPos());
        long t = System.nanoTime();
        float dt = be.vu == 0 ? 0 : Math.min(0.1F, (t - be.vu) / 1e9F), regime = x == null ? 0 : x.regime();
        if (dt > 0.0005F || be.vu == 0) {
            be.vu = t;
            be.visible += (regime - be.visible) * (1 - (float) Math.exp(-dt * 5));
            be.braque = e == null ? 0 : e.barreVue * (float) HorsBordEntity.BRAQUAGE;
            // Au-delà, l'hélice paraîtrait immobile ou tourner à l'envers.
            be.tour = (be.tour + dt * 1150 * Math.signum(be.visible) * (float) Math.sqrt(Math.abs(be.visible))) % 360;
        }
        Dessin.oriente(m, be.getBlockState().getValue(HorsBordBlock.FACING));
        dessine(m, b, light, be.braque, be.tour);
        m.popPose();
    }

    static void dessine(PoseStack m, MultiBufferSource b, int light, float braque, float tour) {
        Dessin.piece(m, b, "outboard_motor", "outboard_motor", light);
        m.pushPose();
        Dessin.pivote(m, 8, 0, 12, Axis.YP.rotationDegrees(braque));
        Dessin.piece(m, b, "outboard_motor_tete", "outboard_motor", light);
        Dessin.pivote(m, 8, -11.2, 3.2, Axis.ZP.rotationDegrees(tour));
        Dessin.piece(m, b, "outboard_motor_helice", "outboard_motor", light);
        m.popPose();
    }

    @Override public boolean shouldRenderOffScreen(HorsBordEntity be) { return true; }
    @Override public int getViewDistance() { return 128; }
}
