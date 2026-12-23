package com.electricity.client;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Blocs lumineux des autres mods de La Papeterie : leur lumière prend leur couleur. Les blocs sont retrouvés au chargement des chunks. */
public final class FixedLights {
    /** Couleur de la lumière de chaque bloc. Un bloc absent du jeu est ignoré. */
    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("multimedia:panneau_led_hexagonal", 0xD8E8FF), Map.entry("multimedia:spot_led", 0xFFF1DC), Map.entry("multimedia:exit_sign", 0x24E060),
            Map.entry("multimedia:popcorn_machine", 0xFFAE52), Map.entry("multimedia:snack_machine", 0xCFE2FF), Map.entry("multimedia:ticket_machine", 0x5FB0FF),
            Map.entry("multimedia:ticket_scanner", 0x58FF8A), Map.entry("multimedia:pole", 0xC04BFF),
            Map.entry("lapapeterie_mtr:ecran_departs", 0x5C8DFF), Map.entry("lapapeterie_mtr:ecran_arrivees", 0x5CD08A), Map.entry("lapapeterie_mtr:ecran_vols_departs", 0x5C8DFF),
            Map.entry("lapapeterie_mtr:ecran_vols_arrivees", 0x5C8DFF), Map.entry("lapapeterie_mtr:ecran_porte", 0x5C8DFF),
            Map.entry("malisisdoors:forcefield", 0x4FB4FF),
            Map.entry("lapapeterie_economie:distributeur", 0x4FA0FF), Map.entry("lapapeterie_economie:borne_dab", 0x4FA0FF), Map.entry("lapapeterie_economie:caisse_auto", 0x9CC8FF), Map.entry("lapapeterie_economie:frigo", 0xD6E8FF),
            Map.entry("lapapeterie_vehicules:pompe_a_essence", 0xE8F0FF), Map.entry("lapapeterie_vehicules:borne_prefecture", 0x7FB2FF));
    private static final Map<Block, Integer> TABLE = new IdentityHashMap<>();
    private static final Map<BlockPos, BlockState> FOUND = new ConcurrentHashMap<>();

    private FixedLights() {}

    static void init() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> scan(chunk));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> FOUND.keySet().removeIf(p -> new ChunkPos(p).equals(chunk.getPos())));
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> FOUND.clear());
        LightPass.SOURCES.add(FixedLights::lights);
    }

    private static Map<Block, Integer> table() {
        if (TABLE.isEmpty()) {
            COLORS.forEach((id, c) -> BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(id)).ifPresent(b -> TABLE.put(b, c)));
            TABLE.put(Blocks.AIR, 0); // table faite, même si aucun de ces mods n'est là
        }
        return TABLE;
    }

    private static boolean listed(BlockState s) { return !s.isAir() && table().containsKey(s.getBlock()); }

    private static void scan(LevelChunk chunk) {
        if (table().size() < 2) return;
        FOUND.keySet().removeIf(p -> new ChunkPos(p).equals(chunk.getPos()));
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            // La palette de la section dit d'avance s'il y en a.
            if (section.hasOnlyAir() || !section.maybeHas(FixedLights::listed)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = section.getBlockState(x, y, z);
                if (listed(s)) FOUND.put(new BlockPos(chunk.getPos().getMinBlockX() + x, y0 + y, chunk.getPos().getMinBlockZ() + z), s);
            }
        }
    }

    /** Un bloc a changé chez le joueur. */
    public static void changed(BlockPos p, BlockState now) {
        if (listed(now)) FOUND.put(p.immutable(), now);
        else FOUND.remove(p);
    }

    private static void lights(List<LightPass.Light> out) {
        Set<Long> cells = new HashSet<>();
        for (var e : FOUND.entrySet()) {
            BlockPos p = e.getKey();
            int light = e.getValue().getLightEmission();
            if (light == 0 || p.getCenter().distanceToSqr(LightPass.camera) > 48 * 48) continue;
            // Un groupe de blocs voisins ne compte que pour une source.
            if (!cells.add(BlockPos.asLong(Math.floorDiv(p.getX(), 3), Math.floorDiv(p.getY(), 3), Math.floorDiv(p.getZ(), 3)) * 31 + e.getValue().getBlock().hashCode())) continue;
            out.add(LightPass.colored(p, p.getCenter(), table().get(e.getValue().getBlock()), (float) Math.pow(light / 15.0, 1.8), false, false));
        }
    }
}
