package com.electricity.block;

import net.minecraft.world.level.block.state.BlockState;

/** Entité de bloc qui montre un autre bloc à sa place. */
public interface Covered {
    /** Bloc montré, ou null. */
    BlockState getCover();
}
