package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.block.RadarBlock;
import fr.lapapeterie.vehicules.block.FacingEntityBlock;
import fr.lapapeterie.vehicules.block.PedagoRadarBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Affichage de la vitesse sur le radar pédagogique ({@link PedagoArt}). */
public class PedagoRenderer implements BlockEntityRenderer<PedagoRadarBlockEntity> {
    private final Font font;

    public PedagoRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(PedagoRadarBlockEntity radar, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        RenderUtil.faceFront(pose, radar.getBlockState().getValue(FacingEntityBlock.FACING));
        pose.mulPose(Axis.YP.rotationDegrees(-RadarBlock.angleOffset(radar.getBlockState())));
        PedagoArt.draw(new PoseCanvas(pose, buffers, font, light), 0.14F, radar.getSpeed(), radar.getLimit());
        pose.popPose();
    }
}
