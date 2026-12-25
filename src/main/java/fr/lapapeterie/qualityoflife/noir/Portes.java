package fr.lapapeterie.qualityoflife.noir;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Une porte pleine fermée arrête la lumière, du côté de son panneau seulement : sa case reste éclairée par la pièce.
 * Rien que l'état du bloc : le moteur de lumière du serveur tourne hors du fil principal.
 */
public final class Portes {
    /** Portes qui laissent voir à travers. */
    private static final String[] AJOUREES = {"glass", "saloon", "jail", "shoji", "automatic", "bars"};
    private static final Map<Block, Boolean> PLEINES = new ConcurrentHashMap<>();

    private Portes() {}

    /** Côté bouché par le panneau, ou null si la porte est ouverte, ajourée, ou si ce n'est pas une porte. */
    public static Direction bouche(BlockState s) {
        if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.OPEN)) return null;
        boolean pleine = PLEINES.computeIfAbsent(s.getBlock(), b -> s.getSoundType() != SoundType.GLASS && !ajouree(BuiltInRegistries.BLOCK.getKey(b).getPath()));
        return pleine ? s.getValue(DoorBlock.FACING).getOpposite() : null;
    }

    static boolean ajouree(String nom) {
        for (String a : AJOUREES) if (nom.contains(a)) return true;
        return false;
    }
}
