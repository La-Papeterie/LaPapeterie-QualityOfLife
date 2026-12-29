package com.minephone.portes;

import com.minephone.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

/** Portes, portails, trappes et portes de garage qu'on peut commander à distance : Minecraft, et MalisisDoors s'il est là. */
public final class Portes {
    private Portes() {}

    private static final boolean MALISIS = Plat.loaded("malisisdoors");
    /** Un portail large est fait de plusieurs blocs voisins : au plus ce nombre bouge ensemble. */
    private static final int LARGE = 64;

    private static boolean battant(Block b) { return b instanceof FenceGateBlock || b instanceof TrapDoorBlock; }

    /** Bloc qui représente la porte, ou null si ce n'en est pas une. */
    public static BlockPos maitre(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (battant(s.getBlock())) { // le même coin, quel que soit le battant touché
            BlockPos m = p;
            for (BlockPos q : ensemble(l, p)) if (q.compareTo(m) < 0) m = q;
            return m;
        }
        BlockPos m = MALISIS ? Malisis.maitre(l, p) : null;
        if (m != null) return m;
        return s.getBlock() instanceof DoorBlock ? s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? p.below() : p.immutable() : null;
    }

    public static String genre(Level l, BlockPos p) {
        Block b = l.getBlockState(p).getBlock();
        return b instanceof FenceGateBlock ? "Portail" : b instanceof TrapDoorBlock ? "Trappe" : MALISIS && Malisis.garage(l, p) ? "Garage" : "Porte";
    }

    /** Le joueur a sur lui la clé de cette porte. */
    public static boolean cle(net.minecraft.world.entity.player.Player j, Level l, BlockPos p) {
        return MALISIS && Malisis.cle(j, Malisis.serrure(l, p));
    }

    private static boolean malisis(Level l, BlockPos p) { return MALISIS && Malisis.maitre(l, p) != null; }

    public static boolean ouverte(Level l, BlockPos p) {
        if (malisis(l, p)) return Malisis.ouverte(l, p);
        BlockState s = l.getBlockState(p);
        return s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN);
    }

    /** Battants voisins du même portail. */
    private static Set<BlockPos> ensemble(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        Set<BlockPos> vus = new LinkedHashSet<>();
        ArrayDeque<BlockPos> file = new ArrayDeque<>();
        vus.add(p.immutable());
        file.add(p.immutable());
        while (!file.isEmpty() && vus.size() < LARGE) {
            BlockPos q = file.poll();
            for (Direction d : Direction.values()) {
                BlockPos v = q.relative(d);
                BlockState o = l.getBlockState(v);
                if (o.is(s.getBlock()) && o.getValue(HorizontalDirectionalBlock.FACING).getAxis() == s.getValue(HorizontalDirectionalBlock.FACING).getAxis()
                        && vus.size() < LARGE && vus.add(v)) file.add(v);
            }
        }
        return vus;
    }

    /** Ouvre ou ferme ; rend le nouvel état. */
    public static boolean bascule(Level l, BlockPos p) {
        boolean ouvre = !ouverte(l, p);
        BlockState s = l.getBlockState(p);
        if (battant(s.getBlock())) {
            boolean bruit = false;
            for (BlockPos q : ensemble(l, p)) {
                if (malisis(l, q)) Malisis.mets(l, q, ouvre);
                else {
                    l.setBlock(q, l.getBlockState(q).setValue(BlockStateProperties.OPEN, ouvre), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
                    bruit = true;
                }
            }
            if (bruit) l.playSound(null, p, s.getBlock() instanceof FenceGateBlock ? ouvre ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE
                    : ouvre ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1, 1);
        } else if (malisis(l, p)) Malisis.mets(l, p, ouvre);
        else if (s.getBlock() instanceof DoorBlock b) {
            b.setOpen(null, l, s, p, ouvre);
            // l'autre vantail d'une porte double
            Direction f = s.getValue(DoorBlock.FACING);
            for (Direction d : new Direction[]{f.getClockWise(), f.getCounterClockWise()}) {
                BlockState o = l.getBlockState(p.relative(d));
                if (o.is(b) && o.getValue(DoorBlock.FACING) == f && o.getValue(DoorBlock.HINGE) != s.getValue(DoorBlock.HINGE) && o.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER)
                    b.setOpen(null, l, o, p.relative(d), ouvre);
            }
        }
        return ouvre;
    }
}
