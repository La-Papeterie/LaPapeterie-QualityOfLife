package fr.lapapeterie.economie.fabric;

import net.minecraft.world.item.ItemStack;

/** Remplace la capacité ITEM_HANDLER de Forge dans le code partagé : jamais présente sur Fabric. */
public interface NoItemHandler {
    int getSlots();

    ItemStack getStackInSlot(int slot);
}
