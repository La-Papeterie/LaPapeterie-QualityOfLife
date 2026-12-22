package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Mineciné : cinémas, séances en vente et billets du joueur, reçus du serveur. */
public final class ClientCine {
    public static final List<CompoundTag> cinemas = new ArrayList<>(), mine = new ArrayList<>();
    public static boolean loaded;
    /** Heure du serveur - heure d'ici (ms). */
    private static long shift;

    private ClientCine() {}

    public static void request() {
        send("cine_sync", new CompoundTag());
    }

    public static void send(String a, CompoundTag t) {
        t.putString("a", a);
        Net.toServer(t);
    }

    static void update(CompoundTag t) {
        shift = t.getLong("now") - System.currentTimeMillis();
        cinemas.clear();
        for (Tag x : t.getList("cinemas", Tag.TAG_COMPOUND)) cinemas.add((CompoundTag) x);
        cinemas.sort(Comparator.comparing(c -> c.getString("name")));
        mine.clear();
        for (Tag x : t.getList("mine", Tag.TAG_COMPOUND)) mine.add((CompoundTag) x);
        mine.sort(Comparator.comparingLong(c -> c.getLong("at")));
        loaded = true;
    }

    public static long now() {
        return System.currentTimeMillis() + shift;
    }

    public static CompoundTag cinema(String id) {
        for (CompoundTag c : cinemas) if (c.getString("id").equals(id)) return c;
        return null;
    }

    /** Séances à venir d'un cinéma, dans l'ordre. */
    public static List<CompoundTag> shows(String company) {
        List<CompoundTag> out = new ArrayList<>();
        CompoundTag c = cinema(company);
        if (c != null) for (Tag x : c.getList("shows", Tag.TAG_COMPOUND)) if (((CompoundTag) x).getLong("at") > now()) out.add((CompoundTag) x);
        out.sort(Comparator.comparingLong(s -> s.getLong("at")));
        return out;
    }

    public static CompoundTag show(String company, String room, int show, long at) {
        for (CompoundTag s : shows(company))
            if (s.getString("room").equals(room) && s.getInt("show") == show && s.getLong("at") == at) return s;
        return null;
    }

    // Séances en heure réelle : l'heure du monde (celle du téléphone) passe bien plus vite

    private static java.time.ZonedDateTime local(long ms) {
        return Instant.ofEpochMilli(ms - shift).atZone(ZoneId.systemDefault());
    }

    public static String hour(long ms) {
        return local(ms).format(DateTimeFormatter.ofPattern("HH'h'mm"));
    }

    public static String day(long ms) {
        LocalDate d = local(ms).toLocalDate(), today = LocalDate.now();
        if (d.equals(today)) return "Aujourd'hui";
        if (d.equals(today.plusDays(1))) return "Demain";
        String s = d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH));
        return s.substring(0, 1).toUpperCase(Locale.FRENCH) + s.substring(1);
    }

    public static String length(long ms) {
        long m = Math.max(1, Math.round(ms / 60_000.0));
        return m < 60 ? m + " min" : m / 60 + " h " + String.format("%02d", m % 60);
    }

    /** « C7 » : rangée C, place 7. */
    public static String seat(int i, int cols) {
        return (char) ('A' + i / cols) + String.valueOf(i % cols + 1);
    }

    public static boolean taken(CompoundTag show, int seat) {
        for (int i : show.getIntArray("taken")) if (i == seat) return true;
        return false;
    }

    /** Couleur d'affiche d'un film, toujours la même pour un titre. */
    public static int poster(String film, boolean dark) {
        return 0xFF000000 | net.minecraft.util.Mth.hsvToRgb((film.hashCode() & 0xFFFF) / 65536f, 0.62f, dark ? 0.24f : 0.55f);
    }
}
