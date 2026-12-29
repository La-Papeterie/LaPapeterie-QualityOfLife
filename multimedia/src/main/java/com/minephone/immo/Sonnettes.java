package com.minephone.immo;

import com.cinematv.vue.Vues;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.portes.Portes;
import com.minephone.server.PhoneData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sonnettes à caméra : la sonnette de MalisisDoors d'un logement montre qui est devant et ouvre une porte depuis le téléphone. Elle est
 * connue dès qu'on appuie dessus une fois. Rangé dans le logement, « sonnettes » : p, porte (bloc de la porte, choisi ou le plus proche)
 * et visites (n, ts).
 */
public final class Sonnettes {
    private Sonnettes() {}

    private static final int AUTOUR = 8, VISITES = 10, MAX = 6;

    public static boolean sonnette(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals("malisisdoors:doorbell"); }

    private static List<CompoundTag> liste(CompoundTag l) {
        return l.getList("sonnettes", Tag.TAG_COMPOUND).stream().map(x -> (CompoundTag) x).toList();
    }

    private static CompoundTag trouve(CompoundTag l, long p) {
        for (CompoundTag s : liste(l)) if (s.getLong("p") == p) return s;
        return null;
    }

    /** Logement {@code id} si ce joueur l'habite, sinon null. */
    private static CompoundTag chez(ServerPlayer p, long id) {
        CompoundTag l = Logements.trouve(p.server, id);
        return l != null && Logements.occupants(l).contains(p.getUUID()) ? l : null;
    }

    /** Vrai si ce joueur habite le logement {@code id} et que {@code pos} en est une sonnette : il peut regarder par sa caméra. */
    public static boolean voit(ServerPlayer p, long id, BlockPos pos) {
        CompoundTag l = chez(p, id);
        return l != null && trouve(l, pos.asLong()) != null;
    }

    public static ServerLevel monde(ServerPlayer p, long id) {
        CompoundTag l = chez(p, id);
        return l == null ? null : Logements.monde(p.server, l);
    }

    /** On vient d'appuyer : la retient, et note le visiteur ({@code null} : un habitant). */
    static void appuie(ServerPlayer p, CompoundTag l, BlockPos pos, boolean visite) {
        CompoundTag s = trouve(l, pos.asLong());
        if (s == null) {
            ListTag q = l.getList("sonnettes", Tag.TAG_COMPOUND);
            if (q.size() >= MAX || !sonnette(p.level().getBlockState(pos))) return;
            s = new CompoundTag();
            s.putLong("p", pos.asLong());
            q.add(s);
            l.put("sonnettes", q);
            if (!visite) p.displayClientMessage(net.minecraft.network.chat.Component.literal("Sonnette ajoutée à l'appli Sonnette de " + l.getString("nom")), true);
        }
        if (visite) {
            ListTag v = s.getList("visites", Tag.TAG_COMPOUND);
            CompoundTag c = new CompoundTag();
            c.putString("n", Names.of(p));
            c.putLong("ts", System.currentTimeMillis());
            v.add(0, c);
            while (v.size() > VISITES) v.remove(v.size() - 1);
            s.put("visites", v);
        }
        PhoneData.get(p.server).setDirty();
    }

    /** Portes de ce logement près de la sonnette, la plus proche d'abord. */
    private static List<BlockPos> portes(ServerLevel w, CompoundTag l, BlockPos pos) {
        Set<BlockPos> r = new LinkedHashSet<>();
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-AUTOUR, -3, -AUTOUR), pos.offset(AUTOUR, 4, AUTOUR))) {
            if (w.getBlockState(q).isAir()) continue;
            BlockPos m = Portes.maitre(w, q.immutable());
            if (m == null || r.contains(m)) continue;
            CompoundTag o = Logements.autour(w, m, Logements.BOITE);
            if (o != null && o.getLong("id") == l.getLong("id")) r.add(m);
        }
        List<BlockPos> t = new ArrayList<>(r);
        t.sort(Comparator.comparingDouble(m -> m.distSqr(pos)));
        return t;
    }

    private static BlockPos porte(ServerLevel w, CompoundTag l, CompoundTag s) {
        if (s.contains("porte") && Portes.maitre(w, BlockPos.of(s.getLong("porte"))) != null) return BlockPos.of(s.getLong("porte"));
        List<BlockPos> t = portes(w, l, BlockPos.of(s.getLong("p")));
        s.remove("porte");
        if (t.isEmpty()) return null;
        s.putLong("porte", t.get(0).asLong());
        return t.get(0);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        CompoundTag l = chez(p, t.getLong("id")), s = l == null ? null : trouve(l, t.getLong("p"));
        ServerLevel w = s == null ? null : Logements.monde(p.server, l);
        if (w != null) {
            BlockPos pos = BlockPos.of(s.getLong("p"));
            switch (t.getString("a")) {
                case "sonnette_ouvre" -> {
                    Vues.charge(w, pos);
                    BlockPos m = porte(w, l, s);
                    if (m != null) Portes.bascule(w, m);
                }
                case "sonnette_porte" -> { // la suivante
                    Vues.charge(w, pos);
                    BlockPos m = porte(w, l, s);
                    List<BlockPos> r = portes(w, l, pos);
                    if (!r.isEmpty()) s.putLong("porte", r.get((r.indexOf(m) + 1) % r.size()).asLong());
                }
                default -> {}
            }
            PhoneData.get(p.server).setDirty();
        }
        envoie(p);
    }

    private static void envoie(ServerPlayer p) {
        ListTag out = new ListTag();
        for (CompoundTag l : Logements.liste(p.server)) {
            if (!Logements.occupants(l).contains(p.getUUID())) continue;
            ServerLevel w = Logements.monde(p.server, l);
            if (w == null) continue;
            for (CompoundTag s : liste(l)) {
                BlockPos pos = BlockPos.of(s.getLong("p"));
                boolean la = w.isLoaded(pos);
                if (la && !sonnette(w.getBlockState(pos))) { // cassée
                    l.getList("sonnettes", Tag.TAG_COMPOUND).remove(s);
                    PhoneData.get(p.server).setDirty();
                    continue;
                }
                CompoundTag o = new CompoundTag();
                o.putLong("id", l.getLong("id"));
                o.putString("nom", Conso.nom(l));
                o.putString("dim", l.getString("dim"));
                o.putLong("p", s.getLong("p"));
                o.put("visites", s.getList("visites", Tag.TAG_COMPOUND).copy());
                BlockPos m = la ? porte(w, l, s) : null;
                o.putString("porte", m == null ? "" : Portes.genre(w, m) + " à " + Math.max(1, (int) Math.sqrt(m.distSqr(pos))) + " bloc(s)");
                o.putBoolean("ouverte", m != null && Portes.ouverte(w, m));
                out.add(o);
            }
        }
        CompoundTag t = new CompoundTag();
        t.putString("a", "sonnettes");
        t.put("l", out);
        Net.toPlayer(p, t);
    }
}
