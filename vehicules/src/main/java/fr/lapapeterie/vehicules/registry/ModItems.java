package fr.lapapeterie.vehicules.registry;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.item.CarteGriseItem;
import fr.lapapeterie.vehicules.item.RadarMobileItem;
import fr.lapapeterie.vehicules.item.StationLinkerItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Objets (Fabric) : mêmes identifiants que la version Forge. */
public final class ModItems {
    /** Dans l'ordre d'enregistrement (onglet créatif). */
    public static final List<Supplier<Item>> ALL = new ArrayList<>();

    public static final Supplier<Item> POMPE = register("pompe_a_essence", new BlockItem(ModBlocks.POMPE.get(), new Item.Properties()));
    public static final Supplier<Item> TOTEM = register("totem_prix", new BlockItem(ModBlocks.TOTEM.get(), new Item.Properties()));
    public static final Supplier<Item> RADAR = register("radar_fixe", new BlockItem(ModBlocks.RADAR.get(), new Item.Properties()));
    public static final Supplier<Item> RADAR_TOURELLE = register("radar_tourelle", new BlockItem(ModBlocks.RADAR_TOURELLE.get(), new Item.Properties()));
    public static final Supplier<Item> RADAR_DOUBLE = register("radar_double", new BlockItem(ModBlocks.RADAR_DOUBLE.get(), new Item.Properties()));
    public static final Supplier<Item> RADAR_PEDAGO = register("radar_pedagogique", new BlockItem(ModBlocks.RADAR_PEDAGO.get(), new Item.Properties()));
    public static final Supplier<Item> PREFECTURE = register("borne_prefecture", new BlockItem(ModBlocks.PREFECTURE.get(), new Item.Properties()));
    public static final Supplier<Item> OUTIL_LIAISON = register("outil_liaison", new StationLinkerItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> CARTE_GRISE = register("carte_grise", new CarteGriseItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> RADAR_MOBILE = register("radar_mobile", new RadarMobileItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> BORNE_INCENDIE = register("borne_incendie", new BlockItem(ModBlocks.BORNE_INCENDIE.get(), new Item.Properties()));
    public static final Supplier<Item> TUYAU = register("tuyau_pompier", new fr.lapapeterie.vehicules.pompiers.TuyauItem(new Item.Properties().stacksTo(1), false));
    public static final Supplier<Item> LANCE = register("lance_incendie", new fr.lapapeterie.vehicules.pompiers.TuyauItem(new Item.Properties().stacksTo(1), true));

    private static Supplier<Item> register(String id, Item item) {
        Item registered = Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(LaPapeterieVehicules.MODID, id), item);
        Supplier<Item> supplier = () -> registered;
        ALL.add(supplier);
        return supplier;
    }

    private ModItems() {}
}
