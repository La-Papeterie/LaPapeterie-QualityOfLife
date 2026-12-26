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
public class OutletBlockEntity extends Synced implements PowerUser, com.electricity.maison.Connecte {
    /** Longueur d'un cordon, en blocs. */
    public static final double CORD = 6;
    public final LongLinkedOpenHashSet lamps = new LongLinkedOpenHashSet();
    public boolean live;
    protected double volts;
    private int ticks;
    /** Prise connectée : marche ou arrêt. Une prise simple est toujours en marche. */
    public boolean on = true;
    private final Lien lien = new Lien();

    public OutletBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.OUTLET_ENTITY, pos, state); }

    @Override
    public void onPower(Node n) {
        volts = n.live ? n.volts : 0;
        boolean was = live;
        live = n.live;
        feed();
        if (was != live) sync();
    }

    /** Tension donnée aux appareils. */
    private double given() { return on ? volts : 0; }

    public void turn(boolean on) {
        if (this.on == on) return;
        this.on = on;
        ticks = 0;
        feed();
        light();
        sync();
    }

    private void light() {
        BlockState s = getBlockState();
        if (s.hasProperty(OutletBlock.LIT) && s.getValue(OutletBlock.LIT) != (on && live)) level.setBlock(worldPosition, s.setValue(OutletBlock.LIT, on && live), 2 | 16);
    }

    // ---------------------------------------------------------------- box
    @Override public boolean connectable() { return getBlockState().getBlock() instanceof OutletBlock.Smart; }
    @Override public BlockPos place() { return worldPosition; }
    @Override public String genre() { return "outlet"; }
    @Override public long box() { return lien.box; }
    @Override public int gen() { return lien.gen; }
    @Override public String groupe() { return lien.room; }
    @Override public boolean alimente() { return live; }

    @Override
    public void associe(long box, int gen) {
        lien.box = box;
        lien.gen = gen;
        sync();
    }

    @Override
    public CompoundTag info() {
        CompoundTag c = new CompoundTag();
        lien.save(c);
        c.putBoolean("on", on);
        c.putInt("n", lamps.size());
        return c;
    }

    @Override
    public void regle(CompoundTag t) {
        lien.regle(t);
        if (t.contains("on")) turn(t.getBoolean("on"));
        sync();
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level l) {
        super.setLevel(l);
        if (!l.isClientSide && connectable()) LOADED.add(net.minecraft.core.GlobalPos.of(l.dimension(), worldPosition));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) LOADED.remove(net.minecraft.core.GlobalPos.of(level.dimension(), worldPosition));
    }

    private void feed() {
        for (long l : lamps.toLongArray()) if (level.isLoaded(BlockPos.of(l)) && level.getBlockEntity(BlockPos.of(l)) instanceof LampBlockEntity lamp) lamp.plugged(given());
        else if (level.isLoaded(BlockPos.of(l))) Furniture.plug(level.getBlockEntity(BlockPos.of(l)), worldPosition, given());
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
        Grid.of(sl).watts(worldPosition, on ? w : 0);
        boolean plugged = !lamps.isEmpty();
        if (getBlockState().getValue(OutletBlock.PLUGGED) != plugged) level.setBlock(worldPosition, getBlockState().setValue(OutletBlock.PLUGGED, plugged), 2 | 16);
        light();
        // Une lampe rechargée après la prise retrouve ici la bonne tension.
        feed();
    }

    public void plug(LampBlockEntity lamp) {
        if (lamp.outlet != 0 && level.getBlockEntity(BlockPos.of(lamp.outlet)) instanceof OutletBlockEntity o) o.unplug(lamp);
        lamps.add(lamp.getBlockPos().asLong());
        lamp.outlet = worldPosition.asLong();
        lamp.plugged(given());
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
            Furniture.plug(be, worldPosition, given());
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
        if (connectable()) {
            t.putBoolean("on", on);
            lien.save(t);
        }
    }

    @Override
    public void load(CompoundTag t) {
        lamps.clear();
        for (long l : t.getLongArray("lamps")) lamps.add(l);
        live = t.getBoolean("live");
        volts = t.getDouble("volts");
        on = !t.contains("on") || t.getBoolean("on");
        lien.load(t);
        super.load(t);
    }
}
