package com.minephone.client.web;

import com.minephone.MinePhone;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;

/**
 * Texture d'une page ou d'une vidéo, lissée à toutes les distances (mipmaps). Une image brute (YUV) est convertie
 * par la carte graphique ; l'état OpenGL du jeu est remis comme il était. Fil de rendu seulement.
 */
final class VideoSurface {
    private static final String VERT = """
            #version 150
            out vec2 uv;
            void main() { vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); uv = p; gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); }
            """, FRAG = """
            #version 150
            in vec2 uv; out vec4 color;
            uniform sampler2D ty; uniform sampler2D tu; uniform sampler2D tv; uniform int nv12; uniform int hd; uniform int full;
            void main() {
              float y = texture(ty, uv).r;
              vec2 c = nv12 == 1 ? texture(tu, uv).rg : vec2(texture(tu, uv).r, texture(tv, uv).r);
              c -= 128.0 / 255.0;
              if (full == 0) { y = (y - 16.0 / 255.0) * 255.0 / 219.0; c *= 255.0 / 224.0; }
              vec3 rgb = hd == 1 ? vec3(y + 1.5748 * c.y, y - 0.1873 * c.x - 0.4681 * c.y, y + 1.8556 * c.x)
                                 : vec3(y + 1.402 * c.y, y - 0.3441 * c.x - 0.7141 * c.y, y + 1.772 * c.x);
              color = vec4(clamp(rgb, 0.0, 1.0), 1.0);
            }
            """;
    private static int program, vao;
    private static boolean broken;

    private int tex, fbo, w, h;
    private final int[] planes = new int[3], pw = new int[3], ph = new int[3];

    int id() {
        if (tex == 0) {
            allocate(1, 1);
            java.nio.ByteBuffer black = MemoryUtil.memAlloc(4).putInt(0, 0xFF000000);
            int prev = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D), pbo = GL33C.glGetInteger(GL33C.GL_PIXEL_UNPACK_BUFFER_BINDING);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, tex);
            // L'envoi d'avant (planche des menus) laisse ses décalages : la carte graphique lirait hors de ce pixel et Java s'arrêterait
            GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, 0);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, 0);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_ROWS, 0);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_PIXELS, 0);
            GL33C.glTexSubImage2D(GL33C.GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, black);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, prev);
            GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, pbo);
            MemoryUtil.memFree(black);
        }
        return tex;
    }

    int width() {
        return w;
    }

    int height() {
        return h;
    }

    private void allocate(int nw, int nh) {
        if (tex != 0 && nw == w && nh == h) return;
        int prev = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
        if (tex == 0) tex = GL33C.glGenTextures();
        w = nw;
        h = nh;
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, tex);
        int levels = 31 - Integer.numberOfLeadingZeros(Math.max(w, h));
        for (int i = 0; i <= levels; i++)
            GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, i, GL33C.GL_RGBA8, Math.max(1, w >> i), Math.max(1, h >> i), 0, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, 0L);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAX_LEVEL, levels);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_LINEAR_MIPMAP_LINEAR);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_LINEAR);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_CLAMP_TO_EDGE);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_CLAMP_TO_EDGE);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) // net même vu de côté
            GL33C.glTexParameterf(GL33C.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, prev);
    }

    /** Image de la page (JPEG déjà décodé). */
    void image(NativeImage img) {
        allocate(img.getWidth(), img.getHeight());
        int prev = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(tex);
        img.upload(0, 0, 0, true);
        GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
        GlStateManager._bindTexture(prev);
    }

    private static int shader(int type, String src) {
        int s = GL33C.glCreateShader(type);
        GL33C.glShaderSource(s, src);
        GL33C.glCompileShader(s);
        if (GL33C.glGetShaderi(s, GL33C.GL_COMPILE_STATUS) == 0) throw new IllegalStateException(GL33C.glGetShaderInfoLog(s));
        return s;
    }

    private static void init() {
        program = GL33C.glCreateProgram();
        GL33C.glAttachShader(program, shader(GL33C.GL_VERTEX_SHADER, VERT));
        GL33C.glAttachShader(program, shader(GL33C.GL_FRAGMENT_SHADER, FRAG));
        GL33C.glLinkProgram(program);
        if (GL33C.glGetProgrami(program, GL33C.GL_LINK_STATUS) == 0) throw new IllegalStateException(GL33C.glGetProgramInfoLog(program));
        vao = GL33C.glGenVertexArrays();
    }

    private void plane(int unit, int pwNew, int phNew, boolean two, int stride, long data) {
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + unit);
        if (planes[unit] == 0) planes[unit] = GL33C.glGenTextures();
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, planes[unit]);
        int key = two ? -pwNew : pwNew, fmt = two ? GL33C.GL_RG : GL33C.GL_RED;
        if (pw[unit] != key || ph[unit] != phNew) {
            pw[unit] = key;
            ph[unit] = phNew;
            GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, two ? GL33C.GL_RG8 : GL33C.GL_R8, pwNew, phNew, 0, fmt, GL33C.GL_UNSIGNED_BYTE, 0L);
            GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_LINEAR);
            GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_LINEAR);
            GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_CLAMP_TO_EDGE);
            GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_CLAMP_TO_EDGE);
        }
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, two ? stride / 2 : stride);
        GL33C.glTexSubImage2D(GL33C.GL_TEXTURE_2D, 0, 0, 0, pwNew, phNew, fmt, GL33C.GL_UNSIGNED_BYTE, data);
    }

    /** Image brute d'une vidéo, posée à sa place dans la page (bandes noires autour). Renvoie faux si la carte graphique refuse. */
    boolean video(VideoFeed.Frame f) {
        if (broken) return false;
        float ow = f.width / f.rw, oh = f.height / f.rh, k = Math.min(1, Math.min(3840 / ow, 2160 / oh));
        int nw = Math.max(16, Math.round(ow * k)), nh = Math.max(16, Math.round(oh * k));
        int[] pack = {GL33C.GL_UNPACK_ROW_LENGTH, GL33C.GL_UNPACK_ALIGNMENT, GL33C.GL_UNPACK_SKIP_ROWS, GL33C.GL_UNPACK_SKIP_PIXELS}, packed = new int[4];
        int[] caps = {GL33C.GL_BLEND, GL33C.GL_DEPTH_TEST, GL33C.GL_CULL_FACE, GL33C.GL_SCISSOR_TEST, GL33C.GL_STENCIL_TEST};
        boolean[] on = new boolean[caps.length];
        for (int i = 0; i < 4; i++) packed[i] = GL33C.glGetInteger(pack[i]);
        for (int i = 0; i < caps.length; i++) on[i] = GL33C.glIsEnabled(caps[i]);
        int prog = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM), draw = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING), read = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING);
        int va = GL33C.glGetInteger(GL33C.GL_VERTEX_ARRAY_BINDING), active = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE), pbo = GL33C.glGetInteger(GL33C.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int[] view = new int[4], bound = new int[3], samplers = new int[3];
        float[] clear = new float[4];
        java.nio.ByteBuffer mask = MemoryUtil.memAlloc(4);
        GL33C.glGetIntegerv(GL33C.GL_VIEWPORT, view);
        GL33C.glGetFloatv(GL33C.GL_COLOR_CLEAR_VALUE, clear);
        GL33C.glGetBooleanv(GL33C.GL_COLOR_WRITEMASK, mask);
        for (int i = 0; i < 3; i++) {
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + i);
            bound[i] = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
            samplers[i] = GL33C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
            GL33C.glBindSampler(i, 0);
        }
        try {
            if (program == 0) init();
            allocate(nw, nh);
            for (int c : caps) GL33C.glDisable(c);
            GL33C.glColorMask(true, true, true, true);
            GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, 0);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_ALIGNMENT, 1);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_ROWS, 0);
            GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_PIXELS, 0);
            long at = MemoryUtil.memAddress0(f.data) + VideoFeed.HEADER;
            int cw = (f.width + 1) / 2, ch = (f.height + 1) / 2;
            boolean nv = f.format == 0;
            plane(0, f.width, f.height, false, f.strideY, at);
            plane(1, cw, ch, nv, f.strideUv, at + f.offU);
            if (!nv) plane(2, cw, ch, false, f.strideUv, at + f.offV);
            if (fbo == 0) fbo = GL33C.glGenFramebuffers();
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, fbo);
            GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, tex, 0);
            GL33C.glClearColor(0, 0, 0, 1);
            GL33C.glClear(GL33C.GL_COLOR_BUFFER_BIT);
            GL33C.glViewport(Math.round(f.rx * nw), Math.round(f.ry * nh), Math.round(f.rw * nw), Math.round(f.rh * nh));
            GL33C.glUseProgram(program);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "ty"), 0);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "tu"), 1);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "tv"), 2);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "nv12"), nv ? 1 : 0);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "hd"), f.flags & 1);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "full"), f.flags >> 1 & 1);
            GL33C.glBindVertexArray(vao);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, 3);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, tex);
            GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
            return true;
        } catch (RuntimeException e) {
            broken = true;
            MinePhone.LOGGER.warn("MinePhone : images brutes refusées par la carte graphique, retour à la capture normale", e);
            return false;
        } finally {
            for (int i = 0; i < 3; i++) {
                GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + i);
                GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, bound[i]);
                GL33C.glBindSampler(i, samplers[i]);
            }
            GL33C.glActiveTexture(active);
            GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, pbo);
            for (int i = 0; i < 4; i++) GL33C.glPixelStorei(pack[i], packed[i]);
            GL33C.glBindVertexArray(va);
            GL33C.glUseProgram(prog);
            GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, draw);
            GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, read);
            GL33C.glViewport(view[0], view[1], view[2], view[3]);
            GL33C.glClearColor(clear[0], clear[1], clear[2], clear[3]);
            GL33C.glColorMask(mask.get(0) != 0, mask.get(1) != 0, mask.get(2) != 0, mask.get(3) != 0);
            for (int i = 0; i < caps.length; i++) if (on[i]) GL33C.glEnable(caps[i]); else GL33C.glDisable(caps[i]);
            MemoryUtil.memFree(mask);
        }
    }

    static boolean usable() {
        return !broken;
    }

    void delete() {
        if (tex != 0) GL33C.glDeleteTextures(tex);
        if (fbo != 0) GL33C.glDeleteFramebuffers(fbo);
        for (int p : planes) if (p != 0) GL33C.glDeleteTextures(p);
        tex = fbo = 0;
        java.util.Arrays.fill(planes, 0);
        java.util.Arrays.fill(pw, 0);
    }
}
