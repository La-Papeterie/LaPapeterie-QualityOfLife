package com.electricity.bord;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Réglage d'un moteur, choisi à l'établi. Hors-bord : vmax en km/h ; moteur à arbre : vmax en tours/minute de Create. */
public record Reglage(int ch, int vmax) {
    public static final int CH_MIN = 5, CH_MAX = 400, KMH_MIN = 10, KMH_MAX = 120, TR_MIN = 16, TR_MAX = 256;
    public static final double WATTS_PAR_CH = 735.5, RENDEMENT = 0.92;

    /** Ramène dans les limites ce qui vient d'un objet ou d'un joueur. */
    public static Reglage de(boolean arbre, int ch, int vmax) {
        return new Reglage(Mth.clamp(ch, CH_MIN, CH_MAX), arbre ? Mth.clamp(vmax, TR_MIN, TR_MAX) : Mth.clamp(vmax, KMH_MIN, KMH_MAX));
    }

    public static Reglage defaut(boolean arbre) { return new Reglage(60, arbre ? 128 : 45); }

    public static Reglage lit(CompoundTag t, boolean arbre) { return t != null && t.contains("Ch") ? de(arbre, t.getInt("Ch"), t.getInt("Vmax")) : defaut(arbre); }

    public static Reglage lit(ItemStack s, boolean arbre) { return lit(s.getTagElement(BlockItem.BLOCK_ENTITY_TAG), arbre); }

    public void ecrit(CompoundTag t) {
        t.putInt("Ch", ch);
        t.putInt("Vmax", vmax);
    }

    public ItemStack pose(ItemStack s) {
        ecrit(s.getOrCreateTagElement(BlockItem.BLOCK_ENTITY_TAG));
        return s;
    }

    /** Puissance sur l'arbre, en watts. */
    public double watts() { return ch * WATTS_PAR_CH; }

    /** Matériaux demandés par l'établi. */
    public Map<Item, Integer> prix(boolean arbre) {
        double v = arbre ? vmax / (double) TR_MAX : vmax / (double) KMH_MAX;
        Map<Item, Integer> m = new LinkedHashMap<>();
        m.put(Items.IRON_INGOT, 6 + ch / 8);
        m.put(Items.COPPER_INGOT, 6 + ch / 6);
        m.put(Items.REDSTONE, 4 + ch / 20 + (int) Math.round(24 * v));
        if (ch > 150 || v > 0.6) m.put(Items.GOLD_INGOT, 2 + ch / 60 + (int) Math.round(4 * v));
        return m;
    }
}
