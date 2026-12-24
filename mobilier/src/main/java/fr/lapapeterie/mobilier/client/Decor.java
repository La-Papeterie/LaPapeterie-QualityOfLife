package fr.lapapeterie.mobilier.client;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.Mobilier;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/** Pièce mise en scène du catalogue : murs peints, sol, meubles en place, comme dans un magasin. */
final class Decor {
    static final class Objet {
        String id;
        float x, y, z, r;
        int c;

        Def def() {
            Def d = Def.de(id);
            return d == null || d.objet == null || !d.article().isEmpty() ? d : null; // article d'un mod absent
        }
    }

    String cat, titre, texte, sol;
    int mur, mur2;
    float l, p;
    boolean dehors;
    List<Objet> objets;

    static final List<Decor> TOUS = lit();

    private static List<Decor> lit() {
        try (var in = new InputStreamReader(Decor.class.getResourceAsStream("/mobilier/decors.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, new TypeToken<List<Decor>>() {}.getType());
        } catch (Exception e) {
            Mobilier.LOG.error("Décors du catalogue", e);
            return List.of();
        }
    }

    private Matrix4f vue, proj;
    private float[] cadre;

    /** Dessine la pièce dans le rectangle donné (pixels de fenêtre). La caméra glisse un peu avec la souris. */
    void dessine(float x, float y, float w, float h, float sx, float sy) {
        var win = Minecraft.getInstance().getWindow();
        cadre = new float[]{x, y, w, h};
        float cx = l * .5f;
        proj = new Matrix4f().perspective((float) Math.toRadians(41), w / h, .1f, 60);
        vue = new Matrix4f().lookAt(cx - 1.4f + sx * .5f, 1.6f - sy * .25f, -5.1f, cx + .12f, 1.22f, p * .7f, 0, 1, 0);
        PoseStack pose = new PoseStack();
        pose.mulPoseMatrix(vue);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        float brume = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        int vx = Math.round(x), vy = win.getHeight() - Math.round(y + h);
        RenderSystem.viewport(vx, vy, Math.round(w), Math.round(h));
        RenderSystem.enableScissor(vx, vy, Math.round(w), Math.round(h));
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.enableDepthTest();
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        pieceVide(pose, buf);
        for (Objet o : objets) {
            Def d = o.def();
            if (d == null) continue;
            pose.pushPose();
            pose.translate(o.x + .5, o.y, o.z + .5);
            pose.mulPose(Axis.YP.rotationDegrees(o.r));
            pose.translate(-.5, 0, -.5);
            MeubleRenderer.entier(d, true, 0, o.c >= 0 ? o.c : MobilierClient.teinte(d), pose, buf, 0xF000F0);
            pose.popPose();
        }
        buf.endBatch();
        RenderSystem.disableScissor();
        RenderSystem.viewport(0, 0, win.getWidth(), win.getHeight());
        RenderSystem.setShaderFogStart(brume);
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Position à l'écran (pixels) d'un objet, ou null s'il est hors cadre. */
    float[] ecran(Objet o) {
        if (vue == null) return null;
        float[] b = Modeles.bornes(o.def());
        Vector4f v = new Vector4f(o.x + .5f, o.y + (b[1] + b[4]) / 2, o.z + .5f, 1);
        vue.transform(v);
        proj.transform(v);
        if (v.w <= 0) return null;
        float px = v.x / v.w, py = v.y / v.w;
        return Math.abs(px) > .94 || Math.abs(py) > .94 ? null : new float[]{cadre[0] + (px + 1) / 2 * cadre[2], cadre[1] + (1 - py) / 2 * cadre[3]};
    }

    // ------------------------------------------------------------------ murs et sol

    /** Murs et sol déjà ombrés : 9 valeurs par sommet (x y z, r v b, u v, normale). Calculés une fois par chargement de textures. */
    private float[] coque;
    private int fin;
    private TextureAtlasSprite clef;

    private void pieceVide(PoseStack pose, MultiBufferSource buf) {
        if (coque == null || clef != Modeles.image("peinture")) {
            clef = Modeles.image("peinture");
            coque = new float[1 << 16];
            fin = 0;
            batit();
        }
        VertexConsumer c = buf.getBuffer(RenderType.cutoutMipped());
        for (int i = 0; i < fin; i += 9) {
            int n = (int) coque[i + 8];
            c.vertex(pose.last().pose(), coque[i], coque[i + 1], coque[i + 2]).color(coque[i + 3], coque[i + 4], coque[i + 5], 1).uv(coque[i + 6], coque[i + 7]).uv2(0xF000F0)
                    .normal(pose.last().normal(), n == 1 ? -1 : 0, n == 2 ? 1 : n == 3 ? -1 : 0, n == 0 ? -1 : 0).endVertex();
        }
    }

    private void batit() {
        var atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        boolean herbe = sol.equals("grass");
        TextureAtlasSprite s = atlas.getSprite(new ResourceLocation("block/" + (herbe ? "grass_block_top" : sol.equals("smooth_quartz") ? "quartz_block_bottom" : sol))), m = Modeles.image("peinture");
        float n = .25f;
        for (float x = -3; x < l + (dehors ? 4 : 0); x += n) for (float z = -5; z < p + (dehors ? 5 : 0); z += n) sol(s, x, z, n, herbe ? 0x86B45C : 0xFFFFFF);
        float haut = dehors ? 7 : 3;
        if (dehors) {
            for (float x = -6; x < l + 7; x += 1) for (float y = 0; y < haut; y += 1) mur(m, x, y, p + 5, 1, false, mur);
            return;
        }
        for (float y = 0; y < haut; y += n) {
            for (float x = -3; x < l; x += n) mur(m, x, y, p, n, false, mur);
            for (float z = -5; z < p; z += n) mur(m, l, y, z, n, true, mur2);
        }
        for (float x = -3; x < l; x += n) for (float z = -5; z < p; z += n) // plafond
            quad(m, new float[][]{{x, 3, z}, {x + n, 3, z}, {x + n, 3, z + n}, {x, 3, z + n}}, null, 0xF1EEE6, 0, -1, 0);
        plinthe(m);
    }

    private void plinthe(TextureAtlasSprite m) {
        float e = .03f, h = .12f;
        quad(m, new float[][]{{l, 0, p - e}, {-3, 0, p - e}, {-3, h, p - e}, {l, h, p - e}}, new float[]{.8f, .8f, .9f, .9f}, 0xF4F1EA, 0, 0, -1);
        quad(m, new float[][]{{l - e, 0, -5}, {l - e, 0, p}, {l - e, h, p}, {l - e, h, -5}}, new float[]{.75f, .75f, .85f, .85f}, 0xF4F1EA, -1, 0, 0);
    }

    /** Plus sombre sous et près des meubles, dans les angles ; plus clair près des lampes. */
    private float ombre(float x, float y, float z) {
        float o = 1;
        if (!dehors) o *= (.72f + .28f * lisse((l - x) / 1.1f)) * (.72f + .28f * lisse((p - z) / 1.1f)) * (.8f + .2f * lisse(y / .8f)) * (.86f + .14f * lisse((3 - y) / .8f));
        float clair = 0;
        for (Objet a : objets) {
            Def d = a.def();
            if (d == null) continue;
            float[] b = Modeles.bornes(d);
            double r = Math.toRadians(-a.r);
            float dx = x - a.x - .5f, dz = z - a.z - .5f, lx = (float) (dx * Math.cos(r) + dz * Math.sin(r)) + .5f, lz = (float) (-dx * Math.sin(r) + dz * Math.cos(r)) + .5f;
            float ex = Math.max(0, Math.max(b[0] - lx, lx - b[3])), ez = Math.max(0, Math.max(b[2] - lz, lz - b[5])), ey = Math.max(0, Math.max(a.y + b[1] - y, y - a.y - b[4]));
            float dist = (float) Math.sqrt(ex * ex + ez * ez + ey * ey * 2);
            if (dist < .55f && b[4] - b[1] > .08f) o *= .62f + .38f * lisse(dist / .55f);
            if (d.lumiere > 0) {
                float hy = y - a.y - (b[1] + b[4]) / 2, q = dx * dx + dz * dz + hy * hy;
                clair += .34f / (1 + q * 1.6f);
            }
        }
        return o * (dehors ? 1 : .86f) + Math.min(.42f, clair);
    }

    private static float lisse(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private void sol(TextureAtlasSprite s, float x, float z, float n, int rgb) {
        quad(s, new float[][]{{x, 0, z}, {x, 0, z + n}, {x + n, 0, z + n}, {x + n, 0, z}}, null, rgb, 0, 1, 0);
    }

    private void mur(TextureAtlasSprite s, float a, float y, float b, float n, boolean cote, int rgb) {
        if (cote) quad(s, new float[][]{{a, y, b}, {a, y, b + n}, {a, y + n, b + n}, {a, y + n, b}}, null, rgb, -1, 0, 0);
        else quad(s, new float[][]{{a + n, y, b}, {a, y, b}, {a, y + n, b}, {a + n, y + n, b}}, null, rgb, 0, 0, -1);
    }

    private void quad(TextureAtlasSprite s, float[][] v, float[] o, int rgb, int nx, int ny, int nz) {
        float[] m = new float[3];
        for (float[] q : v) for (int i = 0; i < 3; i++) m[i] += q[i] / 4;
        for (int i = 0; i < 4; i++) {
            float k = Math.min(1, o != null ? o[i] : dehors && ny == 0 ? 1 - .05f * v[i][1] : ombre(v[i][0], v[i][1], v[i][2]));
            float u = ny != 0 ? v[i][0] : nx != 0 ? v[i][2] : v[i][0], w = ny != 0 ? v[i][2] : v[i][1];
            float bu = (float) Math.floor(ny != 0 || nx == 0 ? m[0] : m[2]), bw = (float) Math.floor(ny != 0 ? m[2] : m[1]);
            if (fin + 9 > coque.length) coque = java.util.Arrays.copyOf(coque, coque.length * 2);
            float[] q = {v[i][0], v[i][1], v[i][2], (rgb >> 16 & 255) / 255f * k, (rgb >> 8 & 255) / 255f * k, (rgb & 255) / 255f * k, s.getU(clamp16(u - bu)), s.getV(clamp16(w - bw)), nx != 0 ? 1 : ny > 0 ? 2 : ny < 0 ? 3 : 0};
            System.arraycopy(q, 0, coque, fin, 9);
            fin += 9;
        }
    }

    private static float clamp16(float t) {
        return Math.max(0, Math.min(1, t)) * 16;
    }
}
