package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Une scène en 3D dans un rectangle de l'écran (pixels de fenêtre), avec sa propre caméra. */
final class Vue3D {
    private Vue3D() {}

    static void dans(float x, float y, float w, float h, Matrix4f proj, Matrix4f vue, BiConsumer<PoseStack, MultiBufferSource.BufferSource> scene) {
        var win = Minecraft.getInstance().getWindow();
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
        try {
            scene.accept(pose, buf);
            buf.endBatch();
        } finally {
            RenderSystem.disableScissor();
            RenderSystem.viewport(0, 0, win.getWidth(), win.getHeight());
            RenderSystem.setShaderFogStart(brume);
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }
}
