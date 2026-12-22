package dev.emi.trinkets.api;

import net.minecraft.world.item.Item;

/** Objet à porter, sans l'enregistrement auprès de Trinkets (inutile pour des images). */
public class TrinketItem extends Item implements Trinket {
    public TrinketItem(Item.Properties p) { super(p); }
}
