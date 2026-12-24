package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Pompe de ballast. L'eau de mer versée dans la coque est comptée ici ; {@code nappe} dit aux joueurs où en dessiner la surface. */
public class PompeEntity extends Synced implements Piece {
    private static final int NAPPE_MAX = 4096;
    private final Lien lien = new Lien();
    /** Eau dans la coque (m³). */
    double eau;
    /** Une de ses prises touche-t-elle la mer ? null : pas encore regardé. */
    Boolean mouillee;
    /** Cases de la surface, x puis z par rapport à la pompe, seize bits chacun ; {@code niveau} : hauteur de l'eau par rapport à la pompe. */
    public int[] nappe = {};
    public float niveau;
    /** 1 remplit, -1 vide, 0 arrêtée. */
    public int sens;
    /** Côté joueur : hauteur montrée, angle de la roue, dernière image. */
    public float niveauVu = Float.NaN, tour;
    public long image;
    private int etage = Integer.MIN_VALUE;
    private Coque.Cuve cuve;

    public PompeEntity(BlockPos p, BlockState s) { super(ElectricityMod.POMPE_ENTITY, p, s); }

    void verse(double v, int s, Coque.Cuve c, Coque coque, BlockPos origine, int ticks) {
        boolean change = s != sens || c != cuve;
        if (v != eau) setChanged();
        eau = v;
        sens = s;
        if (!change && (s == 0 || ticks % 20 != 0)) return;
        double n = v <= 0 ? 0 : c.niveau(v);
        int y = v <= 0 ? -1 : (int) Math.min(c.cases().length - 1, Math.max(0, Math.ceil(n) - 1));
        if (y != etage || c != cuve) {
            etage = y;
            cuve = c;
            var l = y < 0 ? null : c.cases()[y];
            nappe = new int[l == null ? 0 : Math.min(NAPPE_MAX, l.size())];
            for (int i = 0; i < nappe.length; i++) {
                int k = l.getInt(i), x = origine.getX() + k % coque.nx, z = origine.getZ() + k / coque.nx % coque.nz;
                nappe[i] = x - worldPosition.getX() << 16 | z - worldPosition.getZ() & 0xFFFF;
            }
        }
        niveau = (float) (origine.getY() + n - worldPosition.getY());
        sync();
    }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { sync(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putDouble("Eau", eau);
        lien.save(t);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putIntArray("Nappe", nappe);
        t.putFloat("Niveau", niveau);
        t.putInt("Sens", sens);
        return t;
    }

    @Override
    public void load(CompoundTag t) {
        eau = Math.max(0, t.getDouble("Eau"));
        nappe = t.getIntArray("Nappe");
        niveau = t.getFloat("Niveau");
        sens = t.getInt("Sens");
        lien.load(t);
        super.load(t);
    }
}
