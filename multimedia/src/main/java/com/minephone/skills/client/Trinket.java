package com.minephone.skills.client;

import dev.emi.trinkets.TrinketSlot;
import net.minecraft.world.inventory.Slot;

/** Cases ajoutées par Trinkets (vêtements, écouteurs, dos, anneau…). */
final class Trinket {
    private Trinket() {}

    /** Partie du corps, ou null si ce n'est pas une case de Trinkets. */
    static String group(Slot s) {
        return s instanceof TrinketSlot t ? t.getType().getGroup() : null;
    }

    static boolean is(Slot s, String group, String name) {
        return s instanceof TrinketSlot t && t.getType().getGroup().equals(group) && t.getType().getName().equals(name);
    }
}
