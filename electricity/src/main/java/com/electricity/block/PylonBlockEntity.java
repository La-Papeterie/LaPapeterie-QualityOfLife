package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Copie, pour les joueurs, des lignes de ce support ; les vraies sont dans le réseau ({@link Node#lines}). */
public class PylonBlockEntity extends Synced {
    public long[] lines = {};

    public PylonBlockEntity(BlockPos pos, BlockState s) { super(ElectricityMod.PYLON_ENTITY, pos, s); }

    public PylonStyle style() { return ((PylonBlock) getBlockState().getBlock()).style; }

    public void show(Node n) {
        long[] now = n == null ? new long[0] : n.lines.stream().mapToLong(Long::longValue).toArray();
        if (Arrays.equals(now, lines)) return;
        lines = now;
        sync();
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLongArray("lines", lines);
    }

    @Override
    public void load(CompoundTag t) {
        lines = t.getLongArray("lines");
        super.load(t);
    }
}
