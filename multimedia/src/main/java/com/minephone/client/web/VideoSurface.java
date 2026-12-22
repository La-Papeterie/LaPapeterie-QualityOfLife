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
 * par la carte graphique, avec le rendu demandé ({@link Look}). En mode fluide, deux images du film sont gardées et une image
 * intermédiaire est calculée pour chaque image du jeu, en suivant les mouvements ({@link #blend}). Fil de rendu seulement.
 */
final class VideoSurface {
    private static final String VERT = """
            #version 150
            out vec2 uv;
            void main() { vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); uv = p; gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); }
            """, CONVERT = """
            #version 150
            in vec2 uv; out vec4 color;
            uniform sampler2D a; uniform sampler2D b; uniform sampler2D c; uniform vec4 fmt; uniform vec4 look;
            const vec3 W = vec3(0.2126, 0.7152, 0.0722);
            void main() {
              float y = texture(a, uv).r;
              if (look.z > 0.0) { // netteté, bornée par les voisins : pas de liseré
                vec2 t = 1.0 / vec2(textureSize(a, 0));
                float n = texture(a, uv - vec2(0, t.y)).r, s = texture(a, uv + vec2(0, t.y)).r, e = texture(a, uv + vec2(t.x, 0)).r, w = texture(a, uv - vec2(t.x, 0)).r;
                float lo = min(y, min(min(n, s), min(e, w))), hi = max(y, max(max(n, s), max(e, w)));
                y = clamp(y + (y - (n + s + e + w) * 0.25) * look.z * 1.4, lo - 0.02 * look.z, hi + 0.02 * look.z);
              }
              vec2 k = fmt.x > 0.5 ? texture(b, uv).rg : vec2(texture(b, uv).r, texture(c, uv).r);
              k -= 128.0 / 255.0;
              if (fmt.z < 0.5) { y = (y - 16.0 / 255.0) * 255.0 / 219.0; k *= 255.0 / 224.0; }
              vec3 rgb = fmt.y > 0.5 ? vec3(y + 1.5748 * k.y, y - 0.1873 * k.x - 0.4681 * k.y, y + 1.8556 * k.x)
                                     : vec3(y + 1.402 * k.y, y - 0.3441 * k.x - 0.7141 * k.y, y + 1.772 * k.x);
              rgb = clamp(rgb, 0.0, 1.0);
              if (look.x + look.y > 0.0) {
                float l = dot(rgb, W), m = max(0.0, (l - 0.022 * look.x) / (1.0 - 0.022 * look.x)); // les noirs vont jusqu'au bout
                m = mix(m, m * m * (3.0 - 2.0 * m), 0.38 * look.x);
                rgb *= m / max(l, 1e-4);
                float hi = max(rgb.r, max(rgb.g, rgb.b)), lo = min(rgb.r, min(rgb.g, rgb.b)), sat = hi > 1e-4 ? (hi - lo) / hi : 0.0;
                float skin = smoothstep(0.0, 0.08, rgb.r - rgb.g) * smoothstep(0.0, 0.05, rgb.g - rgb.b) * (1.0 - smoothstep(0.45, 0.75, sat));
                rgb = m + (rgb - m) * (1.0 + 0.85 * look.y * (1.0 - 0.6 * sat) * (1.0 - 0.65 * skin));
                hi = max(rgb.r, max(rgb.g, rgb.b));
                if (hi > 1.0) rgb = m + (rgb - m) * (1.0 - m) / max(hi - m, 1e-4); // couleur trop forte : on garde sa teinte
              }
              // Bruit d'un demi-niveau : pas de bandes dans les dégradés
              rgb += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
              color = vec4(clamp(rgb, 0.0, 1.0), 1.0);
            }
            """, MOTION = """
            #version 150
            in vec2 uv; out vec4 color;
            uniform sampler2D a; uniform sampler2D b; uniform sampler2D c; uniform vec4 fmt; uniform vec2 px;
            const vec3 W = vec3(0.2126, 0.7152, 0.0722);
            // Différence entre les deux images si la zone s'est déplacée de v (moitié avant, moitié après)
            float cost(vec2 v) {
              float s = 0.0;
              for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) {
                vec2 p = uv + vec2(i, j) * px;
                vec3 d = abs(textureLod(a, p - v * 0.5, fmt.x).rgb - textureLod(b, p + v * 0.5, fmt.x).rgb);
                s += dot(d, vec3(0.3, 0.45, 0.25));
              }
              return s / 25.0;
            }
            vec2 best; float score, raw; vec2 pred;
            void test(vec2 v) { float k = cost(v), t = k + 0.0022 * length((v - pred) / px); if (t < score) { score = t; raw = k; best = v; } }
            void main() {
              pred = fmt.y > 0.5 ? vec2(0) : texture(c, uv).xy;
              best = pred; score = 1e9; raw = 1.0;
              test(pred); test(vec2(0));
              if (fmt.y < 0.5) { // le mouvement des voisins : les objets bougent d'un bloc
                test(texture(c, uv + vec2(3, 0) * px).xy); test(texture(c, uv - vec2(3, 0) * px).xy);
                test(texture(c, uv + vec2(0, 3) * px).xy); test(texture(c, uv - vec2(0, 3) * px).xy);
              }
              vec2 from = best; int r = fmt.y > 0.5 ? 4 : 1;
              for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++) if (i != 0 || j != 0) test(from + vec2(i, j) * px);
              if (fmt.z > 0.5) { // au plus fin : fraction de pixel
                from = best;
                test(from + vec2(0.5, 0) * px); test(from - vec2(0.5, 0) * px); test(from + vec2(0, 0.5) * px); test(from - vec2(0, 0.5) * px);
              }
              color = vec4(best, raw, 1.0);
            }
            """, BLEND = """
            #version 150
            in vec2 uv; out vec4 color;
            uniform sampler2D a; uniform sampler2D b; uniform sampler2D c; uniform vec4 fmt; uniform vec2 px;
            vec3 A(vec2 p) { return textureLod(a, p, 0.0).rgb; }
            vec3 B(vec2 p) { return textureLod(b, p, 0.0).rgb; }
            float err(vec2 v) {
              vec2 p = uv - v * fmt.x, q = uv + v * (1.0 - fmt.x);
              vec3 d = abs(textureLod(a, p, 1.5).rgb - textureLod(b, q, 1.5).rgb);
              return dot(d, vec3(0.3, 0.45, 0.25));
            }
            void main() {
              vec2 v = texture(c, uv).xy; float e = err(v);
              // Au bord d'un objet, le bon mouvement est celui d'un côté ou de l'autre
              for (int i = 0; i < 4 && e > 0.02; i++) {
                vec2 o = i == 0 ? vec2(5, 0) : i == 1 ? vec2(-5, 0) : i == 2 ? vec2(0, 5) : vec2(0, -5);
                vec2 w = texture(c, uv + o * px).xy; float k = err(w) + 0.004;
                if (k < e) { e = k; v = w; }
              }
              vec3 moved = mix(A(uv - v * fmt.x), B(uv + v * (1.0 - fmt.x)), fmt.x);
              // Changement de plan, ou rien qui corresponde : l'image du film la plus proche, telle quelle
              vec3 plain = fmt.x < 0.5 ? A(uv) : B(uv);
              color = vec4(mix(moved, plain, smoothstep(0.09, 0.2, max(e, texture(c, uv).z * 0.8))), 1.0);
            }
            """, GLOW = """
            #version 150
            in vec2 uv; out vec4 color;
            uniform sampler2D a; uniform vec4 fmt;
            // Lueur de l'écran sur ce qui l'entoure : image très floue, étirée depuis ses bords et fondue vers l'extérieur
            void main() {
              vec2 p = (uv - 0.5) * 1.5 + 0.5, q = clamp(p, 0.04, 0.96); vec3 s = vec3(0);
              for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) s += textureLod(a, clamp(q + vec2(i, j) * 0.07, 0.0, 1.0), fmt.x).rgb;
              vec2 d = max(abs(p - 0.5) - 0.5, 0.0) / 0.25;
              float f = pow(max(0.0, 1.0 - length(d)), 2.2);
              color = vec4(s / 9.0 * f * fmt.y, 1.0);
            }
            """;
    /** Finesse de la recherche de mouvement : 480 points de large, à partir de 30. */
    private static final int LEVELS = 5, FINE = 480;
    private static final int GLOW_W = 128, GLOW_H = 72;

    private static int convert, motion, blend, glowProg, vao;
    private static boolean broken;

    private int tex, fbo, w, h, glow;
    private boolean glowOn;
    private final int[] planes = new int[3], pw = new int[3], ph = new int[3];
    /** Mode fluide : images du film (deux montrées, la plus ancienne en premier, et une en préparation), leur heure, mouvements entre les deux. */
    private final int[] film = new int[3], flow = new int[2 * LEVELS];
    private final double[] at = new double[3];
    private int held, fw, fh, gw, gh;
    private float shown = -1;

    int id() {
        if (tex == 0) {
            try (GlState s = new GlState()) {
                allocate(1, 1);
                java.nio.ByteBuffer black = MemoryUtil.memAlloc(4).putInt(0, 0xFF000000);
                GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, tex);
                GL33C.glTexSubImage2D(GL33C.GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, black);
                MemoryUtil.memFree(black);
            }
        }
        return tex;
    }

    /** Texture de la lueur, ou 0. */
    int glowId() {
        return glowOn ? glow : 0;
    }

    int width() {
        return w;
    }

    int height() {
        return h;
    }

    private static int levels(int w, int h) {
        return 31 - Integer.numberOfLeadingZeros(Math.max(w, h));
    }

    /** Texture couleur lissée à toutes les distances. À appeler dans un {@link GlState}. */
    private static int picture(int id, int w, int h) {
        if (id == 0) id = GL33C.glGenTextures();
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, id);
        int levels = levels(w, h);
        for (int i = 0; i <= levels; i++)
            GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, i, GL33C.GL_RGBA8, Math.max(1, w >> i), Math.max(1, h >> i), 0, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, 0L);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAX_LEVEL, levels);
        params(GL33C.GL_LINEAR_MIPMAP_LINEAR);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) // net même vu de côté
            GL33C.glTexParameterf(GL33C.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8);
        return id;
    }

    private static void params(int min) {
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MIN_FILTER, min);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_LINEAR);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_CLAMP_TO_EDGE);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_CLAMP_TO_EDGE);
    }

    private void allocate(int nw, int nh) {
        if (tex != 0 && nw == w && nh == h) return;
        w = nw;
        h = nh;
        tex = picture(tex, w, h);
    }

    /** Image de la page (JPEG déjà décodé). */
    void image(NativeImage img) {
        try (GlState s = new GlState()) {
            allocate(img.getWidth(), img.getHeight());
        }
        held = 0;
        int prev = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(tex);
        img.upload(0, 0, 0, true);
        GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
        GlStateManager._bindTexture(prev);
    }

    // ------------------------------------------------------------------ programmes

    private static int shader(int type, String src) {
        int s = GL33C.glCreateShader(type);
        GL33C.glShaderSource(s, src);
        GL33C.glCompileShader(s);
        if (GL33C.glGetShaderi(s, GL33C.GL_COMPILE_STATUS) == 0) throw new IllegalStateException(GL33C.glGetShaderInfoLog(s));
        return s;
    }

    private static int program(String frag) {
        int p = GL33C.glCreateProgram();
        GL33C.glAttachShader(p, shader(GL33C.GL_VERTEX_SHADER, VERT));
        GL33C.glAttachShader(p, shader(GL33C.GL_FRAGMENT_SHADER, frag));
        GL33C.glLinkProgram(p);
        if (GL33C.glGetProgrami(p, GL33C.GL_LINK_STATUS) == 0) throw new IllegalStateException(GL33C.glGetProgramInfoLog(p));
        GL33C.glUseProgram(p);
        for (int i = 0; i < 3; i++) GL33C.glUniform1i(GL33C.glGetUniformLocation(p, String.valueOf((char) ('a' + i))), i);
        return p;
    }

    private static void init() {
        if (vao != 0) return;
        convert = program(CONVERT);
        motion = program(MOTION);
        blend = program(BLEND);
        glowProg = program(GLOW);
        vao = GL33C.glGenVertexArrays();
    }

    private static void uniform(int prog, String name, float... v) {
        int l = GL33C.glGetUniformLocation(prog, name);
        if (v.length == 2) GL33C.glUniform2f(l, v[0], v[1]);
        else GL33C.glUniform4f(l, v[0], v[1], v[2], v.length > 3 ? v[3] : 0);
    }

    private static void bind(int unit, int id) {
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + unit);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, id);
    }

    /** Prépare un dessin plein cadre dans {@code target}. */
    private void into(int target, int tw, int th, int prog) {
        if (fbo == 0) fbo = GL33C.glGenFramebuffers();
        GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, fbo);
        GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, target, 0);
        GL33C.glViewport(0, 0, tw, th);
        GL33C.glUseProgram(prog);
        GL33C.glBindVertexArray(vao);
    }

    private static void draw() {
        GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, 3);
    }

    // ------------------------------------------------------------------ images du film

    private void plane(int unit, int pwNew, int phNew, boolean two, int stride, long data) {
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + unit);
        if (planes[unit] == 0) planes[unit] = GL33C.glGenTextures();
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, planes[unit]);
        int key = two ? -pwNew : pwNew, fmt = two ? GL33C.GL_RG : GL33C.GL_RED;
        if (pw[unit] != key || ph[unit] != phNew) {
            pw[unit] = key;
            ph[unit] = phNew;
            GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, two ? GL33C.GL_RG8 : GL33C.GL_R8, pwNew, phNew, 0, fmt, GL33C.GL_UNSIGNED_BYTE, 0L);
            params(GL33C.GL_LINEAR);
        }
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, two ? stride / 2 : stride);
        GL33C.glTexSubImage2D(GL33C.GL_TEXTURE_2D, 0, 0, 0, pwNew, phNew, fmt, GL33C.GL_UNSIGNED_BYTE, data);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, 0);
    }

    private static int[] size(VideoFeed.Frame f) {
        float ow = f.width / f.rw, oh = f.height / f.rh, k = Math.min(1, Math.min(3840 / ow, 2160 / oh));
        return new int[]{Math.max(16, Math.round(ow * k)), Math.max(16, Math.round(oh * k))};
    }

    private void upload(VideoFeed.Frame f) {
        long data = MemoryUtil.memAddress0(f.data) + VideoFeed.HEADER;
        int cw = (f.width + 1) / 2, ch = (f.height + 1) / 2;
        boolean nv = f.format == 0;
        plane(0, f.width, f.height, false, f.strideY, data);
        plane(1, cw, ch, nv, f.strideUv, data + f.offU);
        if (!nv) plane(2, cw, ch, false, f.strideUv, data + f.offV);
    }

    /** Convertit l'image envoyée dans {@code target}, à sa place dans la page (bandes noires autour). */
    private void paint(VideoFeed.Frame f, int target, int nw, int nh, Look look) {
        boolean nv = f.format == 0;
        bind(0, planes[0]);
        bind(1, planes[1]);
        if (!nv) bind(2, planes[2]);
        into(target, nw, nh, convert);
        GL33C.glClearColor(0, 0, 0, 1);
        GL33C.glClear(GL33C.GL_COLOR_BUFFER_BIT);
        GL33C.glViewport(Math.round(f.rx * nw), Math.round(f.ry * nh), Math.round(f.rw * nw), Math.round(f.rh * nh));
        uniform(convert, "fmt", nv ? 1 : 0, f.flags & 1, f.flags >> 1 & 1);
        uniform(convert, "look", look.oled() / 100f, look.vivid() / 100f, look.sharp() / 100f);
        draw();
        bind(0, target);
        GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
    }

    private static boolean fail(RuntimeException e) {
        broken = true;
        MinePhone.LOGGER.warn("MinePhone : images brutes refusées par la carte graphique, retour à la capture normale", e);
        return false;
    }

    /** Image brute affichée telle quelle. Renvoie faux si la carte graphique refuse. */
    boolean video(VideoFeed.Frame f, Look look) {
        if (broken) return false;
        try (GlState s = new GlState()) {
            init();
            int[] n = size(f);
            allocate(n[0], n[1]);
            held = stage = 0;
            ready = false;
            upload(f);
            paint(f, tex, w, h, look);
            glow(look);
            return true;
        } catch (RuntimeException e) {
            return fail(e);
        }
    }

    // ------------------------------------------------------------------ mode fluide

    /** Image en préparation : 0 = aucune, 1 = envoyée, 2 = convertie. Étalée sur plusieurs images du jeu : jamais d'à-coup. */
    private int stage;
    private VideoFeed.Frame next;

    /** Avance d'une étape la préparation de l'image suivante ({@code f} n'est lue qu'à la première). Vrai quand elle est prête. */
    boolean step(VideoFeed.Frame f, Look look) {
        if (broken) return true;
        try (GlState s = new GlState()) {
            init();
            if (stage == 0) {
                int[] n = size(f);
                if (film[0] == 0 || n[0] != fw || n[1] != fh) {
                    fw = n[0];
                    fh = n[1];
                    held = 0;
                    for (int i = 0; i < 3; i++) film[i] = picture(film[i], fw, fh);
                    gw = FINE;
                    gh = Math.max(16, Math.round((float) FINE * fh / fw));
                    for (int i = 0; i < 2 * LEVELS; i++) {
                        if (flow[i] == 0) flow[i] = GL33C.glGenTextures();
                        bind(0, flow[i]);
                        int l = i % LEVELS;
                        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_RGBA16F, Math.max(1, gw >> l), Math.max(1, gh >> l), 0, GL33C.GL_RGBA, GL33C.GL_FLOAT, 0L);
                        params(GL33C.GL_LINEAR);
                    }
                }
                upload(f);
                next = f;
                stage = 1;
                return false;
            }
            if (stage == 1) {
                paint(next, film[2], fw, fh, look);
                at[2] = next.time;
                next = null;
                stage = 2;
                return false;
            }
            stage = 0;
            // Mouvements entre la dernière image et celle-ci, du plus grossier au plus fin, dans le jeu de textures qui n'est pas montré
            if (held > 0) for (int i = LEVELS - 1; i >= 0; i--) {
                int lw = Math.max(1, gw >> i), lh = Math.max(1, gh >> i);
                into(flow[LEVELS + i], lw, lh, motion);
                bind(0, film[1]);
                bind(1, film[2]);
                bind(2, i == LEVELS - 1 ? 0 : flow[LEVELS + i + 1]);
                uniform(motion, "fmt", (float) (Math.log((double) fw / lw) / Math.log(2)), i == LEVELS - 1 ? 1 : 0, i == 0 ? 1 : 0);
                uniform(motion, "px", 1f / lw, 1f / lh);
                draw();
            }
            ready = true;
            return true;
        } catch (RuntimeException e) {
            stage = 0;
            return !fail(e);
        }
    }

    /** Image suivante entièrement prête, pas encore montrée. */
    private boolean ready;

    boolean ready() {
        return ready;
    }

    /** L'image suivante devient la plus récente des deux montrées. */
    void advance() {
        if (!ready) return;
        ready = false;
        int old = film[0];
        film[0] = film[1];
        film[1] = film[2];
        film[2] = old;
        at[0] = at[1];
        at[1] = at[2];
        for (int i = 0; i < LEVELS; i++) {
            int t = flow[i];
            flow[i] = flow[LEVELS + i];
            flow[LEVELS + i] = t;
        }
        held = Math.min(2, held + 1);
        shown = -1;
    }

    /** Heure de la dernière image gardée (ms), ou -1. */
    double newest() {
        return held == 0 ? -1 : at[1];
    }

    /** Calcule l'image de l'heure {@code t} entre les deux gardées. {@code maxW} : largeur de la fenêtre du jeu ; un peu plus fin, pour un écran vu de près. */
    void blend(double t, int maxW, Look look) {
        if (broken || held == 0) return;
        double gap = at[1] - at[0];
        float a = held < 2 || gap <= 0 || gap > 200 ? 1 : (float) Math.max(0, Math.min(1, (t - at[0]) / gap));
        if (a == shown) return;
        shown = a;
        try (GlState s = new GlState()) {
            boolean timed = timer();
            int nw = Math.min(fw, Math.max(1920, maxW * 3 / 2)), nh = Math.max(16, Math.round((float) nw * fh / fw));
            allocate(nw, nh);
            into(tex, w, h, blend);
            bind(0, held < 2 ? film[1] : film[0]);
            bind(1, film[1]);
            bind(2, flow[0]);
            uniform(blend, "fmt", a, 0, 0);
            uniform(blend, "px", 1f / gw, 1f / gh);
            draw();
            bind(0, tex);
            GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
            glow(look);
            if (timed) {
                GL33C.glQueryCounter(TIMER[1], GL33C.GL_TIMESTAMP);
                timing = true;
            }
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void glow(Look look) {
        glowOn = look.glow() > 0;
        if (!glowOn) return;
        if (glow == 0) {
            glow = GL33C.glGenTextures();
            bind(0, glow);
            GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_RGBA8, GLOW_W, GLOW_H, 0, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, 0L);
            params(GL33C.GL_LINEAR);
        }
        into(glow, GLOW_W, GLOW_H, glowProg);
        bind(0, tex);
        uniform(glowProg, "fmt", Math.max(0, levels(w, h) - 3), look.glow() / 100f * 0.55f, 0);
        draw();
    }

    // ------------------------------------------------------------------ temps de calcul

    /** Au-delà (ms par image du jeu), la carte graphique est trop juste : le mode fluide se coupe jusqu'au prochain lancement. */
    private static final double TOO_SLOW = 5;
    private static final int[] TIMER = new int[2];
    private static boolean timing, slow;
    private static double cost;
    private static int samples;

    /** Mesure sans attendre la carte graphique : la réponse est lue quelques images plus tard. */
    private static boolean timer() {
        if (TIMER[0] == 0) GL33C.glGenQueries(TIMER);
        if (timing) {
            if (GL33C.glGetQueryObjecti(TIMER[1], GL33C.GL_QUERY_RESULT_AVAILABLE) == 0) return false;
            timing = false;
            double ms = (GL33C.glGetQueryObjecti64(TIMER[1], GL33C.GL_QUERY_RESULT) - GL33C.glGetQueryObjecti64(TIMER[0], GL33C.GL_QUERY_RESULT)) / 1e6;
            cost = samples++ == 0 ? ms : cost + (ms - cost) * 0.05;
            if (samples > 100 && cost > TOO_SLOW && !slow) {
                slow = true;
                MinePhone.LOGGER.info("MinePhone : images intermédiaires coupées, elles prennent {} ms à la carte graphique", String.format("%.1f", cost));
            }
        }
        GL33C.glQueryCounter(TIMER[0], GL33C.GL_TIMESTAMP);
        return true;
    }

    static boolean slow() {
        return slow;
    }

    static double cost() {
        return cost;
    }

    static boolean usable() {
        return !broken;
    }

    void delete() {
        for (int[] l : new int[][]{{tex, glow}, planes, film, flow}) for (int t : l) if (t != 0) GL33C.glDeleteTextures(t);
        if (fbo != 0) GL33C.glDeleteFramebuffers(fbo);
        tex = fbo = glow = held = stage = 0;
        ready = false;
        glowOn = false;
        for (int[] l : new int[][]{planes, pw, film, flow}) java.util.Arrays.fill(l, 0);
    }
}
