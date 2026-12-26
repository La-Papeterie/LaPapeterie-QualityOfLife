package com.electricity.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Bloc qui fait partie du réseau électrique. */
public interface GridBlock {
    Node.Kind kind();

    /** Côtés raccordables : un bit par direction. */
    int faces(BlockState state);

    /** Borne où arrive un câble sur cette face de l'appareil. */
    default Port port(BlockState state, Direction face) { return Port.ANY; }

    default CableType cable() { return CableType.MM1_5; }

    static int bit(Direction d) { return 1 << d.ordinal(); }

    /** Arrivée d'un équipement qu'on vient de poser : par le haut. 0 pour ce qui n'a pas deux bornes. */
    static int arrival(Node.Kind k) { return k == Node.Kind.PANEL || k.distributes() ? bit(Direction.UP) : 0; }

    /** Un câble se raccorde-t-il au voisin situé du côté d ? */
    static boolean accepts(BlockGetter level, BlockPos cable, Direction d) {
        BlockPos p = cable.relative(d);
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof GridBlock g) return (g.faces(s) & bit(d.getOpposite())) != 0;
        return com.electricity.compat.Furniture.is(level, p);
    }

    /** À appeler depuis onPlace. */
    static void placed(BlockState s, Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl && s.getBlock() instanceof GridBlock g) Grid.of(sl).put(pos, g.kind(), g.faces(s), g.cable());
    }

    /** À appeler depuis onRemove. */
    static void removed(BlockState s, BlockState now, Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl && !s.is(now.getBlock())) Grid.of(sl).remove(pos);
    }
}
