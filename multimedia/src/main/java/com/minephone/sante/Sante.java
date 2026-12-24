package com.minephone.sante;

import com.minephone.reg.RegistryObject;
import net.minecraft.world.item.Item;

import static com.minephone.MinePhone.ITEMS;

/** Matériel de soin. Le lit d'hôpital est un meuble (module Mobilier, {@code lit_hopital}). */
public final class Sante {
    private Sante() {}

    public static final RegistryObject<Item> BANDAGE = ITEMS.register("bandage", () -> new SoinItem(new Item.Properties().stacksTo(16), Blessure.SAIGNEMENT));
    public static final RegistryObject<Item> ATTELLE = ITEMS.register("attelle", () -> new SoinItem(new Item.Properties().stacksTo(8), Blessure.FRACTURE));
    public static final RegistryObject<Item> POMMADE = ITEMS.register("pommade", () -> new SoinItem(new Item.Properties().stacksTo(8), Blessure.BRULURE));
    public static final RegistryObject<Item> DEFIBRILLATEUR = ITEMS.register("defibrillateur", () -> new SoinItem(new Item.Properties().durability(30), null));

    public static void init() {
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> {
            out.accept(BANDAGE.get());
            out.accept(ATTELLE.get());
            out.accept(POMMADE.get());
            out.accept(DEFIBRILLATEUR.get());
        });
    }

    public static Item objet(Blessure b) {
        return switch (b) {
            case SAIGNEMENT -> BANDAGE.get();
            case FRACTURE -> ATTELLE.get();
            case BRULURE -> POMMADE.get();
        };
    }
}
