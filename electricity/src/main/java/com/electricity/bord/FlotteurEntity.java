package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Flotteur réglable : un seul suffit, où que l'on veuille sur le bateau. */
public class FlotteurEntity extends Synced implements Piece {
    public static final int MAX = 50_000;
    private final Lien lien = new Lien();
    /** Portance au plus, en tonnes. */
    public int force = MAX;
    /** Porte toujours la même chose, au lieu de tenir la ligne de flottaison. */
    public boolean fixe;

    public FlotteurEntity(BlockPos p, BlockState s) { super(ElectricityMod.FLOTTEUR_ENTITY, p, s); }

    void regle(CompoundTag t) {
        if (t.contains("force")) force = Mth.clamp(t.getInt("force"), 0, MAX);
        if (t.contains("fixe")) fixe = t.getBoolean("fixe");
        sync();
    }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { sync(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Force", force);
        t.putBoolean("Fixe", fixe);
        lien.save(t);
    }

    @Override
    public void load(CompoundTag t) {
        if (t.contains("Force")) force = Mth.clamp(t.getInt("Force"), 0, MAX);
        fixe = t.getBoolean("Fixe");
        lien.load(t);
        super.load(t);
    }
}
