package com.cinematv.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Tubes de néon en volume : verre rond et opaque, cœur clair et bords colorés, raccords arrondis. Une seule lueur, très douce, est calculée
 * pour toute la forme d'après la distance au tube : rien ne s'additionne aux croisements.
 */
final class NeonTube {
    private static final ResourceLocation BLANC = new ResourceLocation("textures/misc/white.png");
    private static final int FULL = 0xF000F0;
    /** Portée de la lueur, en rayons de tube, et côté de son image. */
    private static final float PORTEE = 3.6f;
    private static final int IMAGE = 64;

    /** Lueur d'une forme : une image faite une fois pour toutes, et sa place dans le repère de la forme. */
    private record Lueur(ResourceLocation image, float x0, float y0, float x1, float y1) {}

    private static final Map<float[], Lueur> LUEURS = new IdentityHashMap<>();

    private NeonTube() {}

    /**
     * @param s segments x0 y0 x1 y1 ; le tableau est constant (il sert de clé)
     * @param rayon rayon du tube dans le repère de la forme
     * @param echelle taille d'une unité en blocs : la profondeur, elle, n'est pas mise à l'échelle par la pose
     */
    static void dessine(float[] s, float rayon, float echelle, int rgb, float level, PoseStack pose, MultiBufferSource buf) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float vif = Math.min(1, 0.45f + 0.65f * level), z = rayon * echelle;
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        // de loin, un tube à trois faces suffit et les bouts ronds ne se voient plus
        double loin = m.getTranslation(new org.joml.Vector3f()).length() / Math.max(.4, echelle * 2);
        boolean pres = loin < 14;
        int cotes = pres ? 6 : 3;
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(BLANC));
        for (int i = 0; i + 3 < s.length; i += 4) {
            float dx = s[i + 2] - s[i], dy = s[i + 3] - s[i + 1], l = (float) Math.sqrt(dx * dx + dy * dy);
            if (l < 1e-4f) continue;
            float nx = -dy / l * rayon, ny = dx / l * rayon;
            for (int k = 0; k < cotes; k++) {
                float a = (float) Math.PI * k / cotes, c = (float) Math.PI * (k + 1) / cotes; // demi-tube : l'arrière est contre le mur
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cc = (float) Math.cos(c), sc = (float) Math.sin(c);
                point(v, m, n, s[i] + nx * ca, s[i + 1] + ny * ca, z * sa, sa, r, g, b, vif);
                point(v, m, n, s[i + 2] + nx * ca, s[i + 3] + ny * ca, z * sa, sa, r, g, b, vif);
                point(v, m, n, s[i + 2] + nx * cc, s[i + 3] + ny * cc, z * sc, sc, r, g, b, vif);
                point(v, m, n, s[i] + nx * cc, s[i + 1] + ny * cc, z * sc, sc, r, g, b, vif);
            }
            if (!pres) continue;
            boule(v, m, n, s[i], s[i + 1], rayon, z, r, g, b, vif);
            if (libre(s, i)) boule(v, m, n, s[i + 2], s[i + 3], rayon, z, r, g, b, vif);
        }
        if (loin > 60) return;
        Lueur l = LUEURS.computeIfAbsent(s, k -> lueur(k, rayon));
        float f = .34f * level; // mélange additif : la couleur porte la force
        VertexConsumer h = buf.getBuffer(RenderType.eyes(l.image));
        for (int i = 0; i < 4; i++) {
            boolean dx = i == 1 || i == 2, dy = i > 1;
            h.vertex(m, dx ? l.x1 : l.x0, dy ? l.y1 : l.y0, .001f).color(r * f, g * f, b * f, 1).uv(dx ? 1 : 0, dy ? 1 : 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL).normal(n, 0, 0, 1).endVertex();
        }
    }

    /** Aucun autre segment ne part de la fin de celui-ci : elle a besoin de son propre bout rond. */
    private static boolean libre(float[] s, int i) {
        for (int k = 0; k + 3 < s.length; k += 4) if (Math.abs(s[k] - s[i + 2]) + Math.abs(s[k + 1] - s[i + 3]) < 1e-4f) return false;
        return true;
    }

    /** Bout arrondi : une demi-sphère, qui ferme aussi les angles. */
    private static void boule(VertexConsumer v, Matrix4f m, Matrix3f n, float x, float y, float rayon, float z, float r, float g, float b, float vif) {
        for (int j = 0; j < 2; j++) for (int k = 0; k < 6; k++) {
            float e = (float) Math.PI / 2 * j / 2, f = (float) Math.PI / 2 * (j + 1) / 2, a = (float) Math.PI * 2 * k / 6, c = (float) Math.PI * 2 * (k + 1) / 6;
            float[][] p = {{a, e}, {c, e}, {c, f}, {a, f}};
            for (float[] t : p) {
                float bord = (float) Math.cos(t[1]) * rayon, haut = (float) Math.sin(t[1]);
                point(v, m, n, x + (float) Math.cos(t[0]) * bord, y + (float) Math.sin(t[0]) * bord, z * haut, haut, r, g, b, vif);
            }
        }
    }

    /** {@code face} : 1 au milieu du tube, 0 sur ses bords. */
    private static void point(VertexConsumer v, Matrix4f m, Matrix3f n, float x, float y, float z, float face, float r, float g, float b, float vif) {
        float blanc = 0.8f * face * face * face * vif, k = (0.55f + 0.45f * face) * vif;
        v.vertex(m, x, y, z).color(k * r + (1 - k * r) * blanc, k * g + (1 - k * g) * blanc, k * b + (1 - k * b) * blanc, 1).uv(0.5f, 0.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL).normal(n, 0, 1, 0).endVertex();
    }

    private static Lueur lueur(float[] s, float rayon) {
        float x0 = 9, y0 = 9, x1 = -9, y1 = -9, bord = rayon * PORTEE;
        for (int i = 0; i < s.length; i += 2) {
            x0 = Math.min(x0, s[i]);
            x1 = Math.max(x1, s[i]);
            y0 = Math.min(y0, s[i + 1]);
            y1 = Math.max(y1, s[i + 1]);
        }
        x0 -= bord;
        y0 -= bord;
        x1 += bord;
        y1 += bord;
        NativeImage im = new NativeImage(IMAGE, IMAGE, false);
        for (int i = 0; i < IMAGE; i++) for (int j = 0; j < IMAGE; j++) {
            float x = x0 + (x1 - x0) * (i + .5f) / IMAGE, y = y0 + (y1 - y0) * (j + .5f) / IMAGE, d = bord;
            for (int k = 0; k + 3 < s.length; k += 4) {
                float dx = s[k + 2] - s[k], dy = s[k + 3] - s[k + 1], t = Math.max(0, Math.min(1, ((x - s[k]) * dx + (y - s[k + 1]) * dy) / Math.max(1e-6f, dx * dx + dy * dy)));
                d = Math.min(d, (float) Math.hypot(x - s[k] - t * dx, y - s[k + 1] - t * dy));
            }
            int v = Math.round(255 * (1 - d / bord) * (1 - d / bord));
            im.setPixelRGBA(i, j, 0xFF000000 | v << 16 | v << 8 | v);
        }
        DynamicTexture t = new DynamicTexture(im);
        t.setFilter(true, false);
        return new Lueur(Minecraft.getInstance().getTextureManager().register("neon", t), x0, y0, x1, y1);
    }
}
