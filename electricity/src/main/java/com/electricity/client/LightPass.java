package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.LampBlockEntity;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Couleur de la lumière. Minecraft n'éclaire qu'en blanc : on teinte l'image, une fois le monde dessiné, autour de chaque lampe allumée.
 * Chaque lampe a un petit volume de visibilité (17³ cases) : sa couleur ne traverse pas les murs.
 * Les contributions sont additionnées dans une image à part, puis appliquées en une fois ; un halo est ajouté autour des ampoules.
 * Les effets de scène (lasers, lyres, stroboscopes) n'éclairent pas les blocs : leur lumière est ajoutée à l'image, même dans le noir.
 */
public final class LightPass {
    private static final int R = 8, N = 2 * R + 1, MAX = 96, MAX_SPOTS = 160;
    private static final double FAR = 72;

    /** Lampes chargées côté client. */
    public static final Set<LampBlockEntity> LAMPS = ConcurrentHashMap.newKeySet();

    /**
     * Source à volume de visibilité. key : son bloc ; couleur dont la plus forte composante vaut 1 ; add : lumière qui s'ajoute à l'image
     * (effet de scène) au lieu de teinter celle du jeu.
     */
    public record Light(BlockPos key, Vec3 at, float r, float g, float b, float power, boolean halo, boolean add) {}

    /** Impact d'un faisceau : point décollé de la surface d'une hauteur lift, normale du mur (nulle : lumière libre), direction et rayon du faisceau, portée. */
    public record Spot(Vec3 at, Vec3 wall, float lift, Vec3 dir, float core, float reach, int rgb, float power) {}

    /** Sources fournies par d'autres mods, relues à chaque image. */
    public static final List<java.util.function.Consumer<List<Light>>> SOURCES = new ArrayList<>();
    /** Effets relevés pendant le rendu de l'image en cours. */
    private static final List<Spot> SPOTS = new ArrayList<>();
    private static final List<Light> FLASHES = new ArrayList<>();

    private static final class Volume {
        int texture;
        long hash = Long.MIN_VALUE, checked;
        BlockPos origin;
        boolean used;
    }

    private static final Map<BlockPos, Volume> VOLUMES = new HashMap<>();
    static final Matrix4f VIEW_PROJ = new Matrix4f(), VIEW = new Matrix4f();
    private static final FloatBuffer MAT = MemoryUtil.memAllocFloat(16);
    static Vec3 camera = Vec3.ZERO;
    private static boolean ready, broken;
    private static int light, mixer, halo, spot, adder, vao, sumFbo, sumTexture, outFbo, copy, width, height;

    private LightPass() {}

    /** Matrices du monde, relevées au début de l'image. */
    static void begin(Vec3 cam, Matrix4f projection, Matrix4f view) {
        VIEW.set(view);
        camera = cam;
        VIEW_PROJ.set(projection).mul(view);
        ready = true;
        SPOTS.clear();
        FLASHES.clear();
    }

    /** La lumière colorée marche-t-elle ? Sinon les autres mods gardent leur rendu d'origine. */
    public static boolean works() { return !broken; }

    /** Effet de scène dessiné dans cette image. */
    public static void spot(Spot s) { if (s.power > 0.01F && s.at.distanceToSqr(camera) < FAR * FAR && !fr.lapapeterie.qualityoflife.client.Champ.ombre()) SPOTS.add(s); }

    public static void flash(Light l) { if (l.power > 0.01F && l.at.distanceToSqr(camera) < FAR * FAR && !fr.lapapeterie.qualityoflife.client.Champ.ombre()) FLASHES.add(l); }

    /** Une ligne de rubans n'a qu'une source tous les cinq blocs. */
    public static boolean speaks(Level level, BlockPos p, net.minecraft.core.Direction facing) {
        var side = facing.getClockWise();
        int c = side.getAxis() == net.minecraft.core.Direction.Axis.X ? p.getX() : p.getZ(), m = Math.floorMod(c, 5);
        if (m == 2) return true;
        // Bout de ligne qui n'atteint pas la source suivante : il parle pour les blocs qui restent.
        var toward = net.minecraft.core.Direction.get(m < 2 ? net.minecraft.core.Direction.AxisDirection.POSITIVE : net.minecraft.core.Direction.AxisDirection.NEGATIVE, side.getAxis());
        return !level.getBlockState(p.relative(toward)).is(level.getBlockState(p).getBlock());
    }

    /** Couleur vive, en lumière linéaire : les teintes saturées restent franches. */
    public static Light colored(BlockPos key, Vec3 at, int rgb, float power, boolean halo, boolean add) {
        return of(key, at, Math.pow((rgb >> 16 & 255) / 255.0, 2.2), Math.pow((rgb >> 8 & 255) / 255.0, 2.2), Math.pow((rgb & 255) / 255.0, 2.2), power, halo, add);
    }

    /** L'œil s'habitue aux blancs : on ne montre que l'écart avec un blanc neutre de 3 700 K. */
    public static Light white(BlockPos key, Vec3 at, int rgb, float power, boolean halo) {
        return of(key, at, 0.45 + 0.55 * (rgb >> 16 & 255) / 255.0, 0.45 + 0.55 * (rgb >> 8 & 255) / 255.0 / 0.78, 0.45 + 0.55 * (rgb & 255) / 255.0 / 0.60, power, halo, false);
    }

    private static Light of(BlockPos key, Vec3 at, double r, double g, double b, float power, boolean halo, boolean add) {
        double m = Math.max(0.01, Math.max(r, Math.max(g, b)));
        return new Light(key, at, (float) (r / m), (float) (g / m), (float) (b / m), power, halo, add);
    }

    static void clear() {
        LAMPS.clear();
        RenderSystem.recordRenderCall(() -> {
            VOLUMES.values().forEach(v -> GL33C.glDeleteTextures(v.texture));
            VOLUMES.clear();
        });
    }

    public static void draw() {
        Minecraft mc = Minecraft.getInstance();
        if (!ready || mc.level == null) return;
        ready = false;
        if (!broken) lights(mc);
        // Après la teinte des lampes et les shaders : le réseau garde ses couleurs.
        GridView.render();
    }

    private static void lights(Minecraft mc) {
        List<Light> lit = new ArrayList<>(FLASHES);
        float partial = mc.getFrameTime();
        for (LampBlockEntity l : LAMPS) {
            if (l.isRemoved() || l.getLevel() != mc.level) {
                LAMPS.remove(l);
                continue;
            }
            float power = l.power(partial);
            if (power <= 0 || l.getBlockPos().getCenter().distanceToSqr(camera) > FAR * FAR) continue;
            boolean strip = l.style().strip();
            if (strip && !speaks(mc.level, l.getBlockPos(), l.getBlockState().getValue(com.electricity.block.DeviceBlock.FACING))) continue;
            // Le cylindre éclaire par ses deux bouts : pas de halo au milieu de son corps.
            boolean halo = !strip && l.style() != com.electricity.block.LampStyle.WALL_CYLINDER;
            lit.add(l.colored && l.bulb.smart ? colored(l.getBlockPos(), l.focus(), l.color(), power, halo, false) : white(l.getBlockPos(), l.focus(), l.color(), power, halo));
        }
        for (var s : SOURCES) s.accept(lit);
        if (lit.isEmpty() && SPOTS.isEmpty()) return;
        lit.sort(Comparator.comparingDouble(l -> l.at.distanceToSqr(camera)));
        if (lit.size() > MAX) lit = lit.subList(0, MAX);
        if (SPOTS.size() > MAX_SPOTS) {
            SPOTS.sort(Comparator.comparingDouble(s -> s.at.distanceToSqr(camera) / s.power));
            SPOTS.subList(MAX_SPOTS, SPOTS.size()).clear();
        }
        try {
            render(mc, lit);
        } catch (RuntimeException e) {
            broken = true;
            ElectricityMod.LOGGER.error("Lumière colorée désactivée", e);
        }
    }

    private static void render(Minecraft mc, List<Light> lights) {
        var main = mc.getMainRenderTarget();
        int program = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM), array = GL33C.glGetInteger(GL33C.GL_VERTEX_ARRAY_BINDING), unit = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE);
        int draw = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING), read = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING);
        if (light == 0) setup();
        if (main.width != width || main.height != height) resize(main.width, main.height);
        int depth = worldDepth(main.getDepthTextureId());

        for (Volume v : VOLUMES.values()) v.used = false;
        int budget = 3;
        for (Light l : lights) budget -= volume(mc.level, l, budget) ? 1 : 0;

        GlStateManager._activeTexture(GL33C.GL_TEXTURE0);
        int bound = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
        GL33C.glBindSampler(0, 0);
        GL33C.glBindSampler(1, 0);
        GL33C.glBindVertexArray(vao);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.viewport(0, 0, width, height);

        // 1. Teinte : somme des lumières, puis résultat = 2 × couleur × image, neutre à 0,5
        if (lights.stream().anyMatch(l -> !l.add)) {
            sum(depth);
            volumes(lights, false);
            onImage(main.getColorTextureId());
            RenderSystem.blendFunc(GL33C.GL_DST_COLOR, GL33C.GL_SRC_COLOR);
            GlStateManager._bindTexture(sumTexture);
            GL33C.glUseProgram(mixer);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(mixer, "sum"), 0);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, 3);
        }

        // 2. Effets de scène : lumière ajoutée, réfléchie par la matière que montre l'image
        if (!SPOTS.isEmpty() || lights.stream().anyMatch(l -> l.add)) {
            sum(depth);
            volumes(lights, true);
            spots();
            onImage(main.getColorTextureId());
            GlStateManager._bindTexture(copy);
            GL33C.glCopyTexSubImage2D(GL33C.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            GL33C.glGenerateMipmap(GL33C.GL_TEXTURE_2D);
            RenderSystem.blendFunc(GL33C.GL_ONE, GL33C.GL_ONE);
            GL33C.glUseProgram(adder);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(adder, "image"), 0);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(adder, "sum"), 1);
            GL33C.glUniform2f(GL33C.glGetUniformLocation(adder, "size"), width, height);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE1);
            int other = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, sumTexture);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, 3);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, other);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        }

        // 3. Halos
        onImage(main.getColorTextureId());
        RenderSystem.blendFunc(GL33C.GL_ONE, GL33C.GL_ONE);
        GlStateManager._bindTexture(depth);
        GL33C.glUseProgram(halo);
        matrices(halo);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(halo, "depth"), 0);
        int at = GL33C.glGetUniformLocation(halo, "lamp"), tint = GL33C.glGetUniformLocation(halo, "tint");
        for (Light l : lights) if (l.halo) {
            place(at, l.at);
            GL33C.glUniform4f(tint, l.r, l.g, l.b, l.power);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, 6);
        }

        VOLUMES.entrySet().removeIf(e -> {
            if (e.getValue().used) return false;
            GL33C.glDeleteTextures(e.getValue().texture);
            return true;
        });
        RenderSystem.colorMask(true, true, true, true);
        GL33C.glActiveTexture(GL33C.GL_TEXTURE1);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_3D, 0);
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        GlStateManager._bindTexture(bound);
        GlStateManager._activeTexture(unit);
        GL33C.glUseProgram(program);
        GL33C.glBindVertexArray(array);
        BufferUploader.invalidate();
        GlStateManager._glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, draw);
        GlStateManager._glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, read);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** Vide l'image des sommes et la prend pour cible. */
    private static void sum(int depth) {
        GlStateManager._glBindFramebuffer(GL33C.GL_FRAMEBUFFER, sumFbo);
        RenderSystem.colorMask(true, true, true, true);
        GL33C.glClearBufferfv(GL33C.GL_COLOR, 0, new float[4]);
        RenderSystem.blendFunc(GL33C.GL_ONE, GL33C.GL_ONE);
        GlStateManager._bindTexture(depth);
    }

    private static void onImage(int texture) {
        GlStateManager._glBindFramebuffer(GL33C.GL_FRAMEBUFFER, outFbo);
        GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, texture, 0);
        RenderSystem.colorMask(true, true, true, false);
    }

    private static void place(int uniform, Vec3 p) { GL33C.glUniform3f(uniform, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z)); }

    private static void volumes(List<Light> lights, boolean add) {
        GL33C.glUseProgram(light);
        matrices(light);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(light, "depth"), 0);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(light, "seen"), 1);
        int at = GL33C.glGetUniformLocation(light, "lamp"), tint = GL33C.glGetUniformLocation(light, "tint"), org = GL33C.glGetUniformLocation(light, "origin");
        for (Light l : lights) {
            Volume v = VOLUMES.get(l.key);
            if (l.add != add || v == null || v.texture == 0) continue;
            place(at, l.at);
            GL33C.glUniform4f(tint, l.r, l.g, l.b, l.power);
            place(org, Vec3.atLowerCornerOf(v.origin));
            GL33C.glActiveTexture(GL33C.GL_TEXTURE1);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_3D, v.texture);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLE_STRIP, 0, 14);
        }
    }

    private static void spots() {
        GL33C.glUseProgram(spot);
        matrices(spot);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(spot, "depth"), 0);
        int at = GL33C.glGetUniformLocation(spot, "lamp"), tint = GL33C.glGetUniformLocation(spot, "tint"), wall = GL33C.glGetUniformLocation(spot, "wall"), beam = GL33C.glGetUniformLocation(spot, "beam"), reach = GL33C.glGetUniformLocation(spot, "reach");
        for (Spot s : SPOTS) {
            Light c = colored(null, s.at, s.rgb, s.power, false, true);
            place(at, s.at);
            GL33C.glUniform4f(tint, c.r, c.g, c.b, c.power);
            GL33C.glUniform4f(wall, (float) s.wall.x, (float) s.wall.y, (float) s.wall.z, s.lift);
            GL33C.glUniform4f(beam, (float) s.dir.x, (float) s.dir.y, (float) s.dir.z, s.core);
            GL33C.glUniform1f(reach, s.reach);
            GL33C.glDrawArrays(GL33C.GL_TRIANGLE_STRIP, 0, 14);
        }
    }

    private static void matrices(int program) {
        VIEW_PROJ.get(MAT.clear());
        GL33C.glUniformMatrix4fv(GL33C.glGetUniformLocation(program, "viewProj"), false, MAT);
        new Matrix4f(VIEW_PROJ).invert().get(MAT.clear());
        GL33C.glUniformMatrix4fv(GL33C.glGetUniformLocation(program, "inverse"), false, MAT);
        GL33C.glUniform2f(GL33C.glGetUniformLocation(program, "size"), width, height);
    }

    // ---------------------------------------------------------------- volume de visibilité

    /** Met à jour le volume d'une lampe, au plus une fois par seconde. Renvoie vrai si un calcul complet a eu lieu. */
    private static boolean volume(Level level, Light l, int budget) {
        Volume v = VOLUMES.computeIfAbsent(l.key, k -> new Volume());
        v.used = true;
        long now = System.currentTimeMillis();
        if (budget <= 0 || now < v.checked) return false;
        v.checked = now + 700 + (l.key.hashCode() & 511);
        Vec3 f = l.at;
        BlockPos c = BlockPos.containing(f);
        boolean[] wall = new boolean[N * N * N];
        long hash = f.hashCode();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = 0, i = 0; y < N; y++) for (int z = 0; z < N; z++) for (int x = 0; x < N; x++, i++) {
            m.set(c.getX() + x - R, c.getY() + y - R, c.getZ() + z - R);
            var s = level.getBlockState(m);
            wall[i] = com.electricity.block.CableBlock.wall(s, level, m);
            if (wall[i]) hash = hash * 31 + i;
        }
        if (hash == v.hash) return false;
        v.hash = hash;
        v.origin = c.offset(-R, -R, -R);
        float[] direct = new float[N * N * N];
        double fx = f.x - v.origin.getX(), fy = f.y - v.origin.getY(), fz = f.z - v.origin.getZ();
        for (int y = 0, i = 0; y < N; y++) for (int z = 0; z < N; z++) for (int x = 0; x < N; x++, i++) if (!wall[i]) direct[i] = free(wall, fx, fy, fz, x + 0.5, y + 0.5, z + 0.5);
        float[] bounce = flood(wall, R * N * N + R * N + R);
        ByteBuffer data = MemoryUtil.memAlloc(N * N * N);
        for (int i = 0; i < direct.length; i++) data.put(i, (byte) (int) (255 * Math.max(direct[i], bounce[i])));
        if (v.texture == 0) v.texture = GL33C.glGenTextures();
        int old = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_3D);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_3D, v.texture);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ALIGNMENT, 1);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, 0);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_ROWS, 0);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_PIXELS, 0);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_IMAGES, 0);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL33C.glBindBuffer(GL33C.GL_PIXEL_UNPACK_BUFFER, 0);
        GL33C.glTexImage3D(GL33C.GL_TEXTURE_3D, 0, GL33C.GL_R8, N, N, N, 0, GL33C.GL_RED, GL33C.GL_UNSIGNED_BYTE, data);
        for (int k : new int[]{GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_TEXTURE_MAG_FILTER}) GL33C.glTexParameteri(GL33C.GL_TEXTURE_3D, k, GL33C.GL_LINEAR);
        for (int k : new int[]{GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_TEXTURE_WRAP_R}) GL33C.glTexParameteri(GL33C.GL_TEXTURE_3D, k, GL33C.GL_CLAMP_TO_EDGE);
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ALIGNMENT, 4);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_3D, old);
        MemoryUtil.memFree(data);
        return true;
    }

    /** 1 si la case est en vue directe de la lampe, 0 sinon. */
    private static float free(boolean[] wall, double x0, double y0, double z0, double x1, double y1, double z1) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        int n = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 3);
        for (int i = 1; i < n; i++) {
            double t = i / (double) n;
            int x = (int) (x0 + dx * t), y = (int) (y0 + dy * t), z = (int) (z0 + dz * t);
            if (wall[(y * N + z) * N + x]) return 0;
        }
        return 1;
    }

    /** Lumière renvoyée par les murs : elle contourne les obstacles en s'affaiblissant. */
    private static float[] flood(boolean[] wall, int start) {
        float[] out = new float[N * N * N];
        int[] queue = new int[N * N * N], steps = new int[N * N * N];
        Arrays.fill(steps, -1);
        int head = 0, tail = 0;
        queue[tail++] = start;
        steps[start] = 0;
        while (head < tail) {
            int i = queue[head++], x = i % N, z = i / N % N, y = i / (N * N);
            out[i] = Math.max(0, 0.42F - 0.035F * steps[i]);
            int[][] near = {{x - 1, y, z}, {x + 1, y, z}, {x, y - 1, z}, {x, y + 1, z}, {x, y, z - 1}, {x, y, z + 1}};
            for (int[] o : near) {
                if (o[0] < 0 || o[1] < 0 || o[2] < 0 || o[0] >= N || o[1] >= N || o[2] >= N) continue;
                int k = (o[1] * N + o[2]) * N + o[0];
                if (steps[k] >= 0 || wall[k]) continue;
                steps[k] = steps[i] + 1;
                queue[tail++] = k;
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- OpenGL

    private static void resize(int w, int h) {
        width = w;
        height = h;
        GlStateManager._bindTexture(sumTexture);
        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_RGBA16F, w, h, 0, GL33C.GL_RGBA, GL33C.GL_FLOAT, (ByteBuffer) null);
        for (int k : new int[]{GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_TEXTURE_MAG_FILTER}) GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, k, GL33C.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL33C.GL_FRAMEBUFFER, sumFbo);
        GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, sumTexture, 0);
        GlStateManager._bindTexture(copy);
        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_RGBA8, w, h, 0, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_LINEAR_MIPMAP_LINEAR);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_LINEAR);
        for (int k : new int[]{GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_TEXTURE_WRAP_T}) GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, k, GL33C.GL_CLAMP_TO_EDGE);
    }

    private static void setup() {
        vao = GL33C.glGenVertexArrays();
        sumFbo = GL33C.glGenFramebuffers();
        outFbo = GL33C.glGenFramebuffers();
        sumTexture = GL33C.glGenTextures();
        copy = GL33C.glGenTextures();
        width = height = 0;
        String common = """
                #version 330 core
                uniform mat4 viewProj, inverse;
                uniform vec2 size;
                uniform vec3 lamp;
                uniform vec4 tint;
                """;
        String world = """
                uniform sampler2D depth;
                out vec4 color;
                vec3 place(out float d) {
                    vec2 uv = gl_FragCoord.xy / size;
                    d = texelFetch(depth, ivec2(gl_FragCoord.xy), 0).r;
                    vec4 p = inverse * vec4(vec3(uv, d) * 2.0 - 1.0, 1.0);
                    return p.xyz / p.w;
                }
                """;
        light = program(common + """
                void main() {
                    // Cube autour de la lampe, en une bande de 14 sommets ; on ne garde que ses faces arrière, pour qu'il marche aussi quand la caméra est dedans.
                    int b = 1 << gl_VertexID;
                    vec3 v = vec3((0x287a & b) != 0, (0x02af & b) != 0, (0x31e3 & b) != 0) * 2.0 - 1.0;
                    gl_Position = viewProj * vec4(lamp + v * 8.0, 1.0);
                }
                """, common + world + """
                uniform sampler3D seen;
                uniform vec3 origin;
                void main() {
                    if (gl_FrontFacing) discard;
                    float d;
                    vec3 p = place(d);
                    vec3 to = lamp - p;
                    float r = length(to);
                    if (d >= 1.0 || r > 8.0) discard;
                    vec3 n = normalize(cross(dFdx(p), dFdy(p)));
                    if (dot(n, p) > 0.0) n = -n;
                    float facing = mix(0.45, 1.0, clamp(dot(n, to / max(r, 0.01)) * 1.4, 0.0, 1.0));
                    float edge = 1.0 - pow(r / 8.0, 4.0);
                    float see = texture(seen, ((p + n * 0.45 - origin) / 17.0).xzy).r; // rangée x, z puis y
                    float k = tint.a * see * facing * edge * edge / (1.0 + 0.10 * r * r);
                    color = vec4(tint.rgb * k, k);
                }
                """);
        mixer = program("""
                #version 330 core
                void main() { gl_Position = vec4(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0, 0.0, 1.0); }
                """, """
                #version 330 core
                uniform sampler2D sum;
                out vec4 color;
                void main() {
                    vec4 s = texelFetch(sum, ivec2(gl_FragCoord.xy), 0);
                    if (s.a < 0.002) discard;
                    vec3 c = s.rgb / s.a;
                    float l = dot(c, vec3(0.30, 0.55, 0.15));
                    // Filtre de la couleur de la lampe : garde sa teinte, sans noircir la pièce.
                    vec3 f = clamp(c / mix(l, 1.0, 0.45), 0.10, 2.0);
                    float k = 1.0 - exp(-2.6 * s.a);
                    // Un peu de clarté en plus près des lampes : 15 niveaux de lumière ne suffisent pas à montrer la source.
                    color = vec4(mix(vec3(1.0), f, k) * (0.5 + 0.09 * k), 1.0);
                }
                """);
        String cube = """
                uniform float reach;
                void main() {
                    int b = 1 << gl_VertexID;
                    vec3 v = vec3((0x287a & b) != 0, (0x02af & b) != 0, (0x31e3 & b) != 0) * 2.0 - 1.0;
                    gl_Position = viewProj * vec4(lamp + v * reach, 1.0);
                }
                """;
        spot = program(common + cube, common + world + """
                uniform vec4 wall;
                uniform vec4 beam;
                uniform float reach;
                void main() {
                    if (gl_FrontFacing) discard;
                    float d;
                    vec3 p = place(d);
                    vec3 to = lamp - p;
                    float r = length(to);
                    // Rien ne passe derrière la surface touchée.
                    if (d >= 1.0 || r > reach || dot(-to, wall.xyz) < -0.22 - wall.w) discard;
                    vec3 n = normalize(cross(dFdx(p), dFdy(p)));
                    if (dot(n, p) > 0.0) n = -n;
                    float facing = clamp(dot(n, to / max(r, 0.01)) * 1.3, 0.0, 1.0);
                    float edge = 1.0 - r * r / (reach * reach);
                    float k = facing * edge * edge / (1.0 + 0.8 * r * r / reach);
                    // Tache du faisceau, étirée comme il faut sur une surface en biais.
                    float off = length(-to + beam.xyz * dot(to, beam.xyz));
                    k += beam.w <= 0.0 ? 0.0 : (1.0 - smoothstep(beam.w * 0.5, beam.w * 1.15, off)) * clamp(-dot(n, beam.xyz) * 2.5, 0.0, 1.0) * edge;
                    color = vec4(tint.rgb * k * tint.a, 0.0);
                }
                """);
        adder = program("""
                #version 330 core
                void main() { gl_Position = vec4(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0, 0.0, 1.0); }
                """, """
                #version 330 core
                uniform sampler2D image, sum;
                uniform vec2 size;
                out vec4 color;
                const vec3 EYE = vec3(0.30, 0.55, 0.15);
                void main() {
                    vec3 s = texelFetch(sum, ivec2(gl_FragCoord.xy), 0).rgb;
                    if (dot(s, vec3(1.0)) < 0.003) discard;
                    vec3 here = texelFetch(image, ivec2(gl_FragCoord.xy), 0).rgb;
                    // La matière se devine au contraste avec ce qui l'entoure ; dans le noir complet, un gris moyen.
                    // Le plus sombre de cinq voisinages : à côté d'un faisceau, sa propre lumière ne doit pas compter comme fond.
                    vec2 uv = gl_FragCoord.xy / size, o = vec2(0.06 * size.y / size.x, 0.06);
                    float around = dot(textureLod(image, uv, 5.0).rgb, EYE);
                    for (int i = 0; i < 4; i++) around = min(around, dot(textureLod(image, uv + o * vec2(i < 2 ? i * 2 - 1 : 0, i < 2 ? 0 : i * 2 - 5), 5.0).rgb, EYE));
                    vec3 matter = mix(vec3(0.5), clamp(here / max(around, 0.004) * 0.5, 0.10, 1.2), smoothstep(0.004, 0.05, around));
                    s = 1.0 - exp(-1.5 * s);
                    color = vec4(s * matter * (1.0 - 0.6 * dot(here, EYE)), 0.0);
                }
                """);
        halo = program(common + """
                out vec2 uv;
                void main() {
                    int k = gl_VertexID;
                    uv = vec2(k == 1 || k == 2 || k == 4, k == 2 || k == 4 || k == 5) * 2.0 - 1.0;
                    vec4 c = viewProj * vec4(lamp, 1.0);
                    float s = 0.75 * viewProj[1][1] + 0.0;
                    // Taille constante dans le monde, mesurée sur l'axe vertical de l'écran.
                    float h = 0.8 * length(vec3(viewProj[0][1], viewProj[1][1], viewProj[2][1]));
                    gl_Position = c.w < 0.05 ? vec4(2.0) : c + vec4(uv * h * vec2(size.y / size.x, 1.0), 0.0, 0.0);
                }
                """, common + world + """
                in vec2 uv;
                void main() {
                    float d;
                    vec3 p = place(d);
                    float r = length(uv);
                    if (r >= 1.0) discard;
                    float hidden = smoothstep(-0.9, -0.45, length(p) - length(lamp));
                    float g = pow(1.0 - r, 3.0) * 0.38 + exp(-r * r * 40.0) * 0.22;
                    g *= clamp(length(lamp) * 0.5, 0.0, 1.0);
                    color = vec4(mix(tint.rgb, vec3(1.0), 0.15) * g * hidden * tint.a, 0.0);
                }
                """);
    }

    private static int program(String vertex, String fragment) {
        int p = GL33C.glCreateProgram(), v = shader(GL33C.GL_VERTEX_SHADER, vertex), f = shader(GL33C.GL_FRAGMENT_SHADER, fragment);
        GL33C.glAttachShader(p, v);
        GL33C.glAttachShader(p, f);
        GL33C.glLinkProgram(p);
        if (GL33C.glGetProgrami(p, GL33C.GL_LINK_STATUS) == 0) throw new IllegalStateException(GL33C.glGetProgramInfoLog(p));
        GL33C.glDeleteShader(v);
        GL33C.glDeleteShader(f);
        return p;
    }

    private static int shader(int type, String source) {
        int s = GL33C.glCreateShader(type);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // Source passée en octets : contourne un défaut de certains pilotes avec les tableaux de chaînes.
            ByteBuffer utf = MemoryUtil.memUTF8(source);
            GL33C.glShaderSource(s, stack.pointers(utf), stack.ints(utf.remaining() - 1));
            MemoryUtil.memFree(utf);
        }
        GL33C.glCompileShader(s);
        if (GL33C.glGetShaderi(s, GL33C.GL_COMPILE_STATUS) == 0) throw new IllegalStateException(GL33C.glGetShaderInfoLog(s));
        return s;
    }

    // ---------------------------------------------------------------- Iris

    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");
    private static Object manager;
    private static Method pipeline, noHand, textureId;
    private static Field targets;

    /** Avec un pack de shaders, la profondeur du monde est dans depthtex2 : celle de l'image principale n'est plus bonne. */
    private static int worldDepth(int fallback) {
        if (!IRIS) return fallback;
        try {
            if (pipeline == null) {
                manager = Class.forName("net.irisshaders.iris.Iris").getMethod("getPipelineManager").invoke(null);
                pipeline = manager.getClass().getMethod("getPipelineNullable");
            }
            Object p = pipeline.invoke(manager);
            if (p == null || !p.getClass().getName().equals("net.irisshaders.iris.pipeline.IrisRenderingPipeline")) return fallback;
            if (targets == null) {
                targets = p.getClass().getDeclaredField("renderTargets");
                targets.setAccessible(true);
                noHand = targets.getType().getMethod("getDepthTextureNoHand");
                textureId = noHand.getReturnType().getMethod("getTextureId");
            }
            int id = (Integer) textureId.invoke(noHand.invoke(targets.get(p)));
            return id > 0 ? id : fallback;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return fallback;
        }
    }
}
