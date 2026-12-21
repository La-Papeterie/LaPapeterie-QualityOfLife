package fr.lapapeterie.vehicules.station;

import fr.lapapeterie.vehicules.config.VehiclesConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Prix d'une station (ou d'une pompe isolée), par nom de carburant, en centimes par unité. */
public final class StationPrices {
    /** Un prix affiché (synchronisé vers les clients pour les afficheurs). */
    public record Display(String name, String unit, long price) {}

    private final Map<String, Long> prices = new HashMap<>();

    public long get(VehiclesConfig.FuelProduct product) {
        return prices.getOrDefault(product.name(), product.defaultPriceCents());
    }

    public void set(String product, long cents) {
        prices.put(product, Math.max(0, cents));
    }

    /** Liste prête à afficher, dans l'ordre de la config. */
    public List<Display> displayList() {
        List<Display> list = new ArrayList<>();
        for (VehiclesConfig.FuelProduct product : VehiclesConfig.fuelProducts()) {
            list.add(new Display(product.name(), product.unit(), get(product)));
        }
        return list;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        prices.forEach(tag::putLong);
        return tag;
    }

    public void load(CompoundTag tag) {
        prices.clear();
        for (String key : tag.getAllKeys()) {
            prices.put(key, tag.getLong(key));
        }
    }

    public static ListTag saveDisplay(List<Display> list) {
        ListTag tag = new ListTag();
        for (Display d : list) {
            CompoundTag t = new CompoundTag();
            t.putString("Nom", d.name());
            t.putString("Unite", d.unit());
            t.putLong("Prix", d.price());
            tag.add(t);
        }
        return tag;
    }

    public static List<Display> loadDisplay(CompoundTag parent, String key) {
        List<Display> list = new ArrayList<>();
        ListTag tag = parent.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < tag.size(); i++) {
            CompoundTag t = tag.getCompound(i);
            list.add(new Display(t.getString("Nom"), t.getString("Unite"), t.getLong("Prix")));
        }
        return list;
    }
}
