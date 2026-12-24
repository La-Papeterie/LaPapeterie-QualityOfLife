package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.BatteryBlock;
import com.electricity.block.Synced;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Charge d'une batterie marine : elle suit le bloc quand un bateau est assemblé, et reste dans l'objet quand on la casse. */
public class BatterieEntity extends Synced implements Piece {
    public static final double CAPACITE = 20_000;
    private final Lien lien = new Lien();
    private double wh;
    /** Charge lue dans un objet ou un bloc déplacé, pas encore donnée au réseau. */
    private boolean aVerser;

    public BatterieEntity(BlockPos p, BlockState s) { super(ElectricityMod.BATTERIE_ENTITY, p, s); }

    private Node noeud() { return level instanceof ServerLevel l ? Grid.of(l).get(worldPosition) : null; }

    public double wh() {
        Node n = aVerser ? null : noeud();
        return n == null ? wh : n.energy;
    }

    public void wh(double v) {
        wh = Mth.clamp(v, 0, CAPACITE);
        aVerser = true;
        verse();
        setChanged();
    }

    private void verse() {
        Node n = noeud();
        if (n == null) return;
        n.capacity = CAPACITE;
        n.energy = wh;
        aVerser = false;
        Grid.of((ServerLevel) level).setDirty();
    }

    void tick() {
        if (aVerser) verse();
        Node n = noeud();
        if (n != null) {
            n.capacity = CAPACITE;
            if (Math.abs(n.energy - wh) > 1) {
                wh = n.energy;
                setChanged();
            }
        }
        if (level.getGameTime() % 10 != 0) return;
        int c = wh < 50 ? 0 : Math.max(1, (int) Math.ceil(5 * wh / CAPACITE - 0.02));
        if (getBlockState().getValue(BatteryBlock.CHARGE) != c) level.setBlock(worldPosition, getBlockState().setValue(BatteryBlock.CHARGE, c), 2 | 16);
    }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { sync(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putDouble("Wh", wh());
        lien.save(t);
    }

    @Override
    public void load(CompoundTag t) {
        wh = Mth.clamp(t.getDouble("Wh"), 0, CAPACITE);
        aVerser = level instanceof ServerLevel;
        lien.load(t);
        super.load(t);
    }
}
