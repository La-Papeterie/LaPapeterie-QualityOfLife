package fr.lapapeterie.vehicules.station;

import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Positions des pompes chargées côté serveur, pour retrouver celles qui sont reliées
 * à un totem (outil de liaison) et leur propager les changements de prix.
 */
public final class StationRegistry {
    private static final Map<ResourceKey<Level>, Set<BlockPos>> PUMPS = new HashMap<>();

    private StationRegistry() {}

    public static void addPump(Level level, BlockPos pos) {
        PUMPS.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(pos.immutable());
    }

    public static void removePump(Level level, BlockPos pos) {
        Set<BlockPos> set = PUMPS.get(level.dimension());
        if (set != null) {
            set.remove(pos);
        }
    }

    public static void clear() {
        PUMPS.clear();
    }

    /** Pompes chargées de ce monde. */
    public static List<PompeBlockEntity> pumps(Level level) {
        List<PompeBlockEntity> result = new ArrayList<>();
        for (BlockPos pos : new ArrayList<>(PUMPS.getOrDefault(level.dimension(), Set.of()))) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof PompeBlockEntity pump) {
                result.add(pump);
            }
        }
        return result;
    }

    /** Pompes chargées reliées à ce totem. */
    public static List<PompeBlockEntity> linkedPumps(Level level, BlockPos totem) {
        List<PompeBlockEntity> result = new ArrayList<>();
        Set<BlockPos> set = PUMPS.get(level.dimension());
        if (set == null) {
            return result;
        }
        for (BlockPos pos : new ArrayList<>(set)) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof PompeBlockEntity pump
                    && totem.equals(pump.getLinkedTotem())) {
                result.add(pump);
            }
        }
        return result;
    }
}
