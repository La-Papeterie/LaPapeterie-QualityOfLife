package fr.lapapeterie.mobilier;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/** Peinture des murs : une couleur par face de bloc, gardée à part des blocs. Rien n'est posé dans le monde, donc rien ne gêne devant le mur. */
public final class Peinture extends SavedData {
    public static final ResourceLocation PAQUET = Mobilier.id("peinture");
    /** Tronçon, puis bloc, puis les 6 faces (0 = nue). */
    private final Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<int[]>> chunks = new Long2ObjectOpenHashMap<>();

    static void init() {}

    public static Peinture of(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(Peinture::lit, Peinture::new, "lapapeterie_peinture");
    }

    private static Peinture lit(CompoundTag t) {
        Peinture p = new Peinture();
        for (String k : t.getAllKeys()) {
            CompoundTag c = t.getCompound(k);
            long[] pos = c.getLongArray("p");
            int[] col = c.getIntArray("c");
            var m = new Long2ObjectOpenHashMap<int[]>();
            for (int i = 0; i < pos.length && i * 6 + 6 <= col.length; i++) m.put(pos[i], java.util.Arrays.copyOfRange(col, i * 6, i * 6 + 6));
            p.chunks.put(Long.parseLong(k), m);
        }
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        chunks.forEach((k, m) -> {
            long[] pos = m.keySet().toLongArray();
            int[] col = new int[pos.length * 6];
            for (int i = 0; i < pos.length; i++) System.arraycopy(m.get(pos[i]), 0, col, i * 6, 6);
            CompoundTag c = new CompoundTag();
            c.putLongArray("p", pos);
            c.putIntArray("c", col);
            t.put(String.valueOf(k), c);
        });
        return t;
    }

    /** Peint une face (0 = enlever). Faux si rien ne change. */
    public boolean peint(ServerLevel l, BlockPos p, Direction f, int argb) {
        long k = ChunkPos.asLong(p);
        var m = chunks.get(k);
        int[] c = m == null ? null : m.get(p.asLong());
        if ((c == null ? 0 : c[f.ordinal()]) == argb) return false;
        if (m == null) chunks.put(k, m = new Long2ObjectOpenHashMap<>());
        if (c == null) m.put(p.asLong(), c = new int[6]);
        c[f.ordinal()] = argb;
        if (java.util.Arrays.stream(c).allMatch(v -> v == 0)) enleve(k, p.asLong());
        setDirty();
        envoie(l, p, c);
        return true;
    }

    private void enleve(long k, long p) {
        var m = chunks.get(k);
        m.remove(p);
        if (m.isEmpty()) chunks.remove(k);
    }

    private static void envoie(ServerLevel l, BlockPos p, int[] c) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeVarInt(1).writeLong(p.asLong());
        for (int v : c) b.writeInt(v);
        for (ServerPlayer s : PlayerLookup.tracking(l, p)) ServerPlayNetworking.send(s, PAQUET, b);
    }

    /** Un joueur reçoit un tronçon : on lui envoie sa peinture juste après. */
    public static void troncon(ServerPlayer s, ChunkPos c) {
        var m = of(s.serverLevel()).chunks.get(c.toLong());
        if (m == null) return;
        List<Long> pos = List.copyOf(m.keySet());
        for (int i = 0; i < pos.size(); i += 4000) {
            var part = pos.subList(i, Math.min(pos.size(), i + 4000));
            FriendlyByteBuf b = PacketByteBufs.create();
            b.writeVarInt(part.size());
            for (long p : part) {
                b.writeLong(p);
                for (int v : m.get(p)) b.writeInt(v);
            }
            ServerPlayNetworking.send(s, PAQUET, b);
        }
    }

    /** Le bloc peint a été cassé ou remplacé : sa peinture part avec lui. Un bloc posé devant n'y touche pas. */
    public static void change(ServerLevel l, BlockPos p, BlockState avant, BlockState apres) {
        if (avant.getBlock() == apres.getBlock()) return;
        Peinture d = of(l);
        long k = ChunkPos.asLong(p);
        var m = d.chunks.get(k);
        if (m == null || !m.containsKey(p.asLong())) return;
        d.enleve(k, p.asLong());
        d.setDirty();
        envoie(l, p, new int[6]);
    }
}
