package com.electricity.client;

import com.electricity.ElectricityMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Dessin lisse des écrans : coins ronds, textes nets à toute échelle, images adoucies. */
public final class Paint {

    private Paint() {}

    /** Pixels réels par unité dessinée. */
    private static float pixels(GuiGraphics g) { return (float) (Math.abs(g.pose().last().pose().m00()) * Minecraft.getInstance().getWindow().getGuiScale()); }

    /** Rectangle aux coins ronds, bord lissé sur un pixel. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        g.flush();
        r = Math.min(r, Math.min(w, h) / 2);
        float soft = 1 / Math.max(0.01F, pixels(g));
        Matrix4f m = g.pose().last().pose();
        int n = 8;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float[][] in = outline(x + soft / 2, y + soft / 2, w - soft, h - soft, Math.max(0, r - soft / 2), n), out = outline(x - soft / 2, y - soft / 2, w + soft, h + soft, r + soft / 2, n);
        int a = color >>> 24, rgb = color & 0xFFFFFF;
        float cx = x + w / 2, cy = y + h / 2;
        for (int i = 0; i < in.length; i++) {
            int j = (i + 1) % in.length;
            put(b, m, cx, cy, rgb, a);
            put(b, m, in[j][0], in[j][1], rgb, a);
            put(b, m, in[i][0], in[i][1], rgb, a);
            put(b, m, in[i][0], in[i][1], rgb, a);
            put(b, m, in[j][0], in[j][1], rgb, a);
            put(b, m, out[j][0], out[j][1], rgb, 0);
            put(b, m, in[i][0], in[i][1], rgb, a);
            put(b, m, out[j][0], out[j][1], rgb, 0);
            put(b, m, out[i][0], out[i][1], rgb, 0);
        }
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    private static float[][] outline(float x, float y, float w, float h, float r, int n) {
        float[][] out = new float[4 * (n + 1)][];
        float[][] c = {{x + w - r, y + h - r, 0}, {x + r, y + h - r, 90}, {x + r, y + r, 180}, {x + w - r, y + r, 270}};
        for (int k = 0, i = 0; k < 4; k++) for (int j = 0; j <= n; j++, i++) {
            double t = Math.toRadians(c[k][2] + 90.0 * j / n);
            out[i] = new float[]{c[k][0] + r * (float) Math.cos(t), c[k][1] + r * (float) Math.sin(t)};
        }
        return out;
    }

    private static void put(BufferBuilder b, Matrix4f m, float x, float y, int rgb, int a) { b.vertex(m, x, y, 0).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a).endVertex(); }

    /** Bande horizontale en dégradé, coins droits. */
    public static void gradient(GuiGraphics g, float x, float y, float w, float h, int... colors) {
        g.flush();
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int n = colors.length - 1;
        for (int i = 0; i < n; i++) {
            float x0 = x + w * i / n, x1 = x + w * (i + 1) / n;
            put(b, m, x0, y, colors[i], 255);
            put(b, m, x0, y + h, colors[i], 255);
            put(b, m, x1, y + h, colors[i + 1], 255);
            put(b, m, x1, y, colors[i + 1], 255);
        }
        BufferUploader.drawWithShader(b.end());
    }

    /** Une police par finesse (1 à 8 pixels par unité) : chaque lettre tombe pile sur les pixels de l'écran. */
    private static float fineness(float px) { return Math.max(1, Math.min(8, px <= 4 ? Math.round(px * 4) / 4F : Math.round(px * 2) / 2F)); }

    private static Component styled(String s, float fine) { return Component.literal(s).setStyle(Style.EMPTY.withFont(ElectricityMod.id("ui" + Math.round(fine * 100)))); }

    public static float width(String s, float size) { return Minecraft.getInstance().font.width(styled(s, 4)) * size; }

    /** Texte ; align : 0 à gauche, 1 centré, 2 à droite. size 1 = 9 unités de haut. */
    public static void text(GuiGraphics g, String s, float x, float y, float size, int color, int align) {
        // Espace fine insécable des nombres français : absente de la police.
        s = s.replace('\u202f', '\u00a0');
        float px = pixels(g), fine = fineness(px * size), k = fine / px;
        Component c = styled(s, fine);
        float w = Minecraft.getInstance().font.width(c) * k;
        Matrix4f m = g.pose().last().pose();
        float gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float left = x - w * align / 2, up = y + 4.5F * (size - k);
        left += (Math.round((m.m30() + left * m.m00()) * gui) / gui - (m.m30() + left * m.m00())) / m.m00();
        up += (Math.round((m.m31() + up * m.m11()) * gui) / gui - (m.m31() + up * m.m11())) / m.m11();
        g.pose().pushPose();
        g.pose().translate(left, up, 0);
        g.pose().scale(k, k, 1);
        g.drawString(Minecraft.getInstance().font, c, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Texte réduit s'il dépasse la largeur donnée. */
    public static void fit(GuiGraphics g, String s, float x, float y, float size, float max, int color, int align) {
        float w = width(s, size);
        float k = w > max ? Math.max(0.6F, max / w) : 1;
        while (s.length() > 2 && width(s, size * k) > max) s = s.substring(0, s.length() - 2) + "…";
        text(g, s, x, y + 4.5F * size * (1 - k), size * k, color, align);
    }

    /** Image de textures/gui, lissée. */
    public static void image(GuiGraphics g, String name, float x, float y, float w, float h, int tint) {
        ResourceLocation id = ElectricityMod.id("textures/gui/" + name + ".png");
        AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(id);
        t.setFilter(true, false);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, (tint >>> 24) / 255F);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(w / 256, h / 256, 1);
        g.blit(id, 0, 0, 0, 0, 256, 256, 256, 256);
        g.pose().popPose();
        g.setColor(1, 1, 1, 1);
    }
}
