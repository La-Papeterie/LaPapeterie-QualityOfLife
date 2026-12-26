package com.electricity.maison;

import net.minecraft.nbt.CompoundTag;

/** Programmation : une heure, une cible (groupe, genre d'appareil), une action. Heures en minutes depuis minuit ; -1 au lever du soleil, -2 au coucher. */
public final class Programme {
    public static final int LEVER = -1, COUCHER = -2;

    private Programme() {}

    /** Minute où il part aujourd'hui. */
    public static int minute(CompoundTag p, int lever, int coucher) {
        int m = p.getInt("m");
        return m == LEVER ? lever : m == COUCHER ? coucher : Math.floorMod(m, 1440);
    }

    /** L'heure est-elle passée entre {@code avant} (exclu) et {@code apres} (compris) ? Une heure reculée ne déclenche rien ; une nuit dormie, si. */
    public static boolean passe(int avant, int apres, int m) {
        int ecoule = Math.floorMod(apres - avant, 1440);
        return ecoule > 0 && ecoule < 1200 && Math.floorMod(m - avant - 1, 1440) < ecoule;
    }

    /** Copie propre d'un programme venu d'un joueur, ou null. */
    public static CompoundTag propre(CompoundTag t) {
        CompoundTag p = new CompoundTag();
        int m = t.getInt("m");
        if (m < COUCHER || m >= 1440) return null;
        p.putInt("m", m);
        String k = t.getString("k");
        if (!k.equals("lamp") && !k.equals("outlet") && !k.equals("shutter")) return null;
        p.putString("k", k);
        p.putString("room", Connecte.coupe(t.getString("room")));
        p.putBoolean("once", t.getBoolean("once"));
        p.putBoolean("en", !t.contains("en") || t.getBoolean("en"));
        CompoundTag a = t.getCompound("a"), b = new CompoundTag();
        if (a.contains("on")) b.putBoolean("on", a.getBoolean("on"));
        for (String n : new String[]{"bri", "rgb", "k", "open"}) if (a.contains(n)) b.putInt(n, a.getInt(n));
        if (b.isEmpty()) return null;
        p.put("a", b);
        return p;
    }
}
