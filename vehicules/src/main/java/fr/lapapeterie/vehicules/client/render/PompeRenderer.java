package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.block.FacingEntityBlock;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

import java.util.Locale;

/**
 * Écran de la pompe : prix au litre, montant et litres qui défilent pendant le plein,
 * et la liste des prix de la station en dessous.
 */
public class PompeRenderer implements BlockEntityRenderer<PompeBlockEntity> {
    private final Font font;

    public PompeRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(PompeBlockEntity pump, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = pump.getBlockState().getValue(FacingEntityBlock.FACING);
        PistoletRendu.dessine(pump, partialTick, pose, buffers, light);
        pose.pushPose();
        RenderUtil.faceFront(pose, facing);
        boolean blink = pump.getLevel() == null || pump.getLevel().getGameTime() / 10 % 2 == 0;
        int color = pump.getStationColor() == 0 ? PumpArt.DEFAULT_COLOR : pump.getStationColor();
        pose.pushPose(); // carrosserie à la couleur de la station
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        pose.translate(-0.5, 0, -0.5);
        fr.lapapeterie.mobilier.client.Remplace.piece("lapapeterie_vehicules", "pompe_a_essence", "m_corps", pose, buffers, light, color & 0xFFFFFF);
        pose.popPose();
        PumpArt.draw(new PoseCanvas(pose, buffers, font, light), 0.252F, new PumpArt.State(pump.getStationName(),
                MoneyFormat.format(pump.getDispAmount()), String.format(Locale.FRANCE, "%.2f", pump.getDispUnits()),
                pump.getDispUnit(), pump.isDispensing(), blink, pump.getDispProduct(), color,
                pump.getDisplay().stream().map(d -> new TotemArt.Row(PriceBoardRenderer.ledPrice(d.price()), d.name())).toList()));
        pose.popPose();
    }

    /** Le pistolet peut être loin de la pompe : il reste dessiné quand elle sort de l'écran. */
    @Override
    public boolean shouldRenderOffScreen(PompeBlockEntity pump) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
