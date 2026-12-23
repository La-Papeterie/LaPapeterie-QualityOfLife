package fr.lapapeterie.economie.registry;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.item.BankCardItem;
import fr.lapapeterie.economie.item.CleGerantItem;
import fr.lapapeterie.economie.item.CurrencyItem;
import fr.lapapeterie.economie.item.EtiqueteuseItem;
import fr.lapapeterie.economie.money.Denomination;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Objets (Fabric) : mêmes identifiants, dans le même ordre (onglet créatif), que la version Forge. */
public final class ModItems {
    /** Ordre d'enregistrement, repris par l'onglet créatif. */
    public static final List<Item> ENTRIES = new ArrayList<>();

    private static final Map<Denomination, Item> MONEY = new EnumMap<>(Denomination.class);

    static {
        for (Denomination denomination : Denomination.values()) {
            MONEY.put(denomination, register(denomination.id(), new CurrencyItem(denomination)).get());
        }
    }

    public static final Supplier<Item> CARTE_BANCAIRE = register("carte_bancaire", new BankCardItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> DISTRIBUTEUR = block("distributeur", ModBlocks.DISTRIBUTEUR);
    public static final Supplier<Item> BORNE_DAB = block("borne_dab", ModBlocks.BORNE_DAB);
    public static final Supplier<Item> CAISSE = block("caisse", ModBlocks.CAISSE);
    public static final Supplier<Item> CAISSE_TPE = block("caisse_tpe", ModBlocks.CAISSE_TPE);
    public static final Supplier<Item> CAISSE_AUTO = block("caisse_auto", ModBlocks.CAISSE_AUTO);
    public static final Supplier<Item> TPE = block("tpe", ModBlocks.TPE);
    public static final Supplier<Item> MONNAYEUR = block("monnayeur", ModBlocks.MONNAYEUR);
    public static final Supplier<Item> PORTIQUE = block("portique_antivol", ModBlocks.PORTIQUE);
    public static final Supplier<Item> ETAGERE = block("etagere", ModBlocks.ETAGERE);
    public static final Supplier<Item> GONDOLE = block("gondole", ModBlocks.GONDOLE);
    public static final Supplier<Item> RAYONNAGE_MURAL = block("rayonnage_mural", ModBlocks.RAYONNAGE_MURAL);
    public static final Supplier<Item> PORTANT = block("portant", ModBlocks.PORTANT);
    public static final Supplier<Item> ETAL = block("etal", ModBlocks.ETAL);
    public static final Supplier<Item> FRIGO = block("frigo", ModBlocks.FRIGO);
    public static final Supplier<Item> ETIQUETEUSE = register("etiqueteuse", new EtiqueteuseItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> CLE_GERANT = register("cle_gerant", new CleGerantItem(new Item.Properties().stacksTo(1)));

    public static Item money(Denomination denomination) {
        return MONEY.get(denomination);
    }

    private static Supplier<Item> block(String id, Supplier<Block> block) {
        return register(id, new BlockItem(block.get(), new Item.Properties()));
    }

    private static Supplier<Item> register(String id, Item item) {
        Item registered = Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(LaPapeterieEconomie.MODID, id), item);
        ENTRIES.add(registered);
        return () -> registered;
    }

    private ModItems() {}
}
