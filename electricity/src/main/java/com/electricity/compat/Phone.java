package com.electricity.compat;

import com.electricity.block.LampBlockEntity;
import com.electricity.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Côté serveur de l'appli d'éclairage : seules les ampoules associées à la box du joueur sont visibles et commandables. */
public final class Phone {
    public static final boolean LOADED = true;
    private static final int RANGE = 40;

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
        Level level = p.level();
        switch (t.getString("op")) {
            case "scan" -> {
                ListTag found = new ListTag();
                for (LampBlockEntity l : lamps(level, box)) if (l.first() && (l.box == 0 || !Wifi.exists(level, BlockPos.of(l.box), l.gen))) if (l.volts > 0) found.add(info(l));
                r.put("found", found);
            }
            case "add" -> {
                LampBlockEntity l = lamp(level, box, t.getLong("p"));
                if (l != null && (l.box == 0 || !Wifi.exists(level, BlockPos.of(l.box), l.gen))) {
                    for (LampBlockEntity o : l.run()) {
                        o.box = box.asLong();
                        o.gen = gen;
                    }
                    l.apply(t.getCompound("set"));
                }
            }
            case "forget" -> {
                LampBlockEntity l = lamp(level, box, t.getLong("p"));
                if (l != null && mine(l, box, gen)) for (LampBlockEntity o : l.run()) {
                    o.box = 0;
                    o.sync();
                }
            }
            // Plusieurs lampes d'un coup : pièce, scène, tout éteindre.
            case "set" -> {
                for (Tag x : t.getList("list", Tag.TAG_COMPOUND)) {
                    CompoundTag c = (CompoundTag) x;
                    LampBlockEntity l = lamp(level, box, c.getLong("p"));
                    if (l != null && mine(l, box, gen)) l.apply(c);
                }
            }
            default -> {}
        }
        ListTag list = new ListTag();
        for (LampBlockEntity l : lamps(level, box)) if (mine(l, box, gen) && l.first()) list.add(info(l));
        r.put("lamps", list);
        Net.toPlayer(p, "hue", r);
    }

    private static boolean mine(LampBlockEntity l, BlockPos box, int gen) { return l.box == box.asLong() && l.gen == gen; }

    /** Ampoules connectées à portée de la box. */
    private static List<LampBlockEntity> lamps(Level level, BlockPos box) {
        List<LampBlockEntity> out = new ArrayList<>();
        for (GlobalPos g : LampBlockEntity.LOADED) {
            if (g.dimension() != level.dimension()) continue;
            LampBlockEntity l = lamp(level, box, g.pos().asLong());
            if (l != null) out.add(l);
        }
        out.sort(java.util.Comparator.comparingLong(l -> l.getBlockPos().asLong()));
        return out;
    }

    private static LampBlockEntity lamp(Level level, BlockPos box, long pos) {
        BlockPos p = BlockPos.of(pos);
        return p.distSqr(box) <= RANGE * RANGE && level.isLoaded(p) && level.getBlockEntity(p) instanceof LampBlockEntity l && l.bulb.smart ? l : null;
    }

    private static CompoundTag info(LampBlockEntity l) {
        CompoundTag c = new CompoundTag();
        c.putLong("p", l.getBlockPos().asLong());
        c.putString("style", l.style().id);
        c.putString("name", l.name);
        c.putString("room", l.room);
        c.putBoolean("on", l.on);
        c.putBoolean("live", l.volts >= 160);
        c.putBoolean("colored", l.colored);
        c.putInt("bri", l.bri);
        c.putInt("rgb", l.rgb);
        c.putInt("k", l.kelvin);
        c.putInt("fi", l.fadeIn);
        c.putInt("fo", l.fadeOut);
        if (l.cinema != null) c.putInt("dim", Math.round(l.dim * 100));
        return c;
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
