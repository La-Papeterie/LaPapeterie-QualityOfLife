package com.cinematv.client;

import com.cinematv.block.CinemaDeviceBlock;
import com.cinematv.block.CinemaDeviceBlockEntity;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.TvBlock;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.client.cinema.CinemaClient;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lumières de la salle (lueur lissée entre deux paliers de la vraie lumière), faisceau du projecteur et rideau.
 * Repère : celui du modèle tourné vers le nord (l'avant est vers -Z), centré sur le bloc.
 */
public class CinemaDeviceRenderer implements BlockEntityRenderer<CinemaDeviceBlockEntity> {
    private static final ResourceLocation VELVET = new ResourceLocation("multimedia", "textures/block/cinema_curtain.png");
    private static final float PX = 1 / 16f;
    private static final float CURTAIN_SECONDS = 6;

    public CinemaDeviceRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CinemaDeviceBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var st = be.getBlockState();
        if (!(st.getBlock() instanceof CinemaDeviceBlock b) || be.getLevel() == null) return;
        float target = st.getValue(CinemaDeviceBlock.LEVEL) / 15f;
        long now = System.nanoTime();
        float dt = be.shown < 0 ? 1000 : Math.min(0.2f, (now - be.shownAt) / 1e9f);
        be.shownAt = now;
        if (be.shown < 0) be.shown = target;
        else if (b.kind == CinemaDeviceBlock.Kind.CURTAIN) be.shown += Math.max(-dt / CURTAIN_SECONDS, Math.min(dt / CURTAIN_SECONDS, target - be.shown));
        else be.shown += (target - be.shown) * (1 - (float) Math.exp(-dt / 0.3));
        float v = be.shown;

        Fx.beginClip(be.getLevel(), be.getBlockPos(), pose.last().pose());
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - st.getValue(CinemaDeviceBlock.FACING).toYRot()));
        try {
            switch (b.kind) {
                case CURTAIN -> curtain(be, v, pose, buffers, light);
                case PROJECTOR -> {
                    if (v > 0.01f) projector(be, v, pose, buffers);
                }
                default -> {
                    if (v > 0.01f) lamp(b.kind, be, st.getValue(CinemaDeviceBlock.BASE), v, pose, buffers.getBuffer(ModRenderTypes.glow()));
                }
            }
        } finally {
            pose.popPose();
            Fx.endClip();
        }
    }

    // ------------------------------------------------------------------ lumières

    private static void lamp(CinemaDeviceBlock.Kind kind, CinemaDeviceBlockEntity be, int base, float v, PoseStack pose, VertexConsumer vc) {
        Matrix4f m = pose.last().pose();
        float r = (be.rgb >> 16 & 255) / 255f, g = (be.rgb >> 8 & 255) / 255f, b = (be.rgb & 255) / 255f;
        switch (kind) {
            case LED_STEP -> {
                if (base == 0) strip(vc, m, 0.7f * PX - 0.5f, 1.2f * PX - 0.5f, -0.5f, r, g, b, v, 0);
                else {
                    strip(vc, m, -8 * PX - 0.5f - 1.6f * PX, -8 * PX - 0.5f - 0.5f * PX, -0.5f - 1.05f * PX, r, g, b, v, 0.5f);
                    if (base == 2) strip(vc, m, -1.6f * PX - 0.5f, -0.5f * PX - 0.5f, -1.05f * PX, r, g, b, v, 0.5f);
                }
            }
            case LED_CORNICE -> {
                float y = 13.6f * PX - 0.5f, wall = 0.5f - 0.004f;
                // ruban caché dans la corniche, puis lueur sur le mur et le plafond
                Fx.quad(vc, m, -0.5f, y, 0.5f - 2.6f * PX, 0.5f, y, 0.5f - 2.6f * PX, 0.5f, y, 0.5f - 1.2f * PX, -0.5f, y, 0.5f - 1.2f * PX, r, g, b, v, v);
                Fx.quad(vc, m, -0.5f, y, wall, 0.5f, y, wall, 0.5f, 0.5f, wall, -0.5f, 0.5f, wall, r, g, b, 0.75f * v, 0.55f * v);
                Fx.quad(vc, m, -0.5f, 0.495f, 0.5f, 0.5f, 0.495f, 0.5f, 0.5f, 0.495f, -0.7f, -0.5f, 0.495f, -0.7f, r, g, b, 0.5f * v, 0);
                Fx.quad(vc, m, -0.5f, 9 * PX - 0.5f, wall, 0.5f, 9 * PX - 0.5f, wall, 0.5f, -0.9f, wall, -0.5f, -0.9f, wall, r, g, b, 0.16f * v, 0);
            }
            case SCONCE -> {
                float wall = 0.5f - 0.004f, z = 0.5f - 3 * PX;
                for (int s = -1; s <= 1; s += 2) {
                    float y0 = s > 0 ? 14 * PX - 0.5f : 3 * PX - 0.5f, y1 = y0 + s * 1.15f;
                    // éventail doux sur le mur : plusieurs couches de plus en plus larges
                    for (int k = 0; k < 4; k++) {
                        float w0 = 0.1f + k * 0.035f, w1 = 0.26f + k * 0.17f;
                        Fx.quad(vc, m, -w0, y0, wall, w0, y0, wall, w1, y1, wall, -w1, y1, wall, r, g, b, 0.24f * v, 0);
                    }
                    Fx.disc(vc, m, 0, y0 + s * 0.004f, z, 0.2f, r, g, b, v, 0, 1, 0);
                }
                Fx.glow(vc, m, 0, 8.5f * PX - 0.5f, z, 0.45f, be.rgb, 0.25f * v);
            }
            case DOWNLIGHT -> {
                float y = 14.6f * PX - 0.5f;
                Fx.disc(vc, m, 0, y, 0, 0.21f, r, g, b, v, 0, 1, 0);
                Fx.disc(vc, m, 0, y - 0.004f, 0, 0.14f, 1, 1, 1, 0.6f * v, 0, 1, 0);
                Fx.cone(vc, pose, 0, y, 0, 0, -1, 0, 9, 0.16f, 1.9f, be.rgb, 0.07f * v, 20);
            }
            default -> {}
        }
    }

    /** Ruban d'une marche entre y0 et y1, face à la descente, avec sa lueur vers le bas et sur le giron. {@code down} : contremarche éclairée. */
    private static void strip(VertexConsumer vc, Matrix4f m, float y0, float y1, float z, float r, float g, float b, float v, float down) {
        float f = z - 0.004f;
        Fx.quad(vc, m, -0.48f, y0, f, 0.48f, y0, f, 0.48f, y1, f, -0.48f, y1, f, r, g, b, v, v);
        if (down > 0) {
            Fx.quad(vc, m, -0.5f, y0, z + 0.06f, 0.5f, y0, z + 0.06f, 0.5f, y0 - 0.38f, z + 0.06f, -0.5f, y0 - 0.38f, z + 0.06f, r, g, b, 0.5f * v, 0.06f * v);
            float floor = y1 - 0.5f + 0.5f * PX + 0.006f;
            Fx.quad(vc, m, -0.5f, floor, z + 0.05f, 0.5f, floor, z + 0.05f, 0.5f, floor, z - 0.5f, -0.5f, floor, z - 0.5f, r, g, b, 0.4f * v, 0);
        } else {
            float floor = -0.5f + 0.006f;
            Fx.quad(vc, m, -0.5f, floor, z, 0.5f, floor, z, 0.5f, floor, z - 0.6f, -0.5f, floor, z - 0.6f, r, g, b, 0.45f * v, 0);
        }
    }

    // ------------------------------------------------------------------ projecteur

    private static void projector(CinemaDeviceBlockEntity be, float v, PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer vc = buffers.getBuffer(ModRenderTypes.glow());
        Matrix4f m = pose.last().pose();
        float ly = 10.5f * PX - 0.5f, lz = -0.5f - 0.02f;
        // Scintillement léger, comme une vraie lampe
        float t = (System.currentTimeMillis() % 100_000) / 1000f;
        v *= 0.9f + 0.1f * (float) (Math.sin(t * 9) * Math.sin(t * 23));
        Fx.disc(vc, m, 0, ly, lz, 0.2f, 0.92f, 0.96f, 1, v, 0, 0, 1);
        Vector3f[] c = screenCorners(be);
        if (c == null) {
            Fx.cone(vc, pose, 0, ly, lz, 0, 0, -1, 14, 0.08f, 2.4f, 0xEAF2FF, 0.1f * v, 16);
            return;
        }
        // Pyramide de lumière jusqu'aux quatre coins de l'écran, plus visible près de la lentille
        Matrix4f back = new Matrix4f().rotateY((float) Math.toRadians(180 - be.getBlockState().getValue(CinemaDeviceBlock.FACING).toYRot())).invert();
        for (Vector3f p : c) back.transformPosition(p);
        for (int layer = 0; layer < 3; layer++) {
            float k = 1 - layer * 0.28f;
            Vector3f mid = new Vector3f();
            for (Vector3f p : c) mid.add(p);
            mid.div(4);
            for (int i = 0; i < 4; i++) {
                Vector3f a = new Vector3f(c[i]).sub(mid).mul(k).add(mid), b = new Vector3f(c[(i + 1) % 4]).sub(mid).mul(k).add(mid);
                Fx.quad(vc, m, 0, ly, lz, 0, ly, lz, b.x, b.y, b.z, a.x, a.y, a.z, 0.9f, 0.95f, 1, 0.085f * v, 0.012f * v);
            }
        }
    }

    /** Coins de l'image de l'écran de la salle, par rapport au centre du bloc (axes du monde), ou null. */
    private static Vector3f[] screenCorners(CinemaDeviceBlockEntity be) {
        BlockPos s = target(be);
        if (s == null) return null;
        var x = be.getLevel().getBlockEntity(s);
        float w, h, y0 = 0, ahead = 0;
        if (x instanceof VideoScreenBlockEntity q) {
            float[] edge = VideoScreenRenderer.arc(q, 1); // écran courbé : ses bords avancent
            w = edge[0] * 2;
            h = q.height;
            ahead = edge[1];
        } else if (x instanceof ScreenBlockEntity q) {
            TvBlock tv = q.getBlockState().getBlock() instanceof TvBlock t ? t : null;
            w = tv != null ? tv.screenW() : q.getWidth();
            h = tv != null ? tv.screenH() : q.getHeight();
            if (tv != null) y0 = tv.screenY0();
        } else return null;
        Direction f = x.getBlockState().getValue(HorizontalDirectionalBlock.FACING), side = f.getClockWise();
        BlockPos p = be.getBlockPos();
        float cx = s.getX() - p.getX() - f.getStepX() * 0.35f, cy = s.getY() - p.getY() - 0.5f + y0, cz = s.getZ() - p.getZ() - f.getStepZ() * 0.35f;
        Vector3f[] c = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            float a = (i == 0 || i == 3 ? -0.5f : 0.5f) * w, up = i < 2 ? 0 : h;
            c[i] = new Vector3f(cx + side.getStepX() * a + f.getStepX() * ahead, cy + up, cz + side.getStepZ() * a + f.getStepZ() * ahead);
        }
        return c;
    }

    /** Écran de la salle reliée. */
    private static BlockPos target(CinemaDeviceBlockEntity be) {
        long t = be.getLevel().getGameTime();
        if (t >= be.nextScreenCheck) {
            be.nextScreenCheck = t + 40;
            be.screen = be.room == null ? null : CinemaClient.screen(be.room);
        }
        return be.screen;
    }

    // ------------------------------------------------------------------ rideau

    private static void curtain(CinemaDeviceBlockEntity be, float v, PoseStack pose, MultiBufferSource buffers, int light) {
        float w = be.width, h = be.height;
        if (w == 0 || h == 0) { // taille de l'écran de la salle, avec une marge
            float sw = 8, sh = 4.5f;
            BlockPos s = target(be);
            if (s != null) {
                var x = be.getLevel().getBlockEntity(s);
                if (x instanceof VideoScreenBlockEntity q) { sw = q.width; sh = q.height; }
                else if (x instanceof ScreenBlockEntity q) { sw = q.getWidth(); sh = q.getHeight(); }
            }
            if (w == 0) w = sw + 1.5f;
            if (h == 0) h = sh + 0.6f;
        }
        float open = v * v * (3 - 2 * v);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(VELVET));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int folds = Math.max(3, Math.round(w * 1.6f)), seg = 4;
        float half = w / 2, width = half * (1 - 0.84f * open) + 0.12f * (1 - open); // les deux pans se recouvrent un peu fermés
        float depth = 0.05f + 0.13f * open;
        for (int side = -1; side <= 1; side += 2) {
            float px = 0, pz = 0, pl = 0;
            for (int i = 0; i <= folds * seg; i++) {
                double a = i * 2 * Math.PI / seg;
                float x = side * (half - width * i / (folds * seg)), z = (float) Math.sin(a) * depth + side * 0.015f, shade = 0.62f + 0.38f * (float) Math.cos(a + 0.6);
                if (i > 0) {
                    float u0 = (i - 1) / (float) seg * 0.5f, u1 = i / (float) seg * 0.5f;
                    face(vc, m, n, px, -0.5f, pz, x, h - 0.5f, z, u0, u1, h * 0.5f, pl, shade, light);
                }
                px = x;
                pz = z;
                pl = shade;
            }
        }
        // Cantonnière : bandeau plissé fixe en haut, devant les pans
        int vf = Math.max(4, Math.round(w * 2.2f)) * seg;
        float px = 0, pz = 0, pl = 0, pb = 0;
        for (int i = 0; i <= vf; i++) {
            double a = i * 2 * Math.PI / seg;
            float x = -half - 0.15f + (w + 0.3f) * i / vf, z = -0.26f + (float) Math.sin(a) * 0.035f, l = 0.6f + 0.36f * (float) Math.cos(a + 0.6);
            float drop = 0.55f + 0.16f * (float) Math.abs(Math.sin(Math.PI * i / vf * Math.max(2, Math.round(w / 1.6f)))); // festons
            if (i > 0) {
                quad(vc, m, n, px, h - pb, pz, x, h - drop, z, x, h, z, px, h, pz, (i - 1) / (float) seg * 0.5f, i / (float) seg * 0.5f, 0.35f, pl, l, light);
            }
            px = x;
            pz = z;
            pl = l;
            pb = drop;
        }
    }

    private static void face(VertexConsumer vc, Matrix4f m, Matrix3f n, float x0, float y0, float z0, float x1, float y1, float z1,
                             float u0, float u1, float v, float l0, float l1, int light) {
        quad(vc, m, n, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, u0, u1, v, l0, l1, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, float u0, float u1, float v, float l0, float l1, int light) {
        vertex(vc, m, n, ax, ay, az, u0, v, l0, light);
        vertex(vc, m, n, bx, by, bz, u1, v, l1, light);
        vertex(vc, m, n, cx, cy, cz, u1, 0, l1, light);
        vertex(vc, m, n, dx, dy, dz, u0, 0, l0, light);
    }

    /** Ombre des plis dans la couleur ; normale vers le haut pour que le jeu n'en ajoute pas une deuxième. */
    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float l, int light) {
        vc.vertex(m, x, y, z).color(l, l, l, 1).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(CinemaDeviceBlockEntity be) {
        var k = be.kind();
        return k == CinemaDeviceBlock.Kind.CURTAIN || k == CinemaDeviceBlock.Kind.PROJECTOR;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
