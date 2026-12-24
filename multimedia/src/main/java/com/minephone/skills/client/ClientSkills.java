package com.minephone.skills.client;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Compétences, soif, vessie (reçues du serveur chaque seconde) et séances de sport en cours (tous les joueurs). */
public final class ClientSkills {
    public static CompoundTag xp = new CompoundTag();
    public static float thirst = 100, bladder, hygiene = 100, moral = com.minephone.skills.Mental.DEPART, violence, delits;
    public static int books;
    /** Muscles (0..1 par zone), gains du jour et leurs limites, vitesse en plus : affichés par l'appli Santé. */
    public static CompoundTag muscles = new CompoundTag(), day = new CompoundTag();
    public static double dayXp = 1, dayPoints = 1, speed;
    public static boolean loaded;

    /** Séance : type, machine, début (heure locale), phase reçue 0..1, compteur (coups ou répétitions). */
    public static final class Gym {
        public final String type;
        public final BlockPos pos;
        public final long since;
        public float phase, shown, yaw;
        public float stride, strideT, belt, beltT; // foulée accumulée (tapis) : la cadence change sans saut
        public long smoothAt;
        public double x, y, z;
        public int count;
        public long punchAt;
        public boolean punchLeft;

        Gym(String type, BlockPos pos, long since) {
            this.type = type;
            this.pos = pos;
            this.since = since;
        }
    }

    public record Ended(Gym gym, long at) {}

    public static final Map<UUID, Gym> GYM = new ConcurrentHashMap<>();
    public static final Map<UUID, Ended> ENDED = new ConcurrentHashMap<>();

    private ClientSkills() {}

    public static void receive(String a, CompoundTag t) {
        if (a.equals("skills")) {
            xp = t.getCompound("xp");
            thirst = t.getFloat("thirst");
            bladder = t.getFloat("bladder");
            hygiene = t.getFloat("hygiene");
            moral = t.getFloat("moral");
            violence = t.getFloat("violence");
            delits = t.getFloat("delits");
            books = t.getInt("books");
            muscles = t.getCompound("muscles");
            day = t.getCompound("day");
            dayXp = Math.max(1, t.getDouble("day_xp"));
            dayPoints = Math.max(1, t.getDouble("day_points"));
            speed = t.getDouble("speed");
            loaded = true;
            return;
        }
        if (a.equals("muscles")) {
            CompoundTag m = t.getCompound("m");
            for (String k : m.getAllKeys()) {
                int[] p = m.getIntArray(k);
                float[] v = new float[p.length];
                for (int i = 0; i < v.length; i++) v[i] = p[i] / 100f;
                fr.lapapeterie.qualityoflife.Musculature.setClient(UUID.fromString(k), v);
            }
            return;
        }
        CompoundTag m = t.getCompound("states");
        Map<UUID, Gym> old = new HashMap<>(GYM);
        GYM.clear();
        UUID me = net.minecraft.client.Minecraft.getInstance().player == null ? null : net.minecraft.client.Minecraft.getInstance().player.getUUID();
        for (String k : m.getAllKeys()) {
            UUID id = UUID.fromString(k);
            CompoundTag e = m.getCompound(k);
            BlockPos pos = BlockPos.of(e.getLong("pos"));
            Gym g = old.get(id);
            if (g == null || !g.pos.equals(pos)) {
                g = new Gym(e.getString("type"), pos, System.currentTimeMillis());
                if (id.equals(me)) GymInput.begin(g);
            }
            int count = e.getInt("count");
            if (g.type.equals("bag") && count > g.count && !id.equals(me)) { // coup d'un autre joueur : on le rejoue
                g.punchAt = System.currentTimeMillis();
                g.punchLeft = e.getBoolean("left");
            }
            g.yaw = e.getFloat("yaw");
            g.x = e.getDouble("x");
            g.y = e.getDouble("y");
            g.z = e.getDouble("z");
            g.count = count;
            if (!id.equals(me)) g.phase = e.getFloat("phase");
            GYM.put(id, g);
            ENDED.remove(id);
        }
        for (var e : old.entrySet())
            if (!GYM.containsKey(e.getKey())) {
                ENDED.put(e.getKey(), new Ended(e.getValue(), System.currentTimeMillis()));
                if (e.getKey().equals(me)) GymInput.end();
            }
    }

    public static Gym at(BlockPos pos) {
        for (Gym g : GYM.values()) if (g.pos.equals(pos)) return g;
        return null;
    }

    public static Ended endedAt(BlockPos pos) {
        for (Ended e : ENDED.values()) if (e.gym().pos.equals(pos)) return e;
        return null;
    }

    public static boolean inUse(BlockPos pos) {
        return at(pos) != null;
    }
}
