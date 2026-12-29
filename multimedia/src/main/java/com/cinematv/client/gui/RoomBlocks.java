package com.cinematv.client.gui;

import com.cinematv.cinema.CinemaServer;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Les blocs des pièces où se trouvent les enceintes, pour les plans 3D du logiciel de gestion. On avance dans l'air depuis
 * chaque appareil ; un mur ou une porte arrête, comme dans {@code CinemaZone}. Lu dans les chunks du joueur : le serveur n'y est pour rien.
 */
final class RoomBlocks {
    private static final int R = CinemaServer.RANGE, RY = CinemaServer.RANGE_Y, W = 2 * R + 1, H = 2 * RY + 1;
    /** Borne le calcul quand un appareil est dehors. */
    private static final int MAX = 150_000;
    private static final Direction[] DIRS = Direction.values();

    private RoomBlocks() {}

    /** Case par case, de bas en haut : 0 rien, 1 air de la pièce, sinon 2 + numéro du bloc dans {@code pal}. Suite de « valeur,nombre » en base 36. */
    static JsonObject scan(Level level, BlockPos center, List<BlockPos> from) {
        int x0 = center.getX() - R, y0 = center.getY() - RY, z0 = center.getZ() - R;
        boolean[] in = new boolean[W * H * W];
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (BlockPos s : from) {
            seed(level, p.set(s), x0, y0, z0, in, queue);
            for (Direction d : DIRS) seed(level, p.setWithOffset(s, d), x0, y0, z0, in, queue); // enceinte encastrée
        }
        for (int n = 0; !queue.isEmpty() && n < MAX; n++) {
            int i = queue.dequeueInt(), x = i % W, z = i / W % W, y = i / W / W;
            for (Direction d : DIRS) seed(level, p.set(x0 + x + d.getStepX(), y0 + y + d.getStepY(), z0 + z + d.getStepZ()), x0, y0, z0, in, queue);
        }
        int[] a = {W, H, W}, b = {-1, -1, -1};
        for (int i = 0; i < in.length; i++) {
            if (!in[i]) continue;
            int[] c = {i % W, i / W / W, i / W % W};
            for (int k = 0; k < 3; k++) {
                a[k] = Math.min(a[k], c[k]);
                b[k] = Math.max(b[k], c[k]);
            }
        }
        JsonObject o = new JsonObject();
        if (b[0] < 0) return o;
        for (int k = 0; k < 3; k++) { // les murs autour
            a[k]--;
            b[k]++;
        }
        Map<String, Integer> pal = new LinkedHashMap<>();
        JsonArray blocks = new JsonArray();
        StringBuilder out = new StringBuilder();
        int last = -1, run = 0;
        for (int y = a[1]; y <= b[1]; y++)
            for (int z = a[2]; z <= b[2]; z++)
                for (int x = a[0]; x <= b[0]; x++) {
                    boolean room = is(in, x, y, z);
                    int v = room ? 1 : 0;
                    if (room || beside(in, x, y, z)) {
                        BlockState s = level.getBlockState(p.set(x0 + x, y0 + y, z0 + z));
                        if (!s.isAir()) v = 2 + number(level, p, s, room, pal, blocks);
                    }
                    if (v != last && run > 0) add(out, last, run);
                    run = v == last ? run + 1 : 1;
                    last = v;
                }
        add(out, last, run);
        o.addProperty("x", x0 + a[0] - center.getX());
        o.addProperty("y", y0 + a[1] - center.getY());
        o.addProperty("z", z0 + a[2] - center.getZ());
        o.addProperty("w", b[0] - a[0] + 1);
        o.addProperty("h", b[1] - a[1] + 1);
        o.addProperty("l", b[2] - a[2] + 1);
        o.add("pal", blocks);
        o.addProperty("c", out.toString());
        return o;
    }

    private static void add(StringBuilder out, int v, int n) {
        out.append(Integer.toString(v, 36)).append(',').append(Integer.toString(n, 36)).append(',');
    }

    private static void seed(Level level, BlockPos p, int x0, int y0, int z0, boolean[] in, IntArrayFIFOQueue queue) {
        int x = p.getX() - x0, y = p.getY() - y0, z = p.getZ() - z0;
        if (x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= W) return;
        int i = (y * W + z) * W + x;
        if (in[i] || !level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) return;
        BlockState s = level.getBlockState(p);
        if (!s.isAir() && (s.hasProperty(BlockStateProperties.OPEN) || s.isCollisionShapeFullBlock(level, p))) return;
        in[i] = true;
        queue.enqueue(i);
    }

    private static boolean is(boolean[] in, int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < W && y < H && z < W && in[(y * W + z) * W + x];
    }

    private static boolean beside(boolean[] in, int x, int y, int z) {
        return is(in, x - 1, y, z) || is(in, x + 1, y, z) || is(in, x, y - 1, z) || is(in, x, y + 1, z) || is(in, x, y, z - 1) || is(in, x, y, z + 1);
    }

    /** Couleur de carte, puis boîte du bloc en seizièmes, puis 1 s'il est dans la pièce et 0 si c'est un mur. */
    private static int number(Level level, BlockPos p, BlockState s, boolean room, Map<String, Integer> pal, JsonArray blocks) {
        int rgb = s.getMapColor(level, p).col;
        if (rgb == 0) rgb = 0x9FB6C4; // vitre
        var shape = s.getShape(level, p);
        AABB b = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        int[] v = {rgb, part(b.minX), part(b.minY), part(b.minZ), part(b.maxX), part(b.maxY), part(b.maxZ), room ? 1 : 0};
        return pal.computeIfAbsent(java.util.Arrays.toString(v), k -> {
            JsonArray j = new JsonArray();
            for (int i : v) j.add(i);
            blocks.add(j);
            return blocks.size() - 1;
        });
    }

    private static int part(double v) {
        return (int) Math.round(Math.max(0, Math.min(1, v)) * 16);
    }

    /** Pour la boîte de nuit : toutes les enceintes autour de l'ordinateur ; pour une salle : les siennes et ses écrans. */
    static List<BlockPos> sources(Level level, BlockPos pc, boolean club) {
        List<BlockPos> out = new ArrayList<>();
        for (var be : CinemaServer.around(level, pc)) {
            boolean speaker = be instanceof com.cinematv.block.ClubDeviceBlockEntity c && c.kind().isSpeaker();
            if (club ? speaker : pc.equals(CinemaServer.linked(be)) && (speaker || be instanceof com.cinematv.block.ScreenBlockEntity || be instanceof com.cinematv.block.VideoScreenBlockEntity))
                out.add(be.getBlockPos());
        }
        if (out.isEmpty()) out.add(pc);
        return out;
    }
}
