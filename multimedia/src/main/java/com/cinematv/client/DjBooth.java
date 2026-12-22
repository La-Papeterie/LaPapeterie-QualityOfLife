package com.cinematv.client;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.SoundFx;
import com.cinematv.client.audio.AudioEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Dessus de la table DJ posée dans le monde : plateaux, écrans, potards, curseurs et voyants suivent ce qui se passe
 * sur la table, chez tous les joueurs, avec les seules données déjà synchronisées. Repère : celui de la texture
 * dj_panel vue par le DJ (x vers sa droite, z vers lui), de 0 à 1.
 */
public final class DjBooth {
    private static final ResourceLocation WHITE = new ResourceLocation("textures/misc/white.png");
    private static final ResourceLocation JOG = new ResourceLocation("multimedia", "textures/entity/dj_jog.png");
    private static final float TOP = 14 / 16f;
    private static final int LIT = 0xF000F0, BARS = 40;
    private static final int[] COL = {0x2F9BFF, 0xFF6B35};
    private static final int[] PADS = {0xFF4D5E, 0xFFB02E, 0x38D66B, 0xB57BFF};

    /** Ce qui bouge sur une table, chez ce joueur. */
    private static final class Anim {
        long last, sampled;
        final double[] spin = new double[2];
        final float[] speed = new float[2], vu = new float[2];
        /** Niveaux récents affichés par le petit écran de chaque platine : basses puis voix. */
        final float[][] low = new float[2][BARS], high = new float[2][BARS];
        int head;
        final Map<String, Float> pos = new java.util.HashMap<>();

        float to(String id, float v, float dt) {
            Float a = pos.get(id);
            float r = a == null ? v : a + (v - a) * (1 - (float) Math.exp(-dt * 12));
            pos.put(id, r);
            return r;
        }
    }

    private static final Map<ClubDeviceBlockEntity, Anim> ANIMS = new WeakHashMap<>();

    static void render(ClubDeviceBlockEntity be, Direction facing, long now, PoseStack pose, MultiBufferSource buffers, int light) {
        Anim a = ANIMS.computeIfAbsent(be, k -> new Anim());
        float dt = a.last == 0 ? 0 : Math.min(.1f, (now - a.last) / 1000f);
        a.last = now;
        BrowserManager.Entry[] sound = new BrowserManager.Entry[2];
        boolean[] play = new boolean[2];
        for (int d = 0; d < 2; d++) {
            BrowserManager.Key key = new BrowserManager.Key(be.getBlockPos(), d + 1);
            sound[d] = AudioEngine.get().analysis(key);
            DeckLink.Deck link = DeckLink.peek(key);
            boolean mine = link != null && link.live();
            play[d] = mine ? !link.paused : sound[d] != null && now - sound[d].lastAudioMs < 1500; // un passage calme n'arrête pas le plateau
            float want = play[d] ? (float) (2 * Math.PI / 1.8) * be.deckSpeed[d] / 100f : 0;
            a.speed[d] += (want - a.speed[d]) * (1 - (float) Math.exp(-dt * (want > 0 ? 6 : 3)));
            if (mine) { // chez le DJ, le plateau suit la vraie position, main dessus comprise
                double turn = link.now() / 1.8 * 2 * Math.PI, gap = turn - a.spin[d];
                a.spin[d] = Math.abs(gap) > 12 ? turn : a.spin[d] + gap * (1 - Math.exp(-dt * 25));
            } else a.spin[d] += a.speed[d] * dt;
            float v = play[d] && sound[d] != null && now - sound[d].lastAudioMs < 400 ? Math.max(sound[d].bass, sound[d].voice) : 0;
            a.vu[d] = Math.max(v, a.vu[d] * (float) Math.exp(-dt * 7));
        }
        if (now - a.sampled > 50) {
            a.sampled = now;
            a.head = (a.head + 1) % BARS;
            for (int d = 0; d < 2; d++) {
                boolean on = play[d] && sound[d] != null;
                a.low[d][a.head] = on ? sound[d].bass : 0;
                a.high[d][a.head] = on ? sound[d].voice : 0;
            }
        }
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double far = be.getBlockPos().getCenter().distanceToSqr(cam);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.translate(-0.5, TOP, -0.5);
        draw(new Pen(pose, buffers, light), be, a, play, now, dt, far < 24 * 24);
        pose.popPose();
    }

    private static void draw(Pen p, ClubDeviceBlockEntity be, Anim a, boolean[] play, long now, float dt, boolean near) {
        for (int d = 0; d < 2; d++) {
            float side = d == 0 ? 1 : -1, mid = d == 0 ? 0 : 1; // la platine B est le miroir de A
            float jx = mid + side * .21f;
            // Plateau
            p.cylinder(jx, .47f, .135f, 0, .012f, 40, 0x2B2E34);
            p.cylinder(jx, .47f, .128f, .012f, .026f, 40, 0x565B64);
            p.disc(jx, .47f, .124f, .0265f, a.spin[d]);
            if (near) for (int i = 0; i < 24; i++) { // couronne lumineuse
                double q = i * Math.PI / 12, back = ((a.spin[d] - q) / (2 * Math.PI)) % 1;
                if (back < 0) back++;
                float k = play[d] ? (float) Math.max(.12, 1 - back * 2.2) : be.deckUrl[d].isEmpty() ? .05f : .2f;
                float x = jx + (float) Math.sin(q) * .1315f, z = .47f - (float) Math.cos(q) * .1315f;
                p.box(x - .003f, .012f, z - .003f, x + .003f, .0275f, z + .003f, dim(COL[d], k), true);
            }
            screen(p, a, d, mid + side * .21f, play[d], now);
            if (!near) continue;
            // Tempo, lecture, cue, repères, boucle
            float pitch = a.to("p" + d, (be.deckSpeed[d] - 84) / 32f, dt), px = mid + side * .046f;
            p.cap(px, .33f + pitch * .28f, .017f, .008f, COL[d], true);
            boolean loaded = !be.deckUrl[d].isEmpty();
            p.cylinder(mid + side * .05f, .74f, .024f, 0, .008f, 20, 0x1A1C20);
            p.cylinder(mid + side * .05f, .74f, .02f, .008f, .011f, 20, dim(0xFF9F1C, loaded && !play[d] ? now % 1000 < 500 ? 1 : .35f : .15f), true);
            p.cylinder(mid + side * .05f, .85f, .024f, 0, .008f, 20, 0x1A1C20);
            p.cylinder(mid + side * .05f, .85f, .02f, .008f, .011f, 20, dim(0x38D66B, play[d] ? 1 : .15f), true);
            for (int i = 0; i < 8; i++) {
                float x = (d == 0 ? .122f : .648f) + i % 4 * .06f, z = i < 4 ? .71f : .8f;
                float k = i < 4 ? loaded ? .55f : .15f : be.deckLoop[d] && i == 4 ? 1 : .15f + .5f * a.vu[d];
                p.box(x, 0, z, x + .05f, .007f, z + .075f, 0x1A1C20, false);
                p.box(x + .003f, .007f, z + .003f, x + .047f, .009f, z + .072f, dim(i < 4 ? PADS[i] : i == 4 ? 0x38D66B : COL[d], k), true);
            }
            // Mixeur
            SoundFx f = be.deckFx[d];
            float kx = d == 0 ? .435f : .565f;
            int[] v = {f.gain * 150 - 15000, two(f.eq[4]), two(f.eq[2]), two(f.eq[0]), f.filter * 150};
            for (int i = 0; i < 5; i++) p.knob(kx, .11f + i * .085f, a.to("k" + d + i, v[i] / 15000f, dt), i == 4 ? 0xFFC940 : COL[d]);
            p.cap(kx, .8f - a.to("v" + d, be.deckVolume[d] / 100f, dt) * .2f, .015f, .008f, COL[d], true);
            float lvl = a.vu[d] * be.deckVolume[d] / 100f, vx = d == 0 ? .482f : .504f;
            for (int i = 0; i < 16; i++) {
                float z = .47f - i * .025f;
                p.box(vx, 0, z, vx + .014f, .003f, z + .019f, dim(i > 13 ? 0xFF4D5E : i > 10 ? 0xFFC940 : 0x38D66B, lvl * 16 > i ? 1 : .1f), true);
            }
        }
        if (near) p.cap(.44f + a.to("x", be.crossfader / 100f, dt) * .12f, .9f, .008f, .02f, 0xFFFFFF, false);
    }

    private static int two(int db) { return db < 0 ? db * 15000 / 24 : db * 15000 / 6; }

    /** Petit écran penché vers le DJ : les derniers niveaux du morceau y défilent. */
    private static void screen(Pen p, Anim a, int d, float cx, boolean play, long now) {
        p.pose.pushPose();
        p.pose.translate(cx, .005f, .13f);
        p.pose.mulPose(Axis.XP.rotationDegrees(38));
        p.aim();
        p.box(-.155f, -.012f, -.2f, .155f, .006f, 0, 0x202328, false);
        p.box(-.145f, .006f, -.188f, .145f, .0065f, -.012f, 0x07080A, true);
        float w = .27f / BARS, slide = play ? Math.min(1, (now - a.sampled) / 50f) * w : 0, y = .0075f;
        for (int i = 0; i < BARS; i++) {
            int k = (a.head + 1 + i) % BARS;
            float x = -.135f + i * w - slide * .5f, lo = .003f + a.low[d][k] * .07f, hi = a.high[d][k] * .045f;
            p.flat(x, -.1f - lo, x + w * .7f, -.1f + lo, y, COL[d]);
            p.flat(x, -.1f - hi, x + w * .7f, -.1f + hi, y + .0006f, 0xF2F5F8);
        }
        p.flat(-.135f, -.018f, -.135f + .27f * a.vu[d], -.014f, y, COL[d]);
        p.pose.popPose();
        p.aim();
    }

    private static int dim(int c, float k) {
        k = Math.max(0, Math.min(1, k));
        return (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
    }

    /** Volumes simples, unis et lisses. */
    static final class Pen {
        final PoseStack pose;
        private final MultiBufferSource buffers;
        private final int light;
        private Matrix4f m;
        private Matrix3f n;

        Pen(PoseStack pose, MultiBufferSource buffers, int light) {
            this.pose = pose;
            this.buffers = buffers;
            this.light = light;
            aim();
        }

        void aim() {
            m = pose.last().pose();
            n = pose.last().normal();
        }

        private void put(VertexConsumer c, float x, float y, float z, float u, float v, float nx, float ny, float nz, int rgb, boolean lit) {
            c.vertex(m, x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(lit ? LIT : light).normal(n, nx, ny, nz).endVertex();
        }

        private VertexConsumer white() { return buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)); }

        void flat(float x0, float z0, float x1, float z1, float y, int rgb) {
            VertexConsumer c = white();
            put(c, x0, y, z0, 0, 0, 0, 1, 0, rgb, true);
            put(c, x0, y, z1, 0, 1, 0, 1, 0, rgb, true);
            put(c, x1, y, z1, 1, 1, 0, 1, 0, rgb, true);
            put(c, x1, y, z0, 1, 0, 0, 1, 0, rgb, true);
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1, int rgb, boolean lit) {
            VertexConsumer c = white();
            put(c, x0, y1, z0, 0, 0, 0, 1, 0, rgb, lit); put(c, x0, y1, z1, 0, 1, 0, 1, 0, rgb, lit); put(c, x1, y1, z1, 1, 1, 0, 1, 0, rgb, lit); put(c, x1, y1, z0, 1, 0, 0, 1, 0, rgb, lit);
            put(c, x0, y0, z1, 0, 0, 0, 0, 1, rgb, lit); put(c, x1, y0, z1, 0, 1, 0, 0, 1, rgb, lit); put(c, x1, y1, z1, 1, 1, 0, 0, 1, rgb, lit); put(c, x0, y1, z1, 1, 0, 0, 0, 1, rgb, lit);
            put(c, x1, y0, z0, 0, 0, 0, 0, -1, rgb, lit); put(c, x0, y0, z0, 0, 1, 0, 0, -1, rgb, lit); put(c, x0, y1, z0, 1, 1, 0, 0, -1, rgb, lit); put(c, x1, y1, z0, 1, 0, 0, 0, -1, rgb, lit);
            put(c, x0, y0, z0, 0, 0, -1, 0, 0, rgb, lit); put(c, x0, y0, z1, 0, 1, -1, 0, 0, rgb, lit); put(c, x0, y1, z1, 1, 1, -1, 0, 0, rgb, lit); put(c, x0, y1, z0, 1, 0, -1, 0, 0, rgb, lit);
            put(c, x1, y0, z1, 0, 0, 1, 0, 0, rgb, lit); put(c, x1, y0, z0, 0, 1, 1, 0, 0, rgb, lit); put(c, x1, y1, z0, 1, 1, 1, 0, 0, rgb, lit); put(c, x1, y1, z1, 1, 0, 1, 0, 0, rgb, lit);
        }

        void cylinder(float cx, float cz, float r, float y0, float y1, int seg, int rgb) { cylinder(cx, cz, r, y0, y1, seg, rgb, false); }

        void cylinder(float cx, float cz, float r, float y0, float y1, int seg, int rgb, boolean lit) {
            VertexConsumer c = white();
            for (int i = 0; i < seg; i++) {
                double a = 2 * Math.PI * i / seg, b = 2 * Math.PI * (i + 1) / seg;
                float ax = (float) Math.cos(a), az = (float) Math.sin(a), bx = (float) Math.cos(b), bz = (float) Math.sin(b);
                put(c, cx + ax * r, y0, cz + az * r, 0, 0, ax, 0, az, rgb, lit);
                put(c, cx + ax * r, y1, cz + az * r, 0, 1, ax, 0, az, rgb, lit);
                put(c, cx + bx * r, y1, cz + bz * r, 1, 1, bx, 0, bz, rgb, lit);
                put(c, cx + bx * r, y0, cz + bz * r, 1, 0, bx, 0, bz, rgb, lit);
                put(c, cx, y1, cz, 0, 0, 0, 1, 0, rgb, lit);
                put(c, cx + bx * r, y1, cz + bz * r, 0, 1, 0, 1, 0, rgb, lit);
                put(c, cx + ax * r, y1, cz + az * r, 1, 1, 0, 1, 0, rgb, lit);
                put(c, cx, y1, cz, 1, 0, 0, 1, 0, rgb, lit);
            }
        }

        /** Dessus du plateau, tourné de {@code a} (sens des aiguilles d'une montre vu par le DJ). */
        void disc(float cx, float cz, float r, float y, double a) {
            VertexConsumer c = buffers.getBuffer(RenderType.entityCutoutNoCull(JOG));
            int seg = 40;
            for (int i = 0; i < seg; i++) {
                double p = 2 * Math.PI * i / seg, q = 2 * Math.PI * (i + 1) / seg;
                put(c, cx, y, cz, .5f, .5f, 0, 1, 0, 0xFFFFFF, false);
                put(c, cx + (float) Math.cos(q + a) * r, y, cz + (float) Math.sin(q + a) * r, .5f + (float) Math.cos(q) / 2, .5f + (float) Math.sin(q) / 2, 0, 1, 0, 0xFFFFFF, false);
                put(c, cx + (float) Math.cos(p + a) * r, y, cz + (float) Math.sin(p + a) * r, .5f + (float) Math.cos(p) / 2, .5f + (float) Math.sin(p) / 2, 0, 1, 0, 0xFFFFFF, false);
                put(c, cx, y, cz, .5f, .5f, 0, 1, 0, 0xFFFFFF, false);
            }
        }

        /** @param v -1 à 1, 0 = trait vers le haut */
        void knob(float cx, float cz, float v, int rgb) {
            cylinder(cx, cz, .0175f, 0, .005f, 16, 0x17191C);
            cylinder(cx, cz, .0135f, .005f, .021f, 16, 0x3A3E46);
            pose.pushPose();
            pose.translate(cx, 0, cz);
            pose.mulPose(Axis.YP.rotationDegrees(-135 * Math.max(-1, Math.min(1, v))));
            aim();
            box(-.0016f, .021f, -.0135f, .0016f, .0225f, -.002f, rgb, true);
            pose.popPose();
            aim();
        }

        /** Bouton de curseur centré, avec son trait de couleur. */
        void cap(float cx, float cz, float hw, float hd, int rgb, boolean across) {
            box(cx - hw, .003f, cz - hd * 1.4f, cx + hw, .016f, cz + hd * 1.4f, 0x4A4F58, false);
            if (across) box(cx - hw, .016f, cz - .0015f, cx + hw, .0168f, cz + .0015f, rgb, true);
            else box(cx - .0015f, .016f, cz - hd * 1.4f, cx + .0015f, .0168f, cz + hd * 1.4f, rgb, true);
        }
    }

    private DjBooth() {}
}
