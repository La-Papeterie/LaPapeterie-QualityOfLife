package fr.lapapeterie.vehicules.mts;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mcinterface1201.BuilderItem;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.components.AItemSubTyped;
import minecrafttransportsimulator.items.instances.ItemDecor;
import minecrafttransportsimulator.items.instances.ItemInstrument;
import minecrafttransportsimulator.items.instances.ItemPartEngine;
import minecrafttransportsimulator.items.instances.ItemPartGroundDevice;
import minecrafttransportsimulator.items.instances.ItemPartInteractable;
import minecrafttransportsimulator.items.instances.ItemPartSeat;
import minecrafttransportsimulator.items.instances.ItemPoleComponent;
import minecrafttransportsimulator.items.instances.ItemRoadComponent;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.jsondefs.AJSONItem;
import minecrafttransportsimulator.jsondefs.JSONPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Rayons de la page « Véhicules » de l'inventaire créatif : les voitures par marque, les autres véhicules par genre, puis les pièces. */
public final class Garage {
    /** @param titre groupe affiché au-dessus */
    public record Rayon(String titre, String nom) {}

    private static final String MARQUES = "Voitures par marque", AUTRES = "Autres véhicules", PIECES = "Pièces", ROUTE = "Route et atelier";
    private static final List<String> TITRES = List.of(MARQUES, AUTRES, PIECES, ROUTE);
    private static final List<String> ORDRE = List.of("Motos et quads", "Vélos", "Bus et cars", "Camions", "Engins de chantier", "Remorques", "Bateaux", "Divers",
            "Moteurs", "Roues", "Sièges", "Compteurs", "Plaques", "Coffres et réservoirs", "Autres pièces",
            "Stations, radars, papiers", "Établis et outils", "Feux et panneaux", "Routes et décor");
    /** Début du nom technique → marque ; les autres marques s'écrivent comme leur nom technique. */
    private static final Map<String, String> NOMS = Map.ofEntries(Map.entry("aston", "Aston Martin"), Map.entry("astonmartin", "Aston Martin"), Map.entry("bmw", "BMW"), Map.entry("fso", "FSO"), Map.entry("vaz2107", "Lada"),
            Map.entry("land", "Land Rover"), Map.entry("mclaren", "McLaren"), Map.entry("mercedes", "Mercedes-Benz"), Map.entry("rolls", "Rolls-Royce"), Map.entry("rollsroyce", "Rolls-Royce"), Map.entry("saab", "SAAB"),
            Map.entry("skoda", "Škoda"), Map.entry("ssangyong", "SsangYong"), Map.entry("vmc", "VMC"), Map.entry("vw", "Volkswagen"), Map.entry("clio2", "Renault"), Map.entry("clio3", "Renault"), Map.entry("clio4", "Renault"), Map.entry("clio5", "Renault"));

    private static final Map<net.minecraft.world.item.Item, Rayon> RAYONS = new HashMap<>();
    private static final Map<AJSONItem, Boolean> VOITURES = new java.util.IdentityHashMap<>();

    private Garage() {}

    /** Tous les objets des packs, sauf ceux que leur auteur cache. */
    public static List<ItemStack> objets() {
        List<ItemStack> l = new ArrayList<>();
        for (var i : BuiltInRegistries.ITEM) {
            if (!(i instanceof BuilderItem b) || !(b.getWrappedItem() instanceof AItemPack<?> p) || p.definition.general.hideOnCreativeTab || p.definition.systemName.contains("invisible")
                    || p instanceof AItemSubTyped<?> s && s.subDefinition.hideOnCreativeTab) continue;
            l.add(new ItemStack(i));
        }
        return l;
    }

    public static Rayon rayon(ItemStack s) {
        return RAYONS.computeIfAbsent(s.getItem(), i -> i instanceof BuilderItem b && b.getWrappedItem() instanceof AItemPack<?> p ? classe(p) : new Rayon(ROUTE, "Stations, radars, papiers"));
    }

    private static Rayon vehicule(AJSONItem p) {
        String n = p.systemName.toLowerCase(Locale.ROOT), d = p.prefixFolders == null ? "" : p.prefixFolders.toLowerCase(Locale.ROOT);
        String genre = d.contains("boat") ? "Bateaux"
                : n.startsWith("velo") ? "Vélos"
                : n.startsWith("moto") || n.startsWith("scooter") || n.startsWith("kawasaki") || n.startsWith("atv") || d.contains("motorcycle") ? "Motos et quads"
                : n.startsWith("semi_") || d.contains("trailer") ? "Remorques"
                : d.contains("engins") ? "Engins de chantier"
                : d.contains("bus") || d.contains("transit") ? "Bus et cars"
                : d.contains("truck") ? "Camions"
                : d.contains("others") ? "Divers" : null;
        if (genre != null) return new Rayon(AUTRES, genre);
        String m = n.split("_")[0];
        return new Rayon(MARQUES, NOMS.getOrDefault(m, m.substring(0, 1).toUpperCase(Locale.ROOT) + m.substring(1)));
    }

    /** Une voiture, et non une moto, un bus, un camion, un engin ou une remorque. */
    public static boolean voiture(AJSONItem d) {
        return VOITURES.computeIfAbsent(d, x -> vehicule(x).titre.equals(MARQUES));
    }

    private static Rayon classe(AItemPack<?> p) {
        if (p instanceof ItemVehicle) return vehicule(p.definition);
        if (p instanceof ItemPartEngine) return new Rayon(PIECES, "Moteurs");
        if (p instanceof ItemPartGroundDevice) return new Rayon(PIECES, "Roues");
        if (p instanceof ItemPartSeat) return new Rayon(PIECES, "Sièges");
        if (p instanceof ItemInstrument) return new Rayon(PIECES, "Compteurs");
        if (p instanceof ItemPartInteractable) return new Rayon(PIECES, "Coffres et réservoirs");
        if (p.definition instanceof JSONPart q) return new Rayon(PIECES, q.generic.type.contains("plate") ? "Plaques" : "Autres pièces");
        if (p instanceof ItemPoleComponent) return new Rayon(ROUTE, "Feux et panneaux");
        if (p instanceof ItemRoadComponent || p instanceof ItemDecor && !p.definition.packID.equals("mts")) return new Rayon(ROUTE, "Routes et décor");
        return new Rayon(ROUTE, "Établis et outils");
    }

    /** Rayons présents dans cette liste, dans l'ordre d'affichage, avec leur premier objet et leur nombre d'objets. */
    public static Map<Rayon, List<ItemStack>> range(Iterable<ItemStack> objets) {
        Map<Rayon, List<ItemStack>> m = new HashMap<>();
        for (ItemStack s : objets) m.computeIfAbsent(rayon(s), r -> new ArrayList<>()).add(s);
        Collator fr = Collator.getInstance(Locale.FRENCH);
        List<Rayon> l = new ArrayList<>(m.keySet());
        l.sort(Comparator.<Rayon>comparingInt(r -> TITRES.indexOf(r.titre)).thenComparingInt(r -> ORDRE.indexOf(r.nom)).thenComparing(Rayon::nom, fr));
        Map<Rayon, List<ItemStack>> r = new LinkedHashMap<>();
        for (Rayon k : l) r.put(k, m.get(k));
        return r;
    }
}
