package com.minephone.client.pc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Montre une {@link Planche} dans un rectangle de l'écran, et lui passe la souris. Coordonnées en points de l'interface, à l'échelle de la pose en cours. */
public final class Vitre {
    public final Planche p;
    private Ui ui;
    private long avant;
    /** Pixels par point. */
    private float s = 1;

    public Vitre(Planche p) { this.p = p; }

    private static double echelle() { return Minecraft.getInstance().getWindow().getGuiScale(); }

    public void rend(GuiGraphics g, float x, float y, float w, float h, double mx, double my) {
        float zoom = g.pose().last().pose().m00();
        g.pose().pushPose();
        try {
            var win = Minecraft.getInstance().getWindow();
            var t = Rendu.toile();
            if (ui == null) {
                ui = new Ui(t);
                ui.son = ComputerScreen::click;
            }
            s = (float) (zoom * echelle());
            long n = System.nanoTime();
            ui.debut(win.getWidth(), win.getHeight(), (float) mx * s, (float) my * s, avant == 0 ? 0 : (n - avant) / 1e9f);
            avant = n;
            g.pose().scale(1 / zoom, 1 / zoom, 1); // la toile se dessine en vrais pixels, depuis l'origine de la pose
            Jeu.g = g;
            float k = s / t.u;
            p.rend(ui, new Plume(g, (float) (t.u / echelle())), x * k, y * k, w * k, h * k);
            Rendu.envoie(g, t);
        } catch (java.io.IOException e) {
            g.drawString(Minecraft.getInstance().font, "Affichage impossible : " + e.getMessage(), (int) x + 8, (int) y + 8, 0xFFFF6060);
        } finally {
            Jeu.g = null;
            g.pose().popPose();
        }
    }

    private float u(double v) { return (float) v * s / ui.t.u; }

    public void clic(double mx, double my, int b) { if (ui != null) p.clic((float) mx * s, (float) my * s, b); }
    public void bouge(double mx, double my) { if (ui != null && !ui.glisse((float) mx * s)) p.bouge(u(mx), u(my)); }

    public void lache(double mx, double my, int b) {
        if (ui == null) return;
        ui.relache();
        if (!ui.lache()) p.lache(u(mx), u(my), b);
    }

    public void molette(double mx, double my, double d) { if (ui != null && !p.moletteMenu(d)) p.molette(u(mx), u(my), d); }

    /** Traits lissés et carte du monde. {@code k} : points par unité de la toile. */
    private record Plume(GuiGraphics g, float k) implements Planche.Crayon {
        @Override
        public void carte(float x, float y, float w, float h, double cx, double cz, float ppb) {
            int x0 = Math.round(x * k), y0 = Math.round(y * k), w0 = Math.round((x + w) * k) - x0, h0 = Math.round((y + h) * k) - y0;
            g.enableScissor(x0, y0, x0 + w0, y0 + h0);
            g.fill(x0, y0, x0 + w0, y0 + h0, 0xFF1B2230);
            com.minephone.client.gui.apps.GpsApp.drawMap(g, x0, y0, w0, h0, ppb * k, cx, cz);
            g.flush();
            g.disableScissor();
        }

        @Override
        public void cadre(float x, float y, float w, float h) {
            float ox = g.pose().last().pose().m30(), oy = g.pose().last().pose().m31();
            g.enableScissor(Math.round(ox + x * k), Math.round(oy + y * k), Math.round(ox + (x + w) * k), Math.round(oy + (y + h) * k));
        }

        @Override
        public void fin() {
            g.flush();
            g.disableScissor();
        }

        @Override
        public void trait(float[] p, float largeur, int c) {
            if (p.length < 4 || c >>> 24 == 0) return;
            g.flush();
            Matrix4f m = g.pose().last().pose();
            float r = largeur * k / 2, f = (float) (1 / echelle()); // bord adouci sur un pixel
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            float in = Math.max(0, r - f / 2), out = r + f / 2;
            for (int i = 0; i + 3 < p.length; i += 2) {
                float ax = p[i] * k, ay = p[i + 1] * k, bx = p[i + 2] * k, by = p[i + 3] * k, dx = bx - ax, dy = by - ay, l = (float) Math.sqrt(dx * dx + dy * dy);
                if (l < 1e-4f) continue;
                float nx = -dy / l, ny = dx / l;
                bande(b, m, ax, ay, bx, by, nx, ny, -in, in, c, c);
                bande(b, m, ax, ay, bx, by, nx, ny, in, out, c, c & 0xFFFFFF);
                bande(b, m, ax, ay, bx, by, nx, ny, -out, -in, c & 0xFFFFFF, c);
            }
            // Coudes et bouts ronds. Un trait translucide n'en a pas : ils se verraient en plus foncé.
            if (c >>> 24 > 0xF0) for (int i = 0; i + 1 < p.length; i += 2) {
                int n = r < 3 ? 8 : 16;
                float x = p[i] * k, y = p[i + 1] * k;
                for (int j = 0; j < n; j++) {
                    double a0 = Math.PI * 2 * j / n, a1 = Math.PI * 2 * (j + 1) / n;
                    float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                    point(b, m, x, y, c);
                    point(b, m, x + c0 * in, y + s0 * in, c);
                    point(b, m, x + c1 * in, y + s1 * in, c);
                }
            }
            BufferUploader.drawWithShader(b.end());
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }

        private static void bande(BufferBuilder b, Matrix4f m, float ax, float ay, float bx, float by, float nx, float ny, float d0, float d1, int c0, int c1) {
            point(b, m, ax + nx * d0, ay + ny * d0, c0);
            point(b, m, ax + nx * d1, ay + ny * d1, c1);
            point(b, m, bx + nx * d1, by + ny * d1, c1);
            point(b, m, ax + nx * d0, ay + ny * d0, c0);
            point(b, m, bx + nx * d1, by + ny * d1, c1);
            point(b, m, bx + nx * d0, by + ny * d0, c0);
        }

        private static void point(BufferBuilder b, Matrix4f m, float x, float y, int c) { b.vertex(m, x, y, 0).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).endVertex(); }
    }
}
