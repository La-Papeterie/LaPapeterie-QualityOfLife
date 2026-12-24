package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class HorsBordEntity extends Synced implements Moteur {
    /** Braquage maximal, en degrés. */
    public static final double BRAQUAGE = 35;
    private final Lien lien = new Lien();
    private Reglage reglage = Reglage.defaut(false);
    private double regime;
    private boolean eau;
    /** Joueur : tour d'hélice, tenu par le dessin. */
    public float tour, visible, braque;
    public long vu;

    public HorsBordEntity(BlockPos p, BlockState s) { super(ElectricityMod.HORS_BORD_ENTITY, p, s); }

    private Direction arriere() { return getBlockState().getValue(HorsBordBlock.FACING); }

    /** Moyeu de l'hélice, dans le repère des blocs. */
    public Vec3 helice() { return Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(arriere().getNormal()).scale(0.3)).add(0, -1.2, 0); }

    /** Sens de la poussée : à tribord toute, elle chasse la poupe vers bâbord. */
    public Vec3 direction(double barre) {
        Vec3 f = Vec3.atLowerCornerOf(arriere().getOpposite().getNormal()), g = Vec3.atLowerCornerOf(arriere().getClockWise().getNormal());
        double a = Math.toRadians(BRAQUAGE * barre);
        return f.scale(Math.cos(a)).add(g.scale(Math.sin(a)));
    }

    void plonge(ServerLevel l, double barre) {
        Vec3 p = Navire.monde(l, worldPosition, helice());
        BlockPos b = BlockPos.containing(p);
        var f = l.isLoaded(b) ? l.getFluidState(b) : net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState();
        eau = f.is(FluidTags.WATER) && (p.y - b.getY() <= f.getHeight(l, b) || l.getFluidState(b.above()).is(FluidTags.WATER));
    }

    public boolean dansEau() { return eau; }

    @Override public Reglage reglage() { return reglage; }
    @Override public boolean arbre() { return false; }
    @Override public double regime() { return regime; }
    @Override public void regime(double r) { regime = r; }

    /** L'effort d'une hélice suit le cube de son régime ; hors de l'eau, elle tourne à vide. */
    @Override public double watts() { return reglage.watts() * Math.pow(Math.abs(regime), 3) / Reglage.RENDEMENT * (eau ? 1 : 0.08); }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { sync(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        reglage.ecrit(t);
        lien.save(t);
    }

    @Override
    public void load(CompoundTag t) {
        reglage = Reglage.lit(t, false);
        lien.load(t);
        super.load(t);
    }
}
