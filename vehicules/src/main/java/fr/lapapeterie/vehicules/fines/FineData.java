package fr.lapapeterie.vehicules.fines;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fichier des avis de contravention et liste des policiers,
 * sauvegardé dans {@code <monde>/data/lapapeterie_amendes.dat}.
 */
public class FineData extends SavedData {
    public static final String NAME = "lapapeterie_amendes";

    private final Map<Long, Fine> fines = new LinkedHashMap<>();
    private final Set<UUID> police = new LinkedHashSet<>();
    private long nextId = 1;

    public static FineData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FineData::load, FineData::new, NAME);
    }

    public long nextId() {
        setDirty();
        return nextId++;
    }

    public void add(Fine fine) {
        fines.put(fine.id, fine);
        setDirty();
    }

    @Nullable
    public Fine get(long id) {
        return fines.get(id);
    }

    public Collection<Fine> all() {
        return fines.values();
    }

    /** Avis adressés à ce joueur, les plus récents en premier. */
    public List<Fine> addressedTo(UUID player) {
        List<Fine> result = new ArrayList<>();
        for (Fine fine : fines.values()) {
            if (player.equals(fine.holder)) {
                result.add(0, fine);
            }
        }
        return result;
    }

    public boolean isPolice(UUID player) {
        return police.contains(player);
    }

    public boolean setPolice(UUID player, boolean value) {
        boolean changed = value ? police.add(player) : police.remove(player);
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public Set<UUID> police() {
        return police;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Fine fine : fines.values()) {
            list.add(fine.save());
        }
        tag.put("Amendes", list);
        ListTag policeList = new ListTag();
        for (UUID id : police) {
            policeList.add(NbtUtils.createUUID(id));
        }
        tag.put("Police", policeList);
        tag.putLong("ProchainId", nextId);
        return tag;
    }

    public static FineData load(CompoundTag tag) {
        FineData data = new FineData();
        ListTag list = tag.getList("Amendes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Fine fine = Fine.load(list.getCompound(i));
            data.fines.put(fine.id, fine);
        }
        ListTag policeList = tag.getList("Police", Tag.TAG_INT_ARRAY);
        for (Tag t : policeList) {
            data.police.add(NbtUtils.loadUUID(t));
        }
        data.nextId = Math.max(1, tag.getLong("ProchainId"));
        return data;
    }
}
