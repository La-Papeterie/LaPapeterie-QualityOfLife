package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Page qui se tourne dans un livre ouvert (catalogue des meubles, magasin créatif) : la feuille se courbe et porte une ombre. */
public final class Feuille {
    private final Minecraft mc = Minecraft.getInstance();
    /** Les deux doubles pages qui se croisent sont dessinées une fois, au départ du mouvement. */
    private boolean cuites;
    private TextureTarget avant, apres;
    private Toile t;
    /** Reliure, haut, largeur et hauteur d'une page, en unités de toile. */
    private float lx, ly, pw, ph;

    public void recommence() {
        cuites = false;
    }

    public void libere() {
        if (avant != null) avant.destroyBuffers();
        if (apres != null) apres.destroyBuffers();
        avant = apres = null;
        cuites = false;
    }

    private static float doux(float x) {
        return x * x * (3 - 2 * x);
    }

    private void nouveau() {
        t.debut(mc.getWindow().getWidth(), mc.getWindow().getHeight());
    }

    private TextureTarget tampon(TextureTarget c, GuiGraphics g, int v, IntConsumer page) {
        Window w = mc.getWindow();
        if (c == null) c = new TextureTarget(w.getWidth(), w.getHeight(), true, Minecraft.ON_OSX);
        else if (c.width != w.getWidth() || c.height != w.getHeight()) c.resize(w.getWidth(), w.getHeight(), Minecraft.ON_OSX);
        c.setClearColor(0, 0, 0, 0);
        c.clear(Minecraft.ON_OSX);
        c.bindWrite(true);
        page.accept(v);
        g.flush();
        // les voiles transparents ont troué l'opacité de l'image : elle redevient pleine
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        return c;
    }

    public void dessine(GuiGraphics g, Toile t, float lx, float ly, float pw, float ph, int vue, int vers, float tourne, IntConsumer page) {
        dessine(g, t, lx, ly, pw, ph, vue, vers, tourne, false, page);
    }

    /** @param tourne avancement, de 0 à 1 ; {@code page} dessine une double page, ou la seule page de droite si {@code seule} : la feuille disparaît alors derrière la reliure */
    public void dessine(GuiGraphics g, Toile t, float lx, float ly, float pw, float ph, int vue, int vers, float tourne, boolean seule, IntConsumer page) {
        this.t = t;
        this.lx = lx;
        this.ly = ly;
        this.pw = pw;
        this.ph = ph;
        g.flush();
        Window f = mc.getWindow();
        if (!cuites || avant.width != f.getWidth() || avant.height != f.getHeight()) {
            avant = tampon(avant, g, vue, page);
            apres = tampon(apres, g, vers, page);
            mc.getMainRenderTarget().bindWrite(true);
            cuites = true;
        }
        boolean av = vers > vue;
        float p = doux(tourne), q = av ? p : 1 - p;
        // Q = 0 : feuille à droite, 1 : à gauche. « Droite » montre le recto (ancienne page), « gauche » le verso (nouvelle).
        TextureTarget recto = av ? avant : apres, verso = av ? apres : avant;
        if (!seule) moitie(g, recto, -1);
        moitie(g, verso, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        int n = 48;
        float[] px = new float[n + 1], pz = new float[n + 1], an = new float[n + 1];
        for (int i = 0; i <= n; i++) { // le bord extérieur part le premier : la feuille se courbe
            float s = i / (float) n;
            an[i] = (float) Math.PI * doux(Math.max(0, Math.min(1, q * 1.55f - .55f * (q < .5f ? 1 - s : s * .4f + .3f))));
            if (i > 0) {
                px[i] = px[i - 1] + (float) Math.cos(an[i]) / n;
                pz[i] = pz[i - 1] + (float) Math.sin(an[i]) / n;
            }
        }
        if (!seule || px[n] > 0) ombre(g, px[n], pz[n]);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        for (int i = 0; i < n; i++) {
            if (seule && Math.min(px[i], px[i + 1]) < -1e-4) continue;
            float a = (an[i] + an[i + 1]) / 2;
            boolean face = Math.cos(a) >= 0 && px[i + 1] >= px[i] - 1e-6;
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, (face ? recto : verso).getColorTextureId());
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int k = Math.round(255 * (.66f + .34f * (float) Math.abs(Math.cos(a)) - (face ? 0 : .05f * (float) Math.sin(a))));
            bande(g, b, px[i], pz[i], i / (float) n, face, k, false);
            bande(g, b, px[i + 1], pz[i + 1], (i + 1) / (float) n, face, k, true);
            BufferUploader.drawWithShader(b.end());
        }
        RenderSystem.enableCull();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private void bande(GuiGraphics g, BufferBuilder b, float px, float pz, float s, boolean face, int k, boolean retour) {
        float z = 1 + .16f * pz, gs = (float) mc.getWindow().getGuiScale(), x = (lx + px * pw * z) * t.u / gs, m = ly + ph / 2;
        float tu = (lx + (face ? s : -s) * pw) / t.w, haut = (m - ph / 2 * z - pz * 16) * t.u / gs, bas = (m + ph / 2 * z - pz * 16) * t.u / gs;
        Matrix4f mat = g.pose().last().pose();
        float vh = 1 - ly / t.h, vb = 1 - (ly + ph) / t.h;
        if (!retour) {
            b.vertex(mat, x, haut, 100 + pz * 60).uv(tu, vh).color(k, k, k, 255).endVertex();
            b.vertex(mat, x, bas, 100 + pz * 60).uv(tu, vb).color(k, k, k, 255).endVertex();
        } else {
            b.vertex(mat, x, bas, 100 + pz * 60).uv(tu, vb).color(k, k, k, 255).endVertex();
            b.vertex(mat, x, haut, 100 + pz * 60).uv(tu, vh).color(k, k, k, 255).endVertex();
        }
    }

    /** Page immobile, sous la feuille : à gauche ({@code -1}) ou à droite. */
    private void moitie(GuiGraphics g, TextureTarget c, int cote) {
        float gs = (float) mc.getWindow().getGuiScale(), x0 = cote < 0 ? lx - pw : lx, x1 = x0 + pw;
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, c.getColorTextureId());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        Matrix4f m = g.pose().last().pose();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float k = t.u / gs, vh = 1 - ly / t.h, vb = 1 - (ly + ph) / t.h;
        b.vertex(m, x0 * k, ly * k, 0).uv(x0 / t.w, vh).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x0 * k, (ly + ph) * k, 0).uv(x0 / t.w, vb).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x1 * k, (ly + ph) * k, 0).uv(x1 / t.w, vb).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x1 * k, ly * k, 0).uv(x1 / t.w, vh).color(255, 255, 255, 255).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    /** Ombre que la feuille levée jette sur la page d'en dessous. */
    private void ombre(GuiGraphics g, float bord, float haut) {
        nouveau();
        int c = Math.round(110 * Math.min(1, haut * 1.4f)) << 24;
        float x = lx + bord * pw, l = 60 + 160 * haut;
        t.entre(lx - pw, ly, pw * 2, ph);
        if (bord > 0) {
            t.rect(lx, ly, x - lx, ph, c);
            t.degrade(x, ly, l, ph, c, c, 0, 0);
        } else {
            t.rect(x, ly, lx - x, ph, c);
            t.degrade(x - l, ly, l, ph, 0, 0, c, c);
        }
        t.sort();
        Rendu.envoie(g, t);
        nouveau();
    }
}
