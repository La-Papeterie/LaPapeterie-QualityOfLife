package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.compat.Furniture;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Lampes branchées sur la prise. */
public class OutletBlockEntity extends Synced implements PowerUser {
    /** Longueur d'un cordon, en blocs. */
    public static final double CORD = 6;
    public final LongLinkedOpenHashSet lamps = new LongLinkedOpenHashSet();
    public boolean live;
    protected double volts;
    private int ticks;

    public OutletBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.OUTLET_ENTITY, pos, state); }

    @Override
    public void onPower(Node n) {
        volts = n.live ? n.volts : 0;
        boolean was = live;
        live = n.live;
        feed();
        if (was != live) sync();
    }

    private void feed() {
        for (long l : lamps.toLongArray()) if (level.isLoaded(BlockPos.of(l)) && level.getBlockEntity(BlockPos.of(l)) instanceof LampBlockEntity lamp) lamp.plugged(volts);
        else if (level.isLoaded(BlockPos.of(l))) Furniture.plug(level.getBlockEntity(BlockPos.of(l)), worldPosition, volts);
    }

    void tick() {
        if (ticks++ % 10 != 0 || !(level instanceof ServerLevel sl)) return;
        double w = 0;
        for (long l : lamps.toLongArray()) {
            BlockPos p = BlockPos.of(l);
            if (!level.isLoaded(p)) continue;
            if (level.getBlockEntity(p) instanceof LampBlockEntity lamp && lamp.outlet == worldPosition.asLong()) w += lamp.watts();
            else if (Furniture.pluggedAt(level.getBlockEntity(p), worldPosition)) w += Furniture.watts(level.getBlockEntity(p));
            else {
                lamps.remove(l);
                sync();
            }
        }
        Grid.of(sl).watts(worldPosition, w);
        boolean plugged = !lamps.isEmpty();
        if (getBlockState().getValue(OutletBlock.PLUGGED) != plugged) level.setBlock(worldPosition, getBlockState().setValue(OutletBlock.PLUGGED, plugged), 2 | 16);
        // Une lampe rechargée après la prise retrouve ici la bonne tension.
        feed();
    }

    public void plug(LampBlockEntity lamp) {
        if (lamp.outlet != 0 && level.getBlockEntity(BlockPos.of(lamp.outlet)) instanceof OutletBlockEntity o) o.unplug(lamp);
        lamps.add(lamp.getBlockPos().asLong());
        lamp.outlet = worldPosition.asLong();
        lamp.plugged(volts);
        lamp.refresh();
        ticks = 0;
        sync();
    }

    public void unplug(LampBlockEntity lamp) {
        lamps.remove(lamp.getBlockPos().asLong());
        lamp.outlet = 0;
        lamp.plugged(0);
        lamp.refresh();
        ticks = 0;
        sync();
    }

    /** Télé, four, lampe... : branche l'appareil ici, ou l'en retire s'il y était. Vrai s'il est maintenant branché. */
    public boolean toggle(BlockPos p) {
        boolean there = lamps.remove(p.asLong());
        if (!there) lamps.add(p.asLong());
        var be = level.getBlockEntity(p);
        if (there) Furniture.unplug(be);
        else {
            long old = Furniture.outletOf(be);
            if (old != 0 && old != worldPosition.asLong() && level.isLoaded(BlockPos.of(old)) && level.getBlockEntity(BlockPos.of(old)) instanceof OutletBlockEntity o && o.lamps.remove(p.asLong())) o.sync();
            Furniture.plug(be, worldPosition, volts);
        }
        ticks = 0;
        sync();
        return !there;
    }

    void unplugAll() {
        for (long l : lamps.toLongArray()) if (level.isLoaded(BlockPos.of(l)) && level.getBlockEntity(BlockPos.of(l)) instanceof LampBlockEntity lamp) unplug(lamp);
        else if (level.isLoaded(BlockPos.of(l))) Furniture.unplug(level.getBlockEntity(BlockPos.of(l)));
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLongArray("lamps", lamps.toLongArray());
        t.putBoolean("live", live);
        t.putDouble("volts", volts);
    }

    @Override
    public void load(CompoundTag t) {
        lamps.clear();
        for (long l : t.getLongArray("lamps")) lamps.add(l);
        live = t.getBoolean("live");
        volts = t.getDouble("volts");
        super.load(t);
    }
}
