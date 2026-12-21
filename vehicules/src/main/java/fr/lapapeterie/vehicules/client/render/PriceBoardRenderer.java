package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.block.FacingEntityBlock;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Totem de prix de la taille choisie ({@link TotemArt}), avec sur sa face avant (et arrière en
 * double face) l'enseigne et une ligne par carburant, mise à jour en direct.
 */
public class PriceBoardRenderer implements BlockEntityRenderer<PriceBoardBlockEntity> {
    private final Font font;

    public PriceBoardRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(PriceBoardBlockEntity totem, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = totem.getBlockState().getValue(FacingEntityBlock.FACING);
        int w = totem.getWidth();
        int h = totem.getHeight();
        int accent = totem.getAccentColor();
        String name = totem.getStationName();
        List<TotemArt.Row> rows = totem.getDisplay().stream()
                .map(d -> new TotemArt.Row(ledPrice(d.price()), d.name())).toList();
        PoseCanvas front = new PoseCanvas(pose, buffers, font, lightAt(totem, facing, h, light));
        PoseCanvas back = new PoseCanvas(pose, buffers, font, lightAt(totem, facing.getOpposite(), h, light));

        pose.pushPose();
        RenderUtil.faceFront(pose, facing);
        TotemArt.body(front, w, h, accent);
        TotemArt.face(front, w, h, accent, name, rows);
        float cx = (w - 1) / 2.0F;
        pose.translate(cx, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-cx, 0, 0);
        // Simple face : au dos, seulement l'enseigne
        TotemArt.face(back, w, h, accent, name, totem.isDoubleSided() ? rows : List.of());
        pose.popPose();
    }

    /** Lumière devant une face (le totem lui-même est plein, donc sombre à l'intérieur). */
    private static int lightAt(PriceBoardBlockEntity totem, Direction side, int h, int fallback) {
        Level level = totem.getLevel();
        if (level == null) {
            return fallback;
        }
        BlockPos pos = totem.getBlockPos().relative(side).above(Math.min(h - 1, 2));
        return LevelRenderer.getLightColor(level, pos);
    }
    /** « 1.820 » : affichage à 3 décimales comme sur les vrais totems. */
    static String ledPrice(long cents) {
        return (cents / 100) + "." + String.format("%02d", cents % 100) + "0";
    }

    @Override
    public boolean shouldRenderOffScreen(PriceBoardBlockEntity totem) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
