package fr.lapapeterie.qualityoflife.courant;

import net.minecraft.nbt.CompoundTag;

/** Courant reçu par un appareil : d'un câble qui le touche, ou de la prise où il est branché. Écrit par le module Electricity. */
public final class Branchement {
    public double cable, fiche;
    /** Position de la prise, 0 : aucune. */
    public long prise;

    public boolean sous_tension() {
        return cable > 0 || fiche > 0;
    }

    public void save(CompoundTag t) {
        if (cable > 0) t.putDouble("CourantCable", cable);
        if (fiche > 0) t.putDouble("CourantFiche", fiche);
        if (prise != 0) t.putLong("Prise", prise);
    }

    public void load(CompoundTag t) {
        cable = t.getDouble("CourantCable");
        fiche = t.getDouble("CourantFiche");
        prise = t.getLong("Prise");
    }
}
