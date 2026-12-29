package fr.lapapeterie.vehicules.station;

import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.service.PumpService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Réseaux de totems reliés (outil de liaison, sans limite de distance) : prix et nom de station
 * communs, sauvegardés dans {@code <monde>/data/lapapeterie_reseaux_stations.dat}.
 * Un totem qui n'était pas chargé lors d'un changement reprend l'état du réseau à son chargement.
 */
public class StationNetworks extends SavedData {
    public static final String NAME = "lapapeterie_reseaux_stations";

    /** Totems chargés côté serveur (toutes dimensions), pour leur propager un changement tout de suite. */
    private static final Set<PriceBoardBlockEntity> LOADED = new HashSet<>();

    /** Réseau : {"Prix": ..., "NomStation": ...}. */
    private final Map<UUID, CompoundTag> networks = new HashMap<>();

    public static StationNetworks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(StationNetworks::load, StationNetworks::new, NAME);
    }

    public static void addLoaded(PriceBoardBlockEntity totem) {
        LOADED.add(totem);
    }

    public static void removeLoaded(PriceBoardBlockEntity totem) {
        LOADED.remove(totem);
    }

    /** Totem chargé du réseau le plus proche de {@code pos} dans le rayon, ou null. */
    @Nullable
    public static PriceBoardBlockEntity nearest(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, UUID network, int radius) {
        PriceBoardBlockEntity best = null;
        double bestDist = (double) radius * radius;
        for (PriceBoardBlockEntity totem : LOADED) {
            if (totem.getLevel() == level && !totem.isRemoved() && network.equals(totem.getNetwork())) {
                double d = totem.getBlockPos().distSqr(pos);
                if (d <= bestDist) {
                    bestDist = d;
                    best = totem;
                }
            }
        }
        return best;
    }

    public static void clear() {
        LOADED.clear();
    }

    @Nullable
    public CompoundTag state(UUID network) {
        return networks.get(network);
    }

    /** Enregistre l'état de ce totem comme celui de son réseau et l'applique aux autres totems chargés. */
    public void publish(PriceBoardBlockEntity source) {
        UUID id = source.getNetwork();
        if (id == null) {
            return;
        }
        CompoundTag state = new CompoundTag();
        state.put("Prix", source.prices().save());
        state.putString("NomStation", source.getStationName());
        networks.put(id, state);
        setDirty();
        if (source.getLevel() != null && source.getLevel().getServer() != null) {
            StationsGps.get(source.getLevel().getServer()).reseau(id, source.getStationName(), state.getCompound("Prix"));
        }
        for (PriceBoardBlockEntity totem : new ArrayList<>(LOADED)) {
            if (totem != source && id.equals(totem.getNetwork()) && !totem.isRemoved() && totem.getLevel() != null) {
                totem.applyNetworkState(state);
                PumpService.refreshStation(totem.getLevel(), totem.getBlockPos());
            }
        }
    }

    public static StationNetworks load(CompoundTag tag) {
        StationNetworks data = new StationNetworks();
        for (String key : tag.getAllKeys()) {
            data.networks.put(UUID.fromString(key), tag.getCompound(key));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        networks.forEach((id, state) -> tag.put(id.toString(), state));
        return tag;
    }
}
