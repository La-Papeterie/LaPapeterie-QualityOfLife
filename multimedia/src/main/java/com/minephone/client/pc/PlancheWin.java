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

/** Fenêtre de l'ordinateur qui montre une {@link Planche}. */
public class PlancheWin extends Win {
    protected final Planche planche;
    private Ui ui;
    private long avant;

    public PlancheWin(String title, String icon, Planche p) {
        super(title, icon, 900, 520);
        planche = p;
        maximized = true;
    }

    private static double echelle() { return Minecraft.getInstance().getWindow().getGuiScale(); }

    @Override
    public void render(GuiGraphics g, int cx, int cy, int cw, int ch, int mx, int my) {
        if (os.focused != planche.foyer) planche.foyer = null; // Échap a quitté le champ
        try {
            var win = Minecraft.getInstance().getWindow();
            var t = Rendu.toile();
            if (ui == null) {
                ui = new Ui(t);
                ui.son = ComputerScreen::click;
            }
            double e = echelle();
            long n = System.nanoTime();
            ui.debut(win.getWidth(), win.getHeight(), (float) (mx * e), (float) (my * e), avant == 0 ? 0 : (n - avant) / 1e9f);
            avant = n;
            float k = (float) e / t.u;
            planche.rend(ui, new Plume(g, os, t.u / (float) e), cx * k, cy * k, cw * k, ch * k);
            Rendu.envoie(g, t);
        } catch (java.io.IOException e) {
            g.drawString(Minecraft.getInstance().font, "Affichage impossible : " + e.getMessage(), cx + 8, cy + 8, 0xFFFF6060);
        }
    }

    @Override
    public boolean press(double mx, double my, int b) {
        if (ui == null) return true;
        planche.clic((float) (mx * echelle()), (float) (my * echelle()), b);
        os.focused = planche.foyer;
        return true;
    }

    @Override
    public void move(double mx, double my) {
        if (ui == null || ui.glisse((float) (mx * echelle()))) return;
        planche.bouge((float) (mx * echelle() / ui.t.u), (float) (my * echelle() / ui.t.u));
    }

    @Override
    public void release(double mx, double my, int b) {
        if (ui == null) return;
        ui.relache();
        if (!ui.lache()) planche.lache((float) (mx * echelle() / ui.t.u), (float) (my * echelle() / ui.t.u), b);
    }

    @Override
    public boolean scrollAt(double mx, double my, double d) {
        if (ui != null && !planche.moletteMenu(d)) planche.molette((float) (mx * echelle() / ui.t.u), (float) (my * echelle() / ui.t.u), d);
        return true;
    }

    @Override public boolean keyFull(int key, int scan, int mods) { return planche.touche(key); }
    @Override public void tick() { planche.tic(); }
    @Override public void closed() { planche.ferme(); }

    /** Traits lissés et carte du monde. {@code k} : points d'interface par unité de la toile. */
    private record Plume(GuiGraphics g, ComputerScreen os, float k) implements Planche.Crayon {
        @Override
        public void carte(float x, float y, float w, float h, double cx, double cz, float ppb) {
            int x0 = Math.round(x * k), y0 = Math.round(y * k), w0 = Math.round((x + w) * k) - x0, h0 = Math.round((y + h) * k) - y0;
            os.pushClip(g, x0, y0, x0 + w0, y0 + h0);
            g.fill(x0, y0, x0 + w0, y0 + h0, 0xFF1B2230);
            com.minephone.client.gui.apps.GpsApp.drawMap(g, x0, y0, w0, h0, ppb * k, cx, cz);
            g.flush();
            os.popClip(g);
        }

        @Override
        public void cadre(float x, float y, float w, float h) {
            int x0 = Math.round(x * k), y0 = Math.round(y * k);
            os.pushClip(g, x0, y0, Math.round((x + w) * k), Math.round((y + h) * k));
        }

        @Override
        public void fin() {
            g.flush();
            os.popClip(g);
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
