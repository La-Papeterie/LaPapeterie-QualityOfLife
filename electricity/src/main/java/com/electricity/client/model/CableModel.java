package com.electricity.client.model;

import com.electricity.block.CableBlock;
import com.electricity.block.CableBlockEntity;
import com.electricity.block.CablePath;
import com.electricity.block.CablePath.Arm;
import com.electricity.grid.CableType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Câble souple, dessiné le long de {@link CablePath}. Deux raccords : un seul câble qui tourne. Trois ou plus : une boîte de dérivation.
 * La section 25 mm² est une torsade de quatre conducteurs (jaune, rouge, marron, rouge). Caché : le bloc qui le cache.
 */
final class CableModel extends Models.Fixed implements FabricBakedModel {
    /** Rayon des courbes, en pixels. */
    private static final float BEND = 2.6F;
    private static final int SIDES = 8, STRANDS = 4;
    private final TextureAtlasSprite box;

    CableModel(TextureAtlasSprite cable, TextureAtlasSprite box) {
        super(List.of(), cable);
        this.box = box;
    }

    private static boolean hidden(BlockState s) { return s.getValue(CableBlock.COVERED); }

    // ---------------------------------------------------------------- dessin

    @Override
    public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource random) {
        if (side != null || s == null || !(s.getBlock() instanceof CableBlock) || hidden(s)) return List.of();
        // Sans l'API de rendu de Fabric, les voisins sont inconnus : bras droits.
        List<Arm> arms = CablePath.arms(null, null, s);
        List<BakedQuad> out = new ArrayList<>(cables(s, arms).bake(sprite, true));
        if (arms.size() > 2) out.addAll(junction(s).bake(box, true));
        return out;
    }

    @Override public boolean useAmbientOcclusion() { return true; }
    @Override public boolean isVanillaAdapter() { return false; }

    @Override
    public void emitBlockQuads(BlockAndTintGetter view, BlockState s, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
        if (hidden(s)) {
            if (((FabricBlockView) view).getBlockEntityRenderData(pos) instanceof CableBlockEntity.Look l) cover(l.state(), l.entity() == null ? view : new Posed(view, pos, l), pos, random, ctx);
            return;
        }
        List<Arm> arms = CablePath.arms(view, pos, s);
        emit(cables(s, arms), sprite, ctx.getEmitter());
        if (arms.size() > 2) emit(junction(s), box, ctx.getEmitter());
    }

    /** Le monde comme si le bloc montré y était vraiment posé, avec son entité : les blocs décoratifs des mods y lisent leurs matières. */
    private record Posed(BlockAndTintGetter w, BlockPos at, CableBlockEntity.Look l) implements BlockAndTintGetter {
        @Override public float getShade(Direction d, boolean shade) { return w.getShade(d, shade); }
        @Override public net.minecraft.world.level.lighting.LevelLightEngine getLightEngine() { return w.getLightEngine(); }
        @Override public int getBlockTint(BlockPos p, net.minecraft.world.level.ColorResolver r) { return w.getBlockTint(p, r); }
        @Override public int getBrightness(net.minecraft.world.level.LightLayer k, BlockPos p) { return w.getBrightness(k, p); }
        @Override public int getRawBrightness(BlockPos p, int dark) { return w.getRawBrightness(p, dark); }
        @Override public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos p) { return p.equals(at) ? l.entity() : w.getBlockEntity(p); }
        @Override public BlockState getBlockState(BlockPos p) { return p.equals(at) ? l.state() : w.getBlockState(p); }
        @Override public net.minecraft.world.level.material.FluidState getFluidState(BlockPos p) { return w.getFluidState(p); }
        @Override public int getHeight() { return w.getHeight(); }
        @Override public int getMinBuildHeight() { return w.getMinBuildHeight(); }
        @Override public Object getBlockEntityRenderData(BlockPos p) { return p.equals(at) ? ((net.fabricmc.fabric.api.blockview.v2.RenderDataBlockEntity) l.entity()).getRenderData() : ((FabricBlockView) w).getBlockEntityRenderData(p); }
        @Override public boolean hasBiomes() { return ((FabricBlockView) w).hasBiomes(); }
        @Override public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getBiomeFabric(BlockPos p) { return ((FabricBlockView) w).getBiomeFabric(p); }
    }

    /** Bloc montré, avec son propre modèle et dans sa propre couche (verre teinté compris). */
    private static void cover(BlockState shown, BlockAndTintGetter view, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(shown);
        RenderMaterial material = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.fromRenderLayer(ItemBlockRenderTypes.getChunkRenderType(shown))).find();
        ctx.pushTransform(q -> {
            if (q.material().blendMode() == BlendMode.DEFAULT) q.material(material);
            return true;
        });
        ((FabricBakedModel) model).emitBlockQuads(view, shown, pos, random, ctx);
        ctx.popTransform();
    }

    /** Éclairage doux par sommet, d'après la vraie normale : le câble paraît rond au lieu d'être à facettes. */
    private static void emit(Mesh mesh, TextureAtlasSprite t, QuadEmitter e) {
        RenderMaterial flat = RendererAccess.INSTANCE.getRenderer().materialFinder().disableDiffuse(true).find();
        for (float[] q : mesh.quads) {
            for (int i = 0; i < 4; i++) {
                int a = i * Mesh.STRIDE;
                float nx = Math.abs(q[a + 5]), ny = q[a + 6], nz = Math.abs(q[a + 7]);
                float light = ny * ny * (ny > 0 ? 1 : 0.5F) + (1 - ny * ny) * (nx * 0.64F + nz * 0.80F) / Math.max(nx + nz, 1e-4F);
                // Reflet étroit en haut : le brillant de la gaine.
                light += 0.16F * (float) Math.exp(-(ny - 0.85F) * (ny - 0.85F) * 45);
                int v = Math.max(0, Math.min(255, Math.round(light * 238)));
                e.pos(i, q[a], q[a + 1], q[a + 2]).uv(i, t.getU(q[a + 3] * 16), t.getV(q[a + 4] * 16)).normal(i, q[a + 5], ny, q[a + 7]).color(i, 0xFF000000 | v << 16 | v << 8 | v);
            }
            e.material(flat);
            e.emit();
        }
    }

    // ---------------------------------------------------------------- formes

    private static Mesh cables(BlockState s, List<Arm> arms) {
        CableType type = ((CableBlock) s.getBlock()).cable();
        List<float[]> quads = new ArrayList<>();
        if (arms.isEmpty()) {
            float[] a = CablePath.rest(s), b = a.clone();
            int axis = CablePath.lying(s).ordinal();
            a[axis] -= 4;
            b[axis] += 4;
            sweep(quads, List.of(a, b), type, null, null, true, true);
        } else if (arms.size() == 1) {
            Arm a = arms.get(0);
            sweep(quads, a.points(), type, null, end(a), true, false);
        } else if (arms.size() == 2) {
            // Un seul câble, d'un voisin à l'autre.
            Arm a = arms.get(0), b = arms.get(1);
            List<float[]> path = new ArrayList<>(a.points());
            java.util.Collections.reverse(path);
            path.addAll(b.points().subList(1, b.points().size()));
            sweep(quads, path, type, end(a), end(b), false, false);
        } else for (Arm a : arms) sweep(quads, a.points(), type, null, end(a), false, false);
        return Mesh.of(quads);
    }

    /** Direction du bout, s'il se prolonge dans le câble voisin : la torsade doit y reprendre au même angle. */
    private static Direction end(Arm a) { return a.joined() ? a.dir() : null; }

    /** Ligne brisée aux coins arrondis, découpée en petits pas. */
    private static List<Vector3f> smooth(List<float[]> pts) {
        List<Vector3f> in = new ArrayList<>(), out = new ArrayList<>();
        for (float[] p : pts) {
            Vector3f v = new Vector3f(p[0], p[1], p[2]);
            if (in.isEmpty() || in.get(in.size() - 1).distance(v) > 0.05F) in.add(v);
        }
        out.add(in.get(0));
        for (int i = 1; i < in.size() - 1; i++) {
            Vector3f p = in.get(i), a = new Vector3f(in.get(i - 1)).sub(p), b = new Vector3f(in.get(i + 1)).sub(p);
            float la = a.length(), lb = b.length();
            if (a.dot(b) / (la * lb) < -0.999F) continue; // tout droit
            float r = Math.min(BEND, Math.min(la, lb) * 0.5F);
            Vector3f s = new Vector3f(p).add(a.mul(r / la)), e = new Vector3f(p).add(b.mul(r / lb));
            for (int k = 0; k <= 5; k++) {
                float t = k / 5F, u = 1 - t;
                out.add(new Vector3f(s).mul(u * u).add(new Vector3f(p).mul(2 * u * t)).add(new Vector3f(e).mul(t * t)));
            }
        }
        out.add(in.get(in.size() - 1));
        List<Vector3f> clean = new ArrayList<>();
        for (Vector3f v : out) if (clean.isEmpty() || clean.get(clean.size() - 1).distance(v) > 0.05F) clean.add(v);
        return clean;
    }

    /** Gaine ou torsade le long d'un tracé. from, to : direction du câble voisin à chaque bout, ou null. */
    private static void sweep(List<float[]> quads, List<float[]> pts, CableType type, Direction from, Direction to, boolean capA, boolean capB) {
        List<Vector3f> path = smooth(pts);
        if (path.size() < 2) return;
        boolean twisted = type == CableType.MM25;
        if (twisted) path = steps(path, 1.3F);
        int n = path.size();
        Vector3f[] t = new Vector3f[n], a = new Vector3f[n], b = new Vector3f[n];
        float[] len = new float[n];
        for (int i = 0; i < n; i++) {
            t[i] = new Vector3f(path.get(Math.min(i + 1, n - 1))).sub(path.get(Math.max(i - 1, 0))).normalize();
            Vector3f u = i > 0 ? new Vector3f(a[i - 1]) : Math.abs(t[0].y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            a[i] = u.sub(new Vector3f(t[i]).mul(u.dot(t[i]))).normalize();
            b[i] = new Vector3f(t[i]).cross(a[i]);
            len[i] = i == 0 ? 0 : len[i - 1] + path.get(i).distance(path.get(i - 1));
        }
        if (!twisted) {
            tube(quads, path, t, a, b, len, (float) type.radius, SIDES, 0, 1, capA, capB);
            return;
        }
        // La torsade fait un nombre entier de tours entre deux câbles, plus l'écart entre les deux repères.
        float start = from == null ? 0 : angle(from, a[0], b[0]), stop = to == null ? start : angle(to, a[n - 1], b[n - 1]), gap = (float) Math.IEEEremainder(stop - start, 2 * Math.PI);
        float turn = (float) (2 * Math.PI * Math.max(1, Math.round(len[n - 1] / 9))) + gap, r = (float) type.radius * 0.46F, off = (float) type.radius - r;
        for (int k = 0; k < STRANDS; k++) {
            List<Vector3f> strand = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                double p = start + turn * len[i] / len[n - 1] + k * Math.PI / 2;
                strand.add(new Vector3f(path.get(i)).add(new Vector3f(a[i]).mul(off * (float) Math.cos(p))).add(new Vector3f(b[i]).mul(off * (float) Math.sin(p))));
            }
            tube(quads, strand, t, a, b, len, r, 6, k / (float) STRANDS, 1F / STRANDS, capA, capB);
        }
    }

    /** Angle, dans le repère du câble, d'un axe du monde choisi d'après la seule face traversée : le même des deux côtés. */
    private static float angle(Direction d, Vector3f a, Vector3f b) {
        Vector3f u = d.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        return (float) Math.atan2(u.dot(b), u.dot(a));
    }

    private static List<Vector3f> steps(List<Vector3f> in, float step) {
        List<Vector3f> out = new ArrayList<>();
        out.add(in.get(0));
        for (int i = 1; i < in.size(); i++) {
            Vector3f p = in.get(i - 1), q = in.get(i);
            int n = Math.max(1, Math.round(p.distance(q) / step));
            for (int k = 1; k <= n; k++) out.add(new Vector3f(p).lerp(q, k / (float) n));
        }
        return out;
    }

    private static void tube(List<float[]> quads, List<Vector3f> path, Vector3f[] t, Vector3f[] a, Vector3f[] b, float[] len, float r, int sides, float u0, float uw, boolean capA, boolean capB) {
        for (int i = 0; i < path.size() - 1; i++) {
            float v0 = len[i] / 16 % 1, v1 = Math.min(1, v0 + (len[i + 1] - len[i]) / 16);
            for (int k = 0; k < sides; k++) {
                float[] q = new float[4 * Mesh.STRIDE];
                put(q, 0, path.get(i), a[i], b[i], r, k, sides, u0, uw, v0);
                put(q, 1, path.get(i), a[i], b[i], r, k + 1, sides, u0, uw, v0);
                put(q, 2, path.get(i + 1), a[i + 1], b[i + 1], r, k + 1, sides, u0, uw, v1);
                put(q, 3, path.get(i + 1), a[i + 1], b[i + 1], r, k, sides, u0, uw, v1);
                quads.add(q);
            }
        }
        if (capA) cap(quads, path.get(0), new Vector3f(t[0]).negate(), a[0], new Vector3f(b[0]).negate(), r, sides, u0 + uw / 2);
        int n = path.size() - 1;
        if (capB) cap(quads, path.get(n), t[n], a[n], b[n], r, sides, u0 + uw / 2);
    }

    private static void put(float[] q, int i, Vector3f c, Vector3f a, Vector3f b, float r, int k, int sides, float u0, float uw, float v) {
        double p = 2 * Math.PI * k / sides;
        float x = (float) Math.cos(p), y = (float) Math.sin(p), nx = a.x * x + b.x * y, ny = a.y * x + b.y * y, nz = a.z * x + b.z * y;
        set(q, i, (c.x + nx * r) / 16, (c.y + ny * r) / 16, (c.z + nz * r) / 16, u0 + uw * k / sides, v, nx, ny, nz);
    }

    private static void set(float[] q, int i, float... v) { System.arraycopy(v, 0, q, i * Mesh.STRIDE, Mesh.STRIDE); }

    private static void cap(List<float[]> quads, Vector3f c, Vector3f n, Vector3f a, Vector3f b, float r, int sides, float u) {
        for (int k = 0; k < sides; k += 2) {
            float[] q = new float[4 * Mesh.STRIDE];
            set(q, 0, c.x / 16, c.y / 16, c.z / 16, u, 0.5F, n.x, n.y, n.z);
            for (int j = 0; j < 3; j++) {
                double p = 2 * Math.PI * (k + j) / sides;
                float x = (float) Math.cos(p) * r, y = (float) Math.sin(p) * r;
                set(q, j + 1, (c.x + a.x * x + b.x * y) / 16, (c.y + a.y * x + b.y * y) / 16, (c.z + a.z * x + b.z * y) / 16, u, 0.5F, n.x, n.y, n.z);
            }
            quads.add(q);
        }
    }

    /** Boîte de dérivation posée sur la surface du câble : socle, couvercle légèrement en retrait. */
    private static Mesh junction(BlockState s) {
        Direction out = s.getValue(CableBlock.REST).getOpposite();
        float r = (float) ((CableBlock) s.getBlock()).cable().radius, w = 2 + r * 0.9F, h = 1.1F + 2 * r;
        Vector3f n = new Vector3f(out.getStepX(), out.getStepY(), out.getStepZ()), u = out.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), v = new Vector3f(n).cross(u);
        Vector3f c = new Vector3f(8, 8, 8).sub(new Vector3f(n).mul(8));
        List<float[]> quads = new ArrayList<>();
        slab(quads, c, n, u, v, 0, h * 0.7F, w, w * 0.96F, false);
        slab(quads, new Vector3f(c), n, u, v, h * 0.7F, h, w * 1.04F, w * 0.94F, true);
        return Mesh.of(quads);
    }

    private static void slab(List<float[]> quads, Vector3f c, Vector3f n, Vector3f u, Vector3f v, float h0, float h1, float w0, float w1, boolean lid) {
        int[][] k = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            int[] p = k[i], q = k[(i + 1) % 4];
            Vector3f side = new Vector3f(u).mul((p[0] + q[0]) / 2F).add(new Vector3f(v).mul((p[1] + q[1]) / 2F));
            float[] f = new float[4 * Mesh.STRIDE];
            corner(f, 0, c, n, u, v, h0, p, w0, 0.02F, 0.98F, side);
            corner(f, 1, c, n, u, v, h0, q, w0, 0.98F, 0.98F, side);
            corner(f, 2, c, n, u, v, h1, q, w1, 0.98F, 0.90F, side);
            corner(f, 3, c, n, u, v, h1, p, w1, 0.02F, 0.90F, side);
            quads.add(f);
        }
        if (!lid) return;
        float[] f = new float[4 * Mesh.STRIDE];
        for (int i = 0; i < 4; i++) corner(f, i, c, n, u, v, h1, k[i], w1, (k[i][0] + 1) / 2F, (k[i][1] + 1) / 2F * 0.88F, n);
        quads.add(f);
    }

    private static void corner(float[] f, int i, Vector3f c, Vector3f n, Vector3f u, Vector3f v, float h, int[] k, float w, float tu, float tv, Vector3f normal) {
        Vector3f p = new Vector3f(c).add(new Vector3f(n).mul(h)).add(new Vector3f(u).mul(k[0] * w)).add(new Vector3f(v).mul(k[1] * w));
        set(f, i, p.x / 16, p.y / 16, p.z / 16, tu, tv, normal.x, normal.y, normal.z);
    }
}
