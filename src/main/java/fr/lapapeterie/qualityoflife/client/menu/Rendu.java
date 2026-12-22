package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.lapapeterie.qualityoflife.client.menu.ui.Atlas;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.io.IOException;

/** Envoie la {@link Toile} à la carte graphique, sur les vrais pixels de l'écran. */
public final class Rendu {
    private Rendu() {}

    static ShaderInstance nuanceur;
    private static Toile toile;
    private static DynamicTexture planche;

    public static Toile toile() throws IOException {
        if (toile == null) {
            toile = new Toile(Rendu.class::getResourceAsStream);
            toile.secours = new Secours();
        }
        return toile;
    }

    public static void envoie(GuiGraphics g, Toile t) {
        g.flush();
        charge(t.atlas);
        float k = (float) (1 / Minecraft.getInstance().getWindow().getGuiScale());
        Matrix4f m = new Matrix4f(g.pose().last().pose()).scale(k, k, 1);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(nuanceur != null ? () -> nuanceur : GameRenderer::getPositionTexColorShader);
        try {
            for (Toile.Lot l : t.lots) {
                if (l.image == null) RenderSystem.setShaderTexture(0, planche.getId());
                else if (l.image instanceof Integer id) RenderSystem.setShaderTexture(0, id);
                else {
                    RenderSystem.setShaderTexture(0, (ResourceLocation) l.image);
                }
                RenderSystem.setShaderColor(1, 1, 1, l.opaque ? 2 : 1);
                BufferBuilder b = Tesselator.getInstance().getBuilder();
                b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int q = l.debut; q < l.fin; q++) {
                    int i = q * 8, c = q * 4;
                    float[] v = t.v;
                    coin(b, m, v[i], v[i + 1], v[i + 4], v[i + 5], t.c[c]);
                    coin(b, m, v[i], v[i + 3], v[i + 4], v[i + 7], t.c[c + 1]);
                    coin(b, m, v[i + 2], v[i + 3], v[i + 6], v[i + 7], t.c[c + 2]);
                    coin(b, m, v[i + 2], v[i + 1], v[i + 6], v[i + 5], t.c[c + 3]);
                }
                BufferUploader.drawWithShader(b.end());
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
        if (!t.apres.isEmpty()) {
            Secours.g = g;
            for (Runnable r : t.apres) r.run();
            Secours.g = null;
        }
    }

    private static void coin(BufferBuilder b, Matrix4f m, float x, float y, float u, float v, int c) {
        b.vertex(m, x, y, 0).uv(u, v).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).endVertex();
    }

    /** Ne renvoie que les lignes de la planche qui ont changé. */
    private static void charge(Atlas a) {
        if (planche == null) {
            planche = new DynamicTexture(Atlas.T, Atlas.T, false);
            planche.setFilter(false, false);
            a.haut = 0;
            a.bas = Atlas.T;
        }
        int haut = Math.max(0, a.haut), bas = Math.min(Atlas.T, a.bas);
        if (bas <= haut) return;
        NativeImage n = planche.getPixels();
        for (int y = haut; y < bas; y++) for (int x = 0; x < Atlas.T; x++) n.setPixelRGBA(x, y, a.a[y * Atlas.T + x] << 24 | 0xFFFFFF);
        planche.bind();
        n.upload(0, 0, haut, 0, haut, Atlas.T, bas - haut, false, false);
        a.haut = Atlas.T;
        a.bas = 0;
    }

    /** Alphabets absents de nos polices : écrits avec celle de Minecraft. */
    private static final class Secours implements Toile.Secours {
        static GuiGraphics g;

        @Override public float largeur(String s, float px) { return Minecraft.getInstance().font.width(s) * px / 10; }

        @Override
        public void texte(String s, float x, float base, float px, int couleur, int[] cadre) {
            if (g == null || (couleur >>> 24) < 8 || cadre[2] <= cadre[0] || cadre[3] <= cadre[1]) return;
            Minecraft mc = Minecraft.getInstance();
            float k = (float) (1 / mc.getWindow().getGuiScale()), e = px / 10;
            RenderSystem.enableScissor(cadre[0], mc.getWindow().getHeight() - cadre[3], cadre[2] - cadre[0], cadre[3] - cadre[1]);
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.pose().scale(k, k, 1);
            g.pose().translate(x, base - 7 * e, 0);
            g.pose().scale(e, e, 1);
            g.drawString(mc.font, s, 0, 0, couleur, false);
            g.flush();
            g.pose().popPose();
            RenderSystem.disableScissor();
        }
    }
}
