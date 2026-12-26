package com.cinematv.client;

import com.cinematv.block.CineSignBlock;
import com.cinematv.block.CineSignBlockEntity;
import com.cinematv.client.cinema.SignView;
import com.cinematv.client.cinema.WebImages;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Affiches et panneaux de cinéma : cadre ou caisson, pieds, image du web ou séance, sur une ou deux faces. */
public class CineSignRenderer implements BlockEntityRenderer<CineSignBlockEntity> {
    private static final ResourceLocation BLACK = tex("cinema_black"), GOLD = tex("cinema_brass"), GREY = tex("cinema_grey");
    private static final int BRIGHT = 0xF000F0;
    /** Fondu entre deux affiches (ms). */
    private static final int FADE = 700;

    private static ResourceLocation tex(String n) {
        return new ResourceLocation("multimedia", "textures/block/" + n + ".png");
    }

    public CineSignRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** Une face du panneau, avec le repère, la lumière et les tampons du moment. */
    private record Face(MultiBufferSource buf, Matrix4f m, Matrix3f n, int light, boolean lit) {
        void image(RenderType type, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int alpha) {
            VertexConsumer vc = buf.getBuffer(type);
            int l = lit ? BRIGHT : light;
            // Image allumée : normale vers le haut, sinon le jeu l'ombre comme un mur
            float ny = lit ? 1 : 0, nz = lit ? 0 : 1;
            v(vc, x0, y0, z, u0, v1, l, 0, ny, nz, alpha);
            v(vc, x1, y0, z, u1, v1, l, 0, ny, nz, alpha);
            v(vc, x1, y1, z, u1, v0, l, 0, ny, nz, alpha);
            v(vc, x0, y1, z, u0, v0, l, 0, ny, nz, alpha);
        }

        void image(ResourceLocation t, float x0, float y0, float x1, float y1, float z) {
            if (t != null) image(RenderType.entitySolid(t), x0, y0, x1, y1, z, 0, 0, 1, 1, 255);
        }

        void box(ResourceLocation t, float x0, float y0, float z0, float x1, float y1, float z1) {
            VertexConsumer c = buf.getBuffer(RenderType.entitySolid(t));
            float w = x1 - x0, h = y1 - y0, d = z1 - z0;
            q(c, 0, 0, 1, w, h, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
            q(c, 0, 0, -1, w, h, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
            q(c, 1, 0, 0, d, h, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
            q(c, -1, 0, 0, d, h, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
            q(c, 0, 1, 0, w, d, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
            q(c, 0, -1, 0, w, d, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        }

        private void q(VertexConsumer c, float nx, float ny, float nz, float u, float w, float... p) {
            for (int i = 0; i < 4; i++) v(c, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], i == 1 || i == 2 ? u : 0, i < 2 ? w : 0, light, nx, ny, nz, 255);
        }

        private void v(VertexConsumer c, float x, float y, float z, float u, float w, int l, float nx, float ny, float nz, int a) {
            c.vertex(m, x, y, z).color(255, 255, 255, a).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l).normal(n, nx, ny, nz).endVertex();
        }
    }

    @Override
    public void render(CineSignBlockEntity e, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        boolean board = e.kind() == CineSignBlock.Kind.BOARD, lit = board || e.style == CineSignBlockEntity.LIGHTBOX, free = e.free();
        float w = e.width / 2f, h = e.height / 2f, x0 = e.dx / 2f - w / 2, y0 = e.dy / 2f + e.legs / 2f, x1 = x0 + w, y1 = y0 + h;
        float thick = e.style == CineSignBlockEntity.LIGHTBOX ? 0.16f : board ? 0.08f : e.style == CineSignBlockEntity.BARE ? 0.02f : 0.06f;
        if (free) thick = Math.max(thick, 0.12f);
        float back = free ? -thick / 2 : -0.5f + 0.002f, front = back + thick;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-e.getBlockState().getValue(CineSignBlock.FACING).toYRot()));
        Face f = new Face(buf, pose.last().pose(), pose.last().normal(), light, lit);
        f.box(e.style == CineSignBlockEntity.GOLD ? GOLD : e.style == CineSignBlockEntity.LIGHTBOX ? GREY : BLACK, x0, y0, back, x1, y1, front);
        if (e.legs > 0) {
            float base = e.dy / 2f, r = Math.min(0.09f, w * 0.12f), in = Math.min(w * 0.14f, 0.5f);
            for (float x : w <= 0.75f ? new float[]{(x0 + x1) / 2} : new float[]{x0 + in, x1 - in}) {
                f.box(GREY, x - r, base, -r, x + r, y0, r);
                f.box(BLACK, x - r * 2.4f, base, -r * 2.4f, x + r * 2.4f, base + 0.04f, r * 2.4f);
            }
        }
        float rim = e.style == CineSignBlockEntity.BARE ? 0 : Math.min(0.06f, Math.min(w, h) * 0.06f), z = front + 0.004f;
        content(e, f, board, x0 + rim, y0 + rim, x1 - rim, y1 - rim, z);
        if (e.both) {
            pose.mulPose(Axis.YP.rotationDegrees(180));
            content(e, new Face(buf, pose.last().pose(), pose.last().normal(), light, lit), board, -x1 + rim, y0 + rim, -x0 - rim, y1 - rim, z);
        }
        pose.popPose();
    }

    private static void content(CineSignBlockEntity e, Face f, boolean board, float x0, float y0, float x1, float y1, float z) {
        SignView v = SignView.of(e);
        float w = x1 - x0, h = y1 - y0;
        if (board) {
            f.image(v.board(e, w, h), x0, y0, x1, y1, z);
            WebImages.Entry img = SignView.poster(e);
            if (img != null) {
                float[] p = SignView.posterAt(img, w, h);
                f.image(img.texture(), x0 + p[0], y1 - p[1] - p[3], x0 + p[0] + p[2], y1 - p[1], z + 0.003f);
            }
            return;
        }
        if (!e.text.isEmpty()) {
            float b = Math.min(h * 0.14f, w * 0.2f);
            f.image(v.band(w, b, e.text, f.lit), x0, y1 - b, x1, y1, z);
            y1 -= b;
            h -= b;
        }
        int n = e.urls.size();
        if (n == 0) {
            f.image(v.message(0, w, h, "Affiche", "Clic droit pour choisir une image"), x0, y0, x1, y1, z);
            return;
        }
        if (e.side) {
            float gap = Math.min(0.06f, w * 0.02f), c = (w - gap * (n - 1)) / n;
            for (int i = 0; i < n; i++) poster(e, f, v, i, x0 + i * (c + gap), y0, x0 + i * (c + gap) + c, y1, z, 255);
            return;
        }
        long t = System.currentTimeMillis(), step = e.every * 1000L;
        int now = (int) (t / step % n), in = (int) (t % step);
        poster(e, f, v, now, x0, y0, x1, y1, z, 255);
        if (n > 1 && step - in < FADE) poster(e, f, v, (now + 1) % n, x0, y0, x1, y1, z + 0.002f, Math.max(8, 255 - (int) (255 * (step - in) / FADE)));
        else if (n > 1) WebImages.get(e.urls.get((now + 1) % n)); // prête avant son tour
    }

    private static void poster(CineSignBlockEntity e, Face f, SignView v, int i, float x0, float y0, float x1, float y1, float z, int alpha) {
        WebImages.Entry img = WebImages.get(e.urls.get(i));
        ResourceLocation t = img.texture();
        float w = x1 - x0, h = y1 - y0;
        if (t == null) {
            String err = img.error();
            if (alpha == 255) f.image(v.message(i, w, h, err == null ? "Chargement" : "Affiche", err == null ? "Image en cours de téléchargement" : err), x0, y0, x1, y1, z);
            return;
        }
        RenderType type = alpha == 255 ? RenderType.entitySolid(t) : RenderType.entityTranslucent(t);
        float want = w / h, has = img.width() / (float) img.height();
        if (e.cover) {
            float cu = has > want ? (1 - want / has) / 2 : 0, cv = has < want ? (1 - has / want) / 2 : 0;
            f.image(type, x0, y0, x1, y1, z, cu, cv, 1 - cu, 1 - cv, alpha);
        } else {
            float iw = Math.min(w, h * has), ih = Math.min(h, w / has), cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
            if (alpha == 255) f.box(BLACK, x0, y0, z - 0.003f, x1, y1, z - 0.002f);
            f.image(type, cx - iw / 2, cy - ih / 2, cx + iw / 2, cy + ih / 2, z, 0, 0, 1, 1, alpha);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(CineSignBlockEntity e) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
