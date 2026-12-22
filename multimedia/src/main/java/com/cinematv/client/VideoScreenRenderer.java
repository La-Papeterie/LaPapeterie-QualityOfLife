package com.cinematv.client;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlock;
import com.cinematv.block.VideoScreenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Image de la platine VIDÉO (C) de la table DJ liée, à la taille choisie. */
public class VideoScreenRenderer implements BlockEntityRenderer<VideoScreenBlockEntity> {
    private static final ResourceLocation OFF = new ResourceLocation("minecraft", "textures/block/black_concrete.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final double AUTO_RANGE = 48;

    public VideoScreenRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** Source affichée : la salle de cinéma liée, sinon la platine choisie de la table DJ. */
    private static com.cinematv.block.BrowserHost source(VideoScreenBlockEntity be) {
        if (be.booth != null && be.getLevel() != null && be.getLevel().getBlockEntity(be.booth) instanceof ClubDeviceBlockEntity pc && pc.cinema != null)
            return pc.onScreen();
        ClubDeviceBlockEntity dj = booth(be);
        return dj == null ? null : dj.decks[dj.screenDeck];
    }

    /** Table source : celle choisie, sinon la plus proche (recherchée toutes les 2 s). */
    static ClubDeviceBlockEntity booth(VideoScreenBlockEntity be) {
        var level = be.getLevel();
        if (level == null) return null;
        BlockPos p = be.booth;
        if (p == null) {
            long t = level.getGameTime();
            if (t >= be.nextAutoCheck) {
                be.nextAutoCheck = t + 40;
                double best = AUTO_RANGE * AUTO_RANGE;
                be.autoBooth = null;
                for (BlockPos d : ClubDeviceBlockEntity.CLIENT_DJ) {
                    double dist = d.distSqr(be.getBlockPos());
                    if (dist < best) {
                        best = dist;
                        be.autoBooth = d;
                    }
                }
            }
            p = be.autoBooth;
        }
        if (p == null) return null;
        return level.getBlockEntity(p) instanceof ClubDeviceBlockEntity dj && dj.kind() == ClubDeviceBlock.Kind.DJ_BOOTH ? dj : null;
    }

    @Override
    public void render(VideoScreenBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = be.getBlockState().getValue(ScreenBlock.FACING);
        float w = be.width, h = be.height;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        com.cinematv.block.BrowserHost src = source(be);
        ResourceLocation tex = src == null ? null : ScreenRenderer.texture(src);
        float front = -0.5f + 2 / 16f + 0.003f, back = -0.5f - 0.003f;
        BrowserManager.Entry e = src == null || tex == null ? null : BrowserManager.get().request(src);
        if (e != null) e.browser.getRenderer().look(be.look);
        if (be.arc() > 0) {
            curved(be, m, n, buffers, tex, light);
            if (e != null) glow(be, m, n, buffers, e, back);
            pose.popPose();
            return;
        }
        if (e != null) glow(be, m, n, buffers, e, back);
        float x0 = -w / 2, x1 = w / 2;
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(tex != null ? tex : OFF));
        int l = tex != null ? FULL_BRIGHT : light;
        vertex(vc, m, n, x0, 0, front, 0, 1, l, 1);
        vertex(vc, m, n, x1, 0, front, 1, 1, l, 1);
        vertex(vc, m, n, x1, h, front, 1, 0, l, 1);
        vertex(vc, m, n, x0, h, front, 0, 0, l, 1);
        VertexConsumer bc = buffers.getBuffer(RenderType.entitySolid(OFF));
        vertex(bc, m, n, x0, h, back, 0, 0, light, -1);
        vertex(bc, m, n, x1, h, back, 1, 0, light, -1);
        vertex(bc, m, n, x1, 0, back, 1, 1, light, -1);
        vertex(bc, m, n, x0, 0, back, 0, 1, light, -1);
        pose.popPose();
    }

    /** Point de l'arc à la fraction {@code u} (0 = bord gauche) : {x, avancée vers le public}. */
    public static float[] arc(VideoScreenBlockEntity be, float u) {
        float a = be.arc(), x = (u - 0.5f) * be.width;
        if (a <= 0) return new float[]{x, 0};
        float r = be.width / a, p = (u - 0.5f) * a;
        return new float[]{(float) Math.sin(p) * r, (1 - (float) Math.cos(p)) * r};
    }

    private static void curved(VideoScreenBlockEntity be, Matrix4f m, Matrix3f n, MultiBufferSource buffers, ResourceLocation tex, int light) {
        int seg = Math.max(16, be.width * 2);
        float h = be.height, front = -0.5f + 2 / 16f + 0.003f, back = -0.5f - 0.003f, rim = 0.09f;
        int l = tex != null ? FULL_BRIGHT : light;
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(tex != null ? tex : OFF));
        float[] a = arc(be, 0);
        for (int i = 0; i < seg; i++) {
            float u0 = i / (float) seg, u1 = (i + 1f) / seg;
            float[] b = arc(be, u1);
            vertex(vc, m, n, a[0], 0, front + a[1], u0, 1, l, 1);
            vertex(vc, m, n, b[0], 0, front + b[1], u1, 1, l, 1);
            vertex(vc, m, n, b[0], h, front + b[1], u1, 0, l, 1);
            vertex(vc, m, n, a[0], h, front + a[1], u0, 0, l, 1);
            a = b;
        }
        // Cadre fin et dos noirs
        VertexConsumer bc = buffers.getBuffer(RenderType.entitySolid(OFF));
        a = arc(be, 0);
        for (int i = 0; i < seg; i++) {
            float[] b = arc(be, (i + 1f) / seg);
            float af = front + a[1] + 0.02f, bf = front + b[1] + 0.02f, ab = back + a[1], bb = back + b[1];
            for (float y : new float[]{-rim, h}) {
                quad(bc, m, n, light, a[0], y, af, b[0], y, bf, b[0], y + rim, bf, a[0], y + rim, af); // devant
                float edge = y < 0 ? y : y + rim;
                if (y < 0) quad(bc, m, n, light, a[0], edge, ab, b[0], edge, bb, b[0], edge, bf, a[0], edge, af);
                else quad(bc, m, n, light, a[0], edge, af, b[0], edge, bf, b[0], edge, bb, a[0], edge, ab);
            }
            quad(bc, m, n, light, a[0], h + rim, ab, b[0], h + rim, bb, b[0], -rim, bb, a[0], -rim, ab); // dos
            a = b;
        }
        for (int s = 0; s < 2; s++) { // montants des deux bords
            float[] e = arc(be, s);
            float d = s == 0 ? -rim : rim, x0 = Math.min(e[0], e[0] + d), x1 = Math.max(e[0], e[0] + d), f = front + e[1] + 0.02f, k = back + e[1];
            quad(bc, m, n, light, x0, -rim, f, x1, -rim, f, x1, h + rim, f, x0, h + rim, f);
            quad(bc, m, n, light, x0, h + rim, k, x1, h + rim, k, x1, -rim, k, x0, -rim, k);
            float x = e[0] + d;
            if (s == 0) quad(bc, m, n, light, x, -rim, k, x, -rim, f, x, h + rim, f, x, h + rim, k);
            else quad(bc, m, n, light, x, -rim, f, x, -rim, k, x, h + rim, k, x, h + rim, f);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, float... p) {
        for (int i = 0; i < 4; i++) vertex(vc, m, n, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], i == 1 || i == 2 ? 1 : 0, i < 2 ? 1 : 0, light, 1);
    }

    /** Lueur additive sur le mur derrière l'écran : 1,5 fois sa taille (voir le nuanceur GLOW). */
    private static void glow(VideoScreenBlockEntity be, Matrix4f m, Matrix3f n, MultiBufferSource buffers, BrowserManager.Entry e, float back) {
        if (be.look.glow() <= 0 || e.glow == null || e.browser.getRenderer().glowId() == 0) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(e.glow));
        float x = be.width * 0.75f, y0 = -be.height * 0.25f, y1 = be.height * 1.25f, z = back + 0.012f;
        vertex(vc, m, n, -x, y0, z, 0, 1, FULL_BRIGHT, 1);
        vertex(vc, m, n, x, y0, z, 1, 1, FULL_BRIGHT, 1);
        vertex(vc, m, n, x, y1, z, 1, 0, FULL_BRIGHT, 1);
        vertex(vc, m, n, -x, y1, z, 0, 0, FULL_BRIGHT, 1);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                               float u, float v, int light, float nz) {
        // Image allumée : normale vers le haut, sinon le jeu l'ombre comme un mur (26 % en moins, 50 % face à l'est ou à l'ouest)
        boolean lit = light == FULL_BRIGHT;
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, lit ? 1 : 0, lit ? 0 : nz).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(VideoScreenBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
