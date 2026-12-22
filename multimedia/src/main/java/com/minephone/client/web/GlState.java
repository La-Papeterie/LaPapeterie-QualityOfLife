package com.minephone.client.web;

import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;

/**
 * Photo de l'état OpenGL du jeu, remise à la fin (try-with-resources). Entre les deux : réglages d'envoi remis à zéro
 * (un décalage laissé par un envoi d'avant ferait lire la carte graphique hors de l'image) et dessin sans mélange.
 */
final class GlState implements AutoCloseable {
    private static final int UNITS = 3;
    private static final int[] PACK = {GL33C.GL_UNPACK_ROW_LENGTH, GL33C.GL_UNPACK_ALIGNMENT, GL33C.GL_UNPACK_SKIP_ROWS, GL33C.GL_UNPACK_SKIP_PIXELS};
    private static final int[] CAPS = {GL33C.GL_BLEND, GL33C.GL_DEPTH_TEST, GL33C.GL_CULL_FACE, GL33C.GL_SCISSOR_TEST, GL33C.GL_STENCIL_TEST};

    private final int[] packed = new int[PACK.length], view = new int[4], bound = new int[UNITS], samplers = new int[UNITS];
    private final boolean[] on = new boolean[CAPS.length], mask = new boolean[4];
    private final float[] clear = new float[4];
    private final int prog, draw, read, va, active, pbo;

    GlState() {
        for (int i = 0; i < PACK.length; i++) packed[i] = GL33C.glGetInteger(PACK[i]);
        for (int i = 0; i < CAPS.length; i++) {
            on[i] = GL33C.glIsEnabled(CAPS[i]);
            GL33C.glDisable(CAPS[i]);
        }
        prog = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM);
        draw = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING);
        read = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING);
        va = GL33C.glGetInteger(GL33C.GL_VERTEX_ARRAY_BINDING);
        active = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE);
        pbo = GL33C.glGetInteger(GL33C.GL_PIXEL_UNPACK_BUFFER_BINDING);
        GL33C.glGetIntegerv(GL33C.GL_VIEWPORT, view);
        GL33C.glGetFloatv(GL33C.GL_COLOR_CLEAR_VALUE, clear);
        java.nio.ByteBuffer m = MemoryUtil.memAlloc(4);
        GL33C.glGetBooleanv(GL33C.GL_COLOR_WRITEMASK, m);
        for (int i = 0; i < 4; i++) mask[i] = m.get(i) != 0;
        MemoryUtil.memFree(m);
        for (int i = 0; i < UNITS; i++) {
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + i);
            bound[i] = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
            samplers[i] = GL33C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
            GL33C.glBindSampler(i, 0);
        }
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        GL33C.glColorMask(true, true, true, true);
        GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, 0);
        for (int p : PACK) GL33C.glPixelStorei(p, p == GL33C.GL_UNPACK_ALIGNMENT ? 1 : 0);
    }

    @Override
    public void close() {
        for (int i = 0; i < UNITS; i++) {
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + i);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, bound[i]);
            GL33C.glBindSampler(i, samplers[i]);
        }
        GL33C.glActiveTexture(active);
        GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, pbo);
        for (int i = 0; i < PACK.length; i++) GL33C.glPixelStorei(PACK[i], packed[i]);
        GL33C.glBindVertexArray(va);
        GL33C.glUseProgram(prog);
        GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, draw);
        GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, read);
        GL33C.glViewport(view[0], view[1], view[2], view[3]);
        GL33C.glClearColor(clear[0], clear[1], clear[2], clear[3]);
        GL33C.glColorMask(mask[0], mask[1], mask[2], mask[3]);
        for (int i = 0; i < CAPS.length; i++) if (on[i]) GL33C.glEnable(CAPS[i]); else GL33C.glDisable(CAPS[i]);
    }
}
