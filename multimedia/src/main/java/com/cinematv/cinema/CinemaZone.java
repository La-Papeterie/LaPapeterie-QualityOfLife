package com.cinematv.cinema;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.VideoScreenBlockEntity;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * À quelle salle appartient chaque endroit autour d'un ordinateur : on avance dans l'air, de proche en proche, à la fois depuis
 * l'écran de chaque salle. Un mur ou une porte arrête ; si deux salles communiquent, l'écran le plus proche l'emporte.
 * Ce qu'aucun écran n'atteint revient à l'ordinateur qui s'y trouve (cabine de projection). Côté serveur comme côté joueur.
 */
public final class CinemaZone {
    private static final int R = CinemaServer.RANGE, RY = CinemaServer.RANGE_Y, W = 2 * R + 1, H = 2 * RY + 1;
    /** Assez pour la plus grande salle ; borne le calcul quand une salle est ouverte sur l'extérieur. */
    private static final int MAX_HALL = 150_000, MAX_BOOTH = 30_000;
    private static final int KEEP = 60;

    private record Key(int level, BlockPos center) {}

    private static final Map<Key, CinemaZone> CACHE = new ConcurrentHashMap<>();

    private final int x0, y0, z0;
    private final long at;
    private final List<BlockPos> rooms = new ArrayList<>();
    /** 0 : aucune salle ; sinon numéro de la salle + 1, négatif si c'est par son ordinateur. */
    private final byte[] cells = new byte[W * H * W];

    /** Autour de {@code center} (l'ordinateur d'une salle), gardé trois secondes. */
    public static CinemaZone of(Level level, BlockPos center) {
        Key k = new Key(System.identityHashCode(level), center.immutable());
        CinemaZone z = CACHE.get(k);
        if (z != null && Math.abs(level.getGameTime() - z.at) < KEEP) return z;
        if (CACHE.size() > 12) CACHE.clear();
        CACHE.put(k, z = new CinemaZone(level, center));
        return z;
    }

    /** Un écran ou un ordinateur a changé de salle. */
    public static void forget() {
        CACHE.clear();
    }

    /** Salle de cet endroit (position de son ordinateur), ou null. */
    public BlockPos room(BlockPos p) {
        int c = find(p);
        return c == 0 ? null : rooms.get(Math.abs(c) - 1);
    }

    /** Dans une salle, devant son écran : pas seulement près de son ordinateur. */
    public boolean hall(BlockPos p) {
        return find(p) > 0;
    }

    private int find(BlockPos p) {
        int c = cell(p);
        if (c != 0) return c;
        for (Direction d : Direction.values()) { // appareil encastré dans un mur ou un plafond
            int n = cell(p.relative(d));
            if (n > 0 || c == 0) c = n;
        }
        return c;
    }

    private int cell(BlockPos p) {
        int i = index(p.getX() - x0, p.getY() - y0, p.getZ() - z0);
        return i < 0 ? 0 : cells[i];
    }

    private static int index(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= W ? -1 : (y * W + z) * W + x;
    }

    private CinemaZone(Level level, BlockPos center) {
        x0 = center.getX() - R;
        y0 = center.getY() - RY;
        z0 = center.getZ() - R;
        at = level.getGameTime();
        List<BlockEntity> all = CinemaServer.around(level, center);
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        for (BlockEntity be : all) {
            if (!(be instanceof ScreenBlockEntity || be instanceof VideoScreenBlockEntity)) continue;
            BlockPos pc = CinemaServer.linked(be), p = be.getBlockPos();
            if (pc == null || !CinemaServer.isRoom(level, pc)) continue;
            BlockState s = be.getBlockState();
            // Écran encastré : on ne part que du côté spectateurs, pas de la salle de derrière
            if (wall(s, level, p) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) p = p.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING));
            seed(p, number(pc), queue);
        }
        fill(level, queue, MAX_HALL);
        queue.clear();
        for (BlockEntity be : all)
            if (be instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled) seed(be.getBlockPos(), -number(be.getBlockPos()), queue);
        fill(level, queue, MAX_BOOTH);
    }

    private int number(BlockPos pc) {
        int i = rooms.indexOf(pc);
        if (i >= 0) return i + 1;
        if (rooms.size() < 126) rooms.add(pc.immutable());
        return rooms.size();
    }

    private void seed(BlockPos p, int room, IntArrayFIFOQueue queue) {
        int i = index(p.getX() - x0, p.getY() - y0, p.getZ() - z0);
        if (i < 0 || cells[i] != 0) return;
        cells[i] = (byte) room;
        queue.enqueue(i);
    }

    private void fill(Level level, IntArrayFIFOQueue queue, int max) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; !queue.isEmpty() && n < max; n++) {
            int i = queue.dequeueInt(), x = i % W, z = i / W % W, y = i / W / W;
            for (Direction d : Direction.values()) {
                int j = index(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                if (j < 0 || cells[j] != 0) continue;
                p.set(x0 + x + d.getStepX(), y0 + y + d.getStepY(), z0 + z + d.getStepZ());
                if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4) || wall(level.getBlockState(p), level, p)) continue;
                cells[j] = cells[i];
                queue.enqueue(j);
            }
        }
    }

    /** Mur, vitre, ou porte même ouverte. */
    private static boolean wall(BlockState s, Level level, BlockPos p) {
        return !s.isAir() && (s.hasProperty(BlockStateProperties.OPEN) || s.isCollisionShapeFullBlock(level, p));
    }
}
