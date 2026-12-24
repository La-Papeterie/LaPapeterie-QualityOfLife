package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.create.DynamoBlockEntity;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

public class ArbreEntity extends GeneratingKineticBlockEntity implements Moteur {
    /** Watts d'une unité de contrainte : la même valeur que pour la dynamo. */
    private static final double WATTS_SU = DynamoBlockEntity.WATTS_PER_RPM / DynamoBlockEntity.STRESS;
    private static final int CRANS = 16;
    private final Lien lien = new Lien();
    private Reglage reglage = Reglage.defaut(true);
    private double regime;
    private int cran;

    public ArbreEntity(BlockPos p, BlockState s) { super(ElectricityMod.ARBRE_ENTITY, p, s); }

    /** Contrainte fournie par tour/minute : toute la puissance est disponible au régime maximal. */
    public static double capacite(Reglage r) { return r.watts() / WATTS_SU / r.vmax(); }

    @Override
    public void initialize() {
        super.initialize();
        if (!hasSource() || getGeneratedSpeed() > getTheoreticalSpeed()) updateGeneratedRotation();
    }

    @Override public float getGeneratedSpeed() { return convertToDirection(reglage.vmax() * cran / (float) CRANS, getBlockState().getValue(ArbreBlock.FACING)); }

    @Override
    public float calculateAddedStressCapacity() {
        float c = (float) capacite(reglage);
        lastCapacityProvided = c;
        return c;
    }

    @Override public Reglage reglage() { return reglage; }
    @Override public boolean arbre() { return true; }
    @Override public double regime() { return regime; }

    /** La vitesse avance par crans : chaque changement parcourt tout le mécanisme de Create. */
    @Override
    public void regime(double r) {
        regime = r;
        int c = r == 0 ? 0 : (int) Math.signum(r) * Math.max(1, (int) Math.round(Math.abs(r) * CRANS));
        if (c == cran || r != 0 && level.getGameTime() % 3 != 0) return;
        cran = c;
        updateGeneratedRotation();
        setChanged();
    }

    private double effort() {
        if (cran == 0) return 0;
        double max = reglage.watts() * Math.abs(cran) / CRANS / Reglage.RENDEMENT;
        return overStressed ? max * 0.15 : max * Math.min(1, capacity <= 0 ? 0 : stress / capacity) + reglage.watts() * 0.01;
    }

    /** Part de l'effort qui fait tourner des dynamos. */
    private double dynamos() {
        if (cran == 0 || !hasNetwork() || stress <= 0) return 0;
        var r = getOrCreateNetwork();
        double d = 0;
        for (var m : r.members.keySet()) if (m instanceof DynamoBlockEntity) d += r.getActualStressOf(m);
        return Math.min(1, d / stress);
    }

    @Override public double watts() { return effort() * (1 - dynamos()); }
    @Override public double wattsMonde() { return effort() * dynamos(); }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { sendData(); }

    @Override
    protected void write(CompoundTag t, boolean client) {
        super.write(t, client);
        reglage.ecrit(t);
        t.putInt("Cran", cran);
        lien.save(t);
    }

    @Override
    protected void read(CompoundTag t, boolean client) {
        super.read(t, client);
        reglage = Reglage.lit(t, true);
        cran = net.minecraft.util.Mth.clamp(t.getInt("Cran"), -CRANS, CRANS);
        regime = cran / (double) CRANS;
        lien.load(t);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        super.addToGoggleTooltip(tip, sneaking);
        tip.add(Component.literal("    ").append(Component.translatable("tooltip.electricity.shaft_motor", reglage.ch(), reglage.vmax(), Math.round(capacite(reglage) * reglage.vmax()))).withStyle(ChatFormatting.AQUA));
        return true;
    }
}
