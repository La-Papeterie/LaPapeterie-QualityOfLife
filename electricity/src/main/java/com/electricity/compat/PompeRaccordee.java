package com.electricity.compat;

import com.electricity.bord.FlottaisonBlock;
import com.flowcraft.block.Outlet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Pompe de ballast à laquelle les tuyaux de Flowcraft se raccordent, de tous les côtés. À ne charger qu'avec Flowcraft. */
public final class PompeRaccordee extends FlottaisonBlock implements Outlet {
    public PompeRaccordee(Properties p) { super(p, true); }

    /** Toujours fermée pour Flowcraft : son eau est comptée par le bateau. */
    @Override public boolean isOpen(BlockState s) { return false; }
    @Override public boolean fedFrom(BlockState s, Direction d) { return true; }
    @Override public List<BlockPos> feeds(BlockState s, BlockPos p) { return List.of(); }
    @Override public List<Spout> spouts(BlockState s) { return List.of(); }
}
