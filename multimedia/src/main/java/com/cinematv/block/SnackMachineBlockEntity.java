package com.cinematv.block;

import com.cinematv.CinemaTV;
import com.cinematv.cinema.Snack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Machine à pop-corn ou distributeur de snacks : un prix par article (centimes, 0 = pas en vente). */
public class SnackMachineBlockEntity extends ShopBlockEntity {
    public final long[] price = new long[Snack.ALL.length];

    public SnackMachineBlockEntity(BlockPos pos, BlockState state) {
        super(CinemaTV.SNACK_MACHINE_BE.get(), pos, state);
        for (Snack s : Snack.ALL) price[s.ordinal()] = sells(s) ? s.price : 0;
    }

    public boolean sells(Snack s) {
        return getBlockState().getBlock() instanceof SnackMachineBlock b && b.popcorn == s.popcorn();
    }

    @Override
    protected void writeSettings(CompoundTag t) {
        for (Snack s : Snack.ALL) t.putLong(s.key(), price[s.ordinal()]);
    }

    @Override
    protected void readSettings(CompoundTag t) {
        for (Snack s : Snack.ALL)
            if (t.contains(s.key())) price[s.ordinal()] = sells(s) ? Math.max(0, Math.min(1_000_000, t.getLong(s.key()))) : 0;
    }
}
