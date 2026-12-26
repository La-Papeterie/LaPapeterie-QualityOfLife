package com.electricity.maison;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** Appareil qu'une box Wi-Fi peut commander : ampoule, prise ou bouton de volet connectés. */
public interface Connecte {
    /** Appareils chargés, côté serveur. */
    Set<GlobalPos> LOADED = ConcurrentHashMap.newKeySet();
    int RANGE = 40;

    /** Ce que cet appareil retient de sa box et de sa place dans la maison. */
    final class Lien {
        public long box;
        public int gen;
        public String name = "", room = "";

        public void save(CompoundTag t) {
            if (box != 0) t.putLong("box", box);
            t.putInt("gen", gen);
            t.putString("name", name);
            t.putString("room", room);
        }

        public void load(CompoundTag t) {
            box = t.getLong("box");
            gen = t.getInt("gen");
            name = t.getString("name");
            room = t.getString("room");
        }

        void info(CompoundTag c) {
            c.putString("name", name);
            c.putString("room", room);
        }

        /** Nom et groupe, si le réglage en parle. */
        public void regle(CompoundTag t) {
            if (t.contains("name")) name = coupe(t.getString("name"));
            if (t.contains("room")) room = coupe(t.getString("room"));
        }
    }

    static String coupe(String s) {
        s = s.strip();
        return s.length() > 24 ? s.substring(0, 24) : s;
    }

    /** Sa place. Surtout pas « getBlockPos » : ce nom de Minecraft change dans le jar final, l'interface ne le retrouverait pas. */
    BlockPos place();

    /** Peut rejoindre une box (une ampoule ordinaire ou une prise simple : non). */
    boolean connectable();

    /** « lamp », « outlet » ou « shutter ». */
    String genre();

    long box();
    int gen();
    String groupe();

    /** Rejoint une box, ou la quitte (0). */
    void associe(long box, int gen);

    boolean alimente();

    /** Un seul bloc parle pour ceux qui marchent ensemble. */
    default boolean principal() { return true; }

    /** État envoyé au téléphone. */
    CompoundTag info();

    /** Applique les réglages présents : on, bri, rgb, k, open, name, room… */
    void regle(CompoundTag t);

    static Connecte de(Level level, BlockPos box, long pos) {
        BlockPos p = BlockPos.of(pos);
        return p.distSqr(box) <= RANGE * RANGE && level.isLoaded(p) && level.getBlockEntity(p) instanceof Connecte c && c.connectable() ? c : null;
    }

    /** Appareils connectables à portée de la box. */
    static List<Connecte> autour(Level level, BlockPos box) {
        List<Connecte> out = new ArrayList<>();
        for (GlobalPos g : LOADED) {
            if (g.dimension() != level.dimension()) continue;
            Connecte c = de(level, box, g.pos().asLong());
            if (c != null) out.add(c);
        }
        out.sort(Comparator.comparingLong(c -> c.place().asLong()));
        return out;
    }
}
