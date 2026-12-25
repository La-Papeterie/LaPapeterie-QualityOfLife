package com.cinematv.client;

import com.electricity.client.LightPass;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import fr.lapapeterie.qualityoflife.client.Champ;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL33C;

/**
 * Écrans vidéo avec un pack de shaders : le pack floute tout ce qui est clair et met un halo autour des textes blancs. Dans le monde,
 * l'image est donc assombrie ; la vraie est redessinée une fois les shaders passés, avec ses couleurs exactes.
 * Elle passe aussi après les agrandisseurs d'image (FSR, DLSS) : ils mélangent les images successives d'un mur immobile, et un film y devenait flou dès qu'il bougeait.
 * shortcut: fumée, pluie et vitres devant l'écran sont recouvertes, à revoir si les faisceaux de scène doivent passer devant l'image.
 */
public final class EcranNet {
    /** Teinte de l'image laissée dans le monde : trop sombre pour un halo, assez claire pour les reflets. */
    static final int VOILE = 110;
    /** Par image : triangles, x y z (repère de la caméra) u v. */
    private static final Map<ResourceLocation, FloatArrayList> IMAGES = new LinkedHashMap<>();
    private static int programme, vao, vbo;
    private static boolean casse;

    private EcranNet() {}

    /** Faut-il redessiner l'image après les shaders ? Pas quand un effet doit cacher la vue. */
    static boolean actif() {
        Minecraft mc = Minecraft.getInstance();
        return !casse && mc.player != null && LightPass.shaderDepth(true) > 0 && !Champ.ombre() && mc.gameRenderer.getMainCamera().getFluidInCamera() == FogType.NONE
                && !mc.player.hasEffect(MobEffects.BLINDNESS) && !mc.player.hasEffect(MobEffects.DARKNESS);
    }

    /** Un rectangle, quatre coins x y z u v dans l'ordre du tour. */
    static void image(ResourceLocation tex, Matrix4f m, float... p) {
        FloatArrayList l = IMAGES.computeIfAbsent(tex, t -> new FloatArrayList());
        for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
            Vector3f v = m.transformPosition(p[i * 5], p[i * 5 + 1], p[i * 5 + 2], new Vector3f());
            l.add(v.x);
            l.add(v.y);
            l.add(v.z);
            l.add(p[i * 5 + 3]);
            l.add(p[i * 5 + 4]);
        }
    }

    public static void vide() { IMAGES.clear(); }

    public static void dessine() {
        int depth = IMAGES.isEmpty() || casse ? 0 : LightPass.shaderDepth(true);
        if (depth > 0) {
            try {
                rendu(LightPass.projection(), depth);
            } catch (RuntimeException e) {
                casse = true;
                com.mojang.logging.LogUtils.getLogger().error("Écrans sans halo désactivés", e);
            }
        }
        vide();
    }

    private static void rendu(Matrix4f projection, int depth) {
        Minecraft mc = Minecraft.getInstance();
        int program = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM), array = GL33C.glGetInteger(GL33C.GL_VERTEX_ARRAY_BINDING), buffer = GL33C.glGetInteger(GL33C.GL_ARRAY_BUFFER_BINDING);
        int unit = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE), draw = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING), read = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING);
        if (programme == 0) prepare();
        mc.getMainRenderTarget().bindWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.colorMask(true, true, true, false);
        GL33C.glUseProgram(programme);
        GL33C.glUniformMatrix4fv(GL33C.glGetUniformLocation(programme, "proj"), false, projection.get(new float[16]));
        GL33C.glUniform1i(GL33C.glGetUniformLocation(programme, "image"), 0);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(programme, "depth"), 1);
        GL33C.glUniform2f(GL33C.glGetUniformLocation(programme, "taille"), mc.getMainRenderTarget().width, mc.getMainRenderTarget().height); // un agrandisseur calcule le monde en plus petit
        GlStateManager._activeTexture(GL33C.GL_TEXTURE1);
        int autre = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D), s1 = GL33C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
        GL33C.glBindSampler(1, 0);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, depth);
        GlStateManager._activeTexture(GL33C.GL_TEXTURE0);
        int avant = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D), s0 = GL33C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
        GL33C.glBindSampler(0, 0);
        GL33C.glBindVertexArray(vao);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vbo);
        for (var e : IMAGES.entrySet()) {
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, mc.getTextureManager().getTexture(e.getKey()).getId());
            float[] v = e.getValue().toFloatArray();
            GL33C.glBufferData(GL33C.GL_ARRAY_BUFFER, v, GL33C.GL_STREAM_DRAW);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, v.length / 5);
        }
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, avant);
        GL33C.glBindSampler(0, s0);
        GL33C.glBindSampler(1, s1);
        GlStateManager._activeTexture(GL33C.GL_TEXTURE1);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, autre);
        GlStateManager._activeTexture(unit);
        GL33C.glBindVertexArray(array);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, buffer);
        GL33C.glUseProgram(program);
        BufferUploader.invalidate();
        GlStateManager._glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, draw);
        GlStateManager._glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, read);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static void prepare() {
        // La profondeur est comparée en blocs, avec une marge : l'anticrénelage des packs décale le monde d'une fraction de pixel.
        programme = LightPass.program("""
                #version 330 core
                layout(location = 0) in vec3 pos;
                layout(location = 1) in vec2 coord;
                uniform mat4 proj;
                out vec2 uv;
                void main() {
                    uv = coord;
                    gl_Position = proj * vec4(pos, 1.0);
                }
                """, """
                #version 330 core
                in vec2 uv;
                uniform mat4 proj;
                uniform sampler2D image, depth;
                uniform vec2 taille;
                out vec4 color;
                """ + com.minephone.client.web.VideoSurface.NET + """
                float blocs(float d) { return -proj[3][2] / (d * 2.0 - 1.0 + proj[2][2]); }
                void main() {
                    float ici = blocs(gl_FragCoord.z), marge = 0.03 + 0.004 * abs(ici) + 2.0 * fwidth(ici);
                    vec2 pas = fwidth(uv) * vec2(textureSize(image, 0));
                    vec3 c = texture(image, uv).rgb;
                    if (max(pas.x, pas.y) < 1.0) c = net(image, uv); // vu de près : agrandi sans flou
                    if (abs(blocs(texelFetch(depth, ivec2(gl_FragCoord.xy / taille * vec2(textureSize(depth, 0))), 0).r)) < abs(ici) - marge) discard;
                    color = vec4(c, 1.0);
                }
                """);
        vao = GL33C.glGenVertexArrays();
        vbo = GL33C.glGenBuffers();
        GL33C.glBindVertexArray(vao);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vbo);
        GL33C.glEnableVertexAttribArray(0);
        GL33C.glVertexAttribPointer(0, 3, GL33C.GL_FLOAT, false, 20, 0);
        GL33C.glEnableVertexAttribArray(1);
        GL33C.glVertexAttribPointer(1, 2, GL33C.GL_FLOAT, false, 20, 12);
    }
}
