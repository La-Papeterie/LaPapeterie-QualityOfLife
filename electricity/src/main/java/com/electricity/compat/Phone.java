package com.electricity.compat;

import com.electricity.maison.Connecte;
import com.electricity.maison.Maison;
import com.electricity.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Côté serveur de l'appli d'éclairage : seuls les appareils associés à la box du joueur sont visibles et commandables. */
public final class Phone {
    public static final boolean LOADED = true;
    private static final int RANGE = Connecte.RANGE;

    private Phone() {}

    public static void handle(ServerPlayer p, CompoundTag t) {
        if (!LOADED) return;
        BlockPos box = BlockPos.of(t.getLong("box"));
        CompoundTag r = new CompoundTag();
        int gen = box.closerThan(p.blockPosition(), RANGE + 1) ? Wifi.generation(p, box) : -1;
        if (gen < 0) {
            r.putString("err", gen == -2 ? "auth" : "range");
            Net.toPlayer(p, "hue", r);
            return;
        }
        ServerLevel level = p.serverLevel();
        Maison maison = Maison.de(level);
        if (!maison.commande(level, box, gen, t)) switch (t.getString("op")) {
            case "scan" -> {
                ListTag found = new ListTag();
                for (Connecte c : Connecte.autour(level, box)) if (c.principal() && free(level, c) && c.alimente()) found.add(info(c));
                r.put("found", found);
            }
            case "add" -> {
                Connecte c = Connecte.de(level, box, t.getLong("p"));
                if (c != null && free(level, c)) c.associe(box.asLong(), gen);
            }
            case "forget" -> {
                Connecte c = Connecte.de(level, box, t.getLong("p"));
                if (c != null && mine(c, box, gen)) c.associe(0, 0);
            }
            // Plusieurs appareils d'un coup : groupe, scène, tout éteindre.
            case "set" -> {
                for (Tag x : t.getList("list", Tag.TAG_COMPOUND)) {
                    CompoundTag c = (CompoundTag) x;
                    Connecte l = Connecte.de(level, box, c.getLong("p"));
                    if (l != null && mine(l, box, gen)) l.regle(c);
                }
            }
            default -> {}
        }
        ListTag list = new ListTag();
        for (Connecte c : Connecte.autour(level, box)) if (mine(c, box, gen) && c.principal()) list.add(info(c));
        r.put("lamps", list);
        r.put("groupes", maison.groupes(box.asLong()).copy());
        r.put("programmes", maison.programmes(box.asLong()).copy());
        Net.toPlayer(p, "hue", r);
    }

    private static boolean mine(Connecte c, BlockPos box, int gen) { return c.box() == box.asLong() && c.gen() == gen; }

    /** Sans box, ou celle qu'il avait n'existe plus. */
    private static boolean free(Level level, Connecte c) { return c.box() == 0 || !Wifi.exists(level, BlockPos.of(c.box()), c.gen()); }

    private static CompoundTag info(Connecte c) {
        CompoundTag t = c.info();
        t.putLong("p", c.getBlockPos().asLong());
        t.putString("genre", c.genre());
        t.putBoolean("live", c.alimente());
        return t;
    }

    /** Seul endroit qui touche à la box de Quality of Life. */
    private static final class Wifi {
        /** Génération de la clé de cette box, -1 si elle est absente, -2 si le téléphone n'y est pas inscrit. */
        static int generation(ServerPlayer p, BlockPos pos) {
            var b = com.minephone.server.ServerWifi.box(p.level(), pos);
            if (b == null) return -1;
            String me = "iPhone de " + com.minephone.compat.Names.of(p);
            for (Tag x : b.clients) if (((CompoundTag) x).getString("type").equals("phone") && ((CompoundTag) x).getString("name").equals(me)) return b.gen;
            return -2;
        }

        static boolean exists(Level level, BlockPos pos, int gen) {
            if (!level.isLoaded(pos)) return true; // dans le doute, l'ampoule garde sa box
            var b = com.minephone.server.ServerWifi.box(level, pos);
            return b != null && b.gen == gen;
        }
    }
}
