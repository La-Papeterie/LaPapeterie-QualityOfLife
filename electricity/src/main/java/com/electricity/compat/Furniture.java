package com.electricity.compat;

import fr.lapapeterie.mobilier.PartieBlock;
import fr.lapapeterie.qualityoflife.courant.Appareil;
import fr.lapapeterie.qualityoflife.courant.Branchement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Télés et électroménager des autres modules, alimentés par un câble qui les touche ou par une prise. */
public final class Furniture {
    private Furniture() {}

    public static boolean is(BlockGetter level, BlockPos p) { return appliance(level.getBlockEntity(p)); }

    public static boolean appliance(BlockEntity be) { return be instanceof Appareil a && a.electrique(); }

    public static double watts(BlockEntity be) { return appliance(be) ? ((Appareil) be).watts() : 0; }

    /** Bloc principal d'un grand meuble dont on touche une autre case. */
    public static BlockPos master(BlockGetter level, BlockPos p) {
        BlockPos m = PartieBlock.maitre(level, p);
        return m == null ? p : m;
    }

    /** Tension apportée par un câble qui touche l'appareil. */
    public static void cable(BlockEntity be, double volts) {
        if (!appliance(be)) return;
        Branchement b = ((Appareil) be).branchement();
        boolean was = b.cable > 0;
        b.cable = volts;
        if (was != volts > 0) ((Appareil) be).courantChange();
    }

    public static void plug(BlockEntity be, BlockPos outlet, double volts) { plug(be, outlet.asLong(), volts); }

    public static void unplug(BlockEntity be) { plug(be, 0, 0); }

    private static void plug(BlockEntity be, long outlet, double volts) {
        if (!appliance(be)) return;
        Branchement b = ((Appareil) be).branchement();
        boolean same = b.prise == outlet && b.fiche > 0 == volts > 0;
        b.prise = outlet;
        b.fiche = volts;
        if (!same) ((Appareil) be).courantChange();
    }

    /** Prise où l'appareil est branché, 0 : aucune. */
    public static long outletOf(BlockEntity be) { return appliance(be) ? ((Appareil) be).branchement().prise : 0; }

    public static boolean pluggedAt(BlockEntity be, BlockPos outlet) { return outletOf(be) == outlet.asLong(); }
}
