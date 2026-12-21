package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;

/** {@link Canvas} dans le monde. */
record PoseCanvas(PoseStack pose, MultiBufferSource buffers, Font font, int light) implements Canvas {
    @Override
    public void rect(float x1, float y1, float x2, float y2, float z, int argb, boolean glow) {
        RenderUtil.rect(pose, buffers, x1, y1, x2, y2, z, argb, glow ? RenderUtil.FULL_BRIGHT : light);
    }

    @Override
    public void box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        RenderUtil.box(pose, buffers, x1, y1, z1, x2, y2, z2, argb, light);
    }

    @Override
    public void text(String text, float x, float y, float z, float size, int rgb, int align) {
        RenderUtil.text(pose, buffers, font, text, x, y, z, size, rgb, align, RenderUtil.FULL_BRIGHT);
    }

    @Override
    public float textWidth(String text) {
        return font.width(text) / 9.0F;
    }
}
