package com.persomanager.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Volume de la voix de chaque joueur (rempli par le plugin Simple Voice Chat s'il est installé) : ouvre la bouche. */
public final class MouthState {
    private MouthState() {}

    private record Level(float value, long time) {}

    private static final Map<UUID, Level> LEVELS = new ConcurrentHashMap<>();

    /** Appelé depuis le fil audio de Voice Chat avec un paquet PCM 16 bits. */
    public static void push(UUID id, short[] pcm) {
        if (id == null || pcm == null || pcm.length == 0) return;
        double sum = 0;
        for (short s : pcm) sum += (double) s * s;
        float rms = (float) Math.sqrt(sum / pcm.length) / 32768f;
        // ~0,01 = voix calme, ~0,15 = forte
        LEVELS.put(id, new Level(Math.min(1f, Math.max(0f, (rms - 0.006f) * 9f)), System.currentTimeMillis()));
    }

    /** Sa propre voix (micro). */
    public static void pushLocal(short[] pcm) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null) push(p.getUUID(), pcm);
    }

    /** Ouverture de la bouche (0 = fermée, 1 = grande ouverte) ; retombe en 120 ms après le dernier paquet. */
    public static float open(UUID id) {
        Level l = LEVELS.get(id);
        if (l == null) return 0f;
        long age = System.currentTimeMillis() - l.time;
        if (age > 400) { LEVELS.remove(id); return 0f; }
        return l.value * Math.max(0f, 1f - Math.max(0, age - 40) / 120f);
    }
}
