package fr.lapapeterie.qualityoflife.noir;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Une porte, une trappe ou une porte de garage (MalisisDoors) pleine et fermée arrête la lumière, du côté de son panneau seulement : sa case reste éclairée par la pièce.
 * Rien que l'état du bloc : le moteur de lumière du serveur tourne hors du fil principal.
 */
public final class Portes {
    /** Portes qui laissent voir à travers. */
    private static final String[] AJOUREES = {"glass", "saloon", "jail", "shoji", "automatic", "bars"};
    private static final Map<Block, Boolean> PLEINES = new ConcurrentHashMap<>(), GARAGES = new ConcurrentHashMap<>();

    private Portes() {}

    /** Côté bouché par le panneau, ou null si la porte est ouverte, ajourée, ou si ce n'est pas une porte. */
    public static Direction bouche(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof DoorBlock) return !s.getValue(DoorBlock.OPEN) && pleine(s) ? s.getValue(DoorBlock.FACING).getOpposite() : null;
        if (b instanceof TrapDoorBlock) return s.getValue(TrapDoorBlock.OPEN) || !pleine(s) ? null : s.getValue(TrapDoorBlock.HALF) == Half.TOP ? Direction.UP : Direction.DOWN;
        if (b instanceof HorizontalDirectionalBlock && s.hasProperty(BlockStateProperties.POWERED) && !s.getValue(BlockStateProperties.POWERED) && garage(b) && pleine(s))
            return s.getValue(HorizontalDirectionalBlock.FACING).getOpposite(); // le tablier est côté garage
        return null;
    }

    private static boolean pleine(BlockState s) {
        return PLEINES.computeIfAbsent(s.getBlock(), b -> s.getSoundType() != SoundType.GLASS && !ajouree(BuiltInRegistries.BLOCK.getKey(b).getPath()));
    }

    private static boolean garage(Block b) {
        return GARAGES.computeIfAbsent(b, k -> garage(BuiltInRegistries.BLOCK.getKey(k).toString()));
    }

    static boolean garage(String id) { return id.startsWith("malisisdoors:garage_door"); }

    static boolean ajouree(String nom) {
        for (String a : AJOUREES) if (nom.contains(a)) return true;
        return false;
    }
}
