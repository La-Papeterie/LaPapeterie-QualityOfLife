package com.minephone.immo.client;

import com.minephone.immo.PanneauBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Écrit l'annonce sur les deux faces du panneau. */
public class PanneauRenderer implements BlockEntityRenderer<PanneauBlock.Entite> {
    private final Font font;

    public PanneauRenderer(BlockEntityRendererProvider.Context c) {
        font = c.getFont();
    }

    @Override
    public void render(PanneauBlock.Entite e, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (e.titre.isEmpty()) return;
        for (int face = 0; face < 2; face++) {
            pose.pushPose();
            pose.translate(.5, 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(-e.getBlockState().getValue(PanneauBlock.FACING).toYRot() + 180 * face));
            pose.translate(face == 0 ? -1.4 / 16 : 1.4 / 16, 0, .65 / 16);
            ligne(pose, buf, e.titre, 19.2f, .0125f, 0xFFFFFFFF, light);
            ligne(pose, buf, e.prix, 14.7f, .0115f, 0xFF1B2F6B, light);
            ligne(pose, buf, e.nom, e.prix.isEmpty() ? 13.3f : 11.4f, .0085f, 0xFF3A3F4A, light);
            pose.popPose();
        }
    }

    /** Centré à cette hauteur (pixels du bloc), rétréci pour tenir en largeur. */
    private void ligne(PoseStack pose, MultiBufferSource buf, String s, float y, float taille, int couleur, int light) {
        if (s.isEmpty()) return;
        float k = Math.min(taille, .66f / font.width(s));
        pose.pushPose();
        pose.translate(0, y / 16, 0);
        pose.scale(k, -k, k);
        font.drawInBatch(s, -font.width(s) / 2f, -4, couleur, false, pose.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
