package com.minephone.client;

import com.minephone.MinePhone;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Caméra avant du téléphone tenu en main, sans toucher à la vue du joueur : on dessine à part les personnes devant l'objectif
 * (avec leur corps, leurs vêtements et leurs emotes) sur un décor flou, comme le mode Portrait d'un iPhone.
 * Le décor est relevé au rayon autour du joueur, quelques points par image : le monde n'est jamais dessiné deux fois.
 */
final class Selfie {
    private Selfie() {}

    private static final int GW = 20, GH = 40, RAYS = 48;
    private static final double FAR = 28, NEAR_PEOPLE = 7;
    static final float FOV = 62;
    private static final ResourceLocation BACK = new ResourceLocation(MinePhone.MODID, "dynamic/facetime_back");
    private static final float[] SMOOTH = new float[GW * GH * 3];
    private static DynamicTexture back;
    private static int cursor;
    private static boolean filled;

    /** L'objectif est en train de filmer : le joueur ne doit pas avoir le téléphone devant lui. */
    static boolean filming;

    static void reset() {
        filled = false;
    }

    /** Dessine l'image dans {@code out}. {@code lens} : {x, y, z, lacet, tangage} de l'objectif. */
    static void render(RenderTarget out, double[] lens, float pt) {
        Minecraft mc = Minecraft.getInstance();
        scan(mc, lens, (float) out.width / out.height);
        out.bindWrite(true);
        RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        VertexSorting sort = RenderSystem.getVertexSorting();
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        float[] fog = {RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd()};
        var people = mc.getEntityRenderDispatcher();
        try {
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, 1, 0, 1, -1, 1), VertexSorting.ORTHOGRAPHIC_Z);
            backdrop();
            RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective(FOV * Mth.DEG_TO_RAD, (float) out.width / out.height, 0.05f, 64), VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.enableDepthTest();
            PoseStack ps = new PoseStack();
            ps.mulPose(Axis.XP.rotationDegrees((float) lens[4]));
            ps.mulPose(Axis.YP.rotationDegrees((float) lens[3] + 180));
            Lighting.setupLevel(ps.last().pose());
            var buffers = mc.renderBuffers().bufferSource();
            buffers.endBatch();
            people.setRenderShadow(false);
            filming = true;
            Vec3 at = new Vec3(lens[0], lens[1], lens[2]);
            for (Entity e : mc.level.getEntities((Entity) null, mc.player.getBoundingBox().inflate(NEAR_PEOPLE), x -> x instanceof LivingEntity && !x.isInvisible())) {
                double x = Mth.lerp(pt, e.xOld, e.getX()) - at.x, y = Mth.lerp(pt, e.yOld, e.getY()) - at.y, z = Mth.lerp(pt, e.zOld, e.getZ()) - at.z;
                people.render(e, x, y, z, Mth.lerp(pt, e.yRotO, e.getYRot()), pt, ps, buffers, people.getPackedLightCoords(e, pt));
            }
            buffers.endBatch();
        } finally {
            filming = false;
            people.setRenderShadow(true);
            RenderSystem.setShaderFogStart(fog[0]);
            RenderSystem.setShaderFogEnd(fog[1]);
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, sort);
            Lighting.setupFor3DItems();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static void backdrop() {
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, BACK);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        // bords de l'image à mi-point : le lissage de la carte graphique fait le flou
        float u = 0.5f / GW, v = 0.5f / GH;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(0, 0, 0).uv(u, 1 - v).endVertex();
        b.vertex(1, 0, 0).uv(1 - u, 1 - v).endVertex();
        b.vertex(1, 1, 0).uv(1 - u, v).endVertex();
        b.vertex(0, 1, 0).uv(u, v).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    // ------------------------------------------------ décor

    private static void scan(Minecraft mc, double[] lens, float ratio) {
        if (back == null) {
            back = new DynamicTexture(GW, GH, false);
            back.setFilter(true, false);
            mc.getTextureManager().register(BACK, back);
        }
        Vec3 from = new Vec3(lens[0], lens[1], lens[2]);
        float th = (float) Math.tan(FOV / 2 * Mth.DEG_TO_RAD), tw = th * ratio;
        Vec3 fwd = Vec3.directionFromRotation((float) lens[4], (float) lens[3]), up = Vec3.directionFromRotation((float) lens[4] - 90, (float) lens[3]), right = fwd.cross(up);
        int n = filled ? RAYS : GW * GH;
        float mix = filled ? 0.35f : 1;
        Vec3 sky = mc.level.getSkyColor(from, 1);
        for (int k = 0; k < n; k++) {
            int i = cursor = (cursor + 367) % (GW * GH); // pas premier avec la taille : tous les points y passent, dispersés
            float sx = ((i % GW + 0.5f) / GW * 2 - 1) * tw, sy = (1 - (i / GW + 0.5f) / GH * 2) * th;
            float[] c = sample(mc, from, fwd.add(right.scale(sx)).add(up.scale(sy)).normalize(), sky);
            for (int a = 0; a < 3; a++) SMOOTH[i * 3 + a] += (c[a] - SMOOTH[i * 3 + a]) * mix;
        }
        filled = true;
        NativeImage img = back.getPixels();
        for (int i = 0; i < GW * GH; i++)
            img.setPixelRGBA(i % GW, i / GW, 0xFF000000 | b(SMOOTH[i * 3 + 2]) << 16 | b(SMOOTH[i * 3 + 1]) << 8 | b(SMOOTH[i * 3]));
        back.upload();
    }

    private static int b(float v) { return Mth.clamp((int) (v * 255), 0, 255); }

    /** Couleur du bloc touché, assombrie selon la face et la lumière ; le ciel sinon. */
    private static float[] sample(Minecraft mc, Vec3 from, Vec3 dir, Vec3 sky) {
        var hit = mc.level.clip(new ClipContext(from, from.add(dir.scale(FAR)), ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, mc.player));
        MapColor color = MapColor.NONE;
        if (hit.getType() != HitResult.Type.MISS) color = mc.level.getBlockState(hit.getBlockPos()).getMapColor(mc.level, hit.getBlockPos());
        float haze = 0.25f + 0.35f * (float) Math.max(0, 1 - Math.abs(dir.y) * 2); // horizon plus clair
        float day = Math.max(0.12f, (float) sky.y);
        if (hit.getType() == HitResult.Type.MISS)
            return new float[]{Mth.lerp(haze, (float) sky.x, day), Mth.lerp(haze, (float) sky.y, day), Mth.lerp(haze, (float) sky.z, day)};
        int rgb = color == MapColor.NONE ? 0x9A9A9A : color.col;
        Direction f = hit.getDirection();
        BlockPos open = hit.getBlockPos().relative(f);
        float light = Math.max(mc.level.getBrightness(LightLayer.BLOCK, open), (mc.level.getBrightness(LightLayer.SKY, open) - mc.level.getSkyDarken()) * 1f) / 15f;
        float k = (f == Direction.UP ? 1f : f == Direction.DOWN ? 0.55f : f.getAxis() == Direction.Axis.Z ? 0.82f : 0.68f) * (0.1f + 0.9f * Mth.clamp(light, 0, 1));
        return new float[]{(rgb >> 16 & 255) / 255f * k, (rgb >> 8 & 255) / 255f * k, (rgb & 255) / 255f * k};
    }
}
