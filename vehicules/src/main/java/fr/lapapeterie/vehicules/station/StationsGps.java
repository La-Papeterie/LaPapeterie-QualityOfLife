package fr.lapapeterie.vehicules.station;

import fr.lapapeterie.vehicules.block.PriceBoardBlock;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Totems connus du GPS, chacun à sa propre position, même loin des joueurs : {@code <monde>/data/lapapeterie_stations_gps.dat}.
 * Un totem s'inscrit quand il est posé, chargé ou modifié, et se retire quand on le casse.
 */
public class StationsGps extends SavedData {
    public static final String NAME = "lapapeterie_stations_gps";

    /** @param reseau totems reliés qui partagent leurs prix, ou null */
    public record Station(String monde, BlockPos pos, String nom, UUID reseau, CompoundTag prix, int couleur) {
        /** Prix de chaque carburant de la configuration. */
        public StationPrices tarifs() {
            StationPrices p = new StationPrices();
            p.load(prix);
            return p;
        }
    }

    private final TreeMap<String, Station> stations = new TreeMap<>();

    public static StationsGps get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(StationsGps::load, StationsGps::new, NAME);
    }

    public Collection<Station> toutes() {
        return stations.values();
    }

    /** Oublie les totems disparus sans être cassés (WorldEdit, mod retiré), quand leur chunk est là pour le vérifier. */
    public void verifie(MinecraftServer s) {
        for (ServerLevel l : s.getAllLevels()) {
            String monde = l.dimension().location().toString();
            if (stations.values().removeIf(q -> {
                if (!q.monde.equals(monde)) return false;
                LevelChunk c = l.getChunkSource().getChunkNow(q.pos.getX() >> 4, q.pos.getZ() >> 4);
                return c != null && !(c.getBlockState(q.pos).getBlock() instanceof PriceBoardBlock);
            })) setDirty();
        }
    }

    private static String cle(String monde, BlockPos p) {
        return monde + "|" + p.asLong();
    }

    private void met(Station s) {
        if (!s.equals(stations.put(cle(s.monde, s.pos), s))) setDirty();
    }

    public static void inscrit(PriceBoardBlockEntity t) {
        Level l = t.getLevel();
        if (l == null || l.isClientSide || l.getServer() == null) return;
        get(l.getServer()).met(new Station(l.dimension().location().toString(), t.getBlockPos().immutable(), t.getStationName(), t.getNetwork(), t.prices().save(), t.getAccentColor()));
    }

    public static void retire(Level l, BlockPos p) {
        if (l.getServer() == null) return;
        StationsGps g = get(l.getServer());
        if (g.stations.remove(cle(l.dimension().location().toString(), p)) != null) g.setDirty();
    }

    /** Prix changés dans un réseau : ses totems déchargés changent aussi. */
    void reseau(UUID id, String nom, CompoundTag prix) {
        for (Station s : java.util.List.copyOf(stations.values())) if (id.equals(s.reseau)) met(new Station(s.monde, s.pos, nom, id, prix.copy(), s.couleur));
    }

    public static StationsGps load(CompoundTag tag) {
        StationsGps g = new StationsGps();
        for (String k : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(k);
            g.stations.put(k, new Station(t.getString("Monde"), BlockPos.of(t.getLong("Pos")), t.getString("Nom"), t.hasUUID("Reseau") ? t.getUUID("Reseau") : null, t.getCompound("Prix"), t.getInt("Couleur")));
        }
        return g;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        stations.forEach((k, s) -> {
            CompoundTag t = new CompoundTag();
            t.putString("Monde", s.monde);
            t.putLong("Pos", s.pos.asLong());
            t.putString("Nom", s.nom);
            if (s.reseau != null) t.putUUID("Reseau", s.reseau);
            t.put("Prix", s.prix.copy());
            t.putInt("Couleur", s.couleur);
            tag.put(k, t);
        });
        return tag;
    }
}
