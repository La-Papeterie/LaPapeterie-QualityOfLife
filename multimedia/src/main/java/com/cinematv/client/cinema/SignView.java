package com.cinematv.client.cinema;

import com.cinematv.block.CineSignBlockEntity;
import com.cinematv.cinema.CineTime;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Dessins d'un panneau (séance, bandeau, message), refaits en arrière-plan seulement quand leur contenu change. */
public final class SignView implements AutoCloseable {
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private static final class Slot {
        Object key;
        ImageTexture tex;
        volatile boolean busy;
        volatile NativeImage[] ready;
    }

    private final Map<String, Slot> slots = new HashMap<>();
    private volatile boolean closed;

    public static int[] colors() {
        return SignArt.COLORS;
    }

    public static SignView of(CineSignBlockEntity e) {
        if (!(e.view instanceof SignView)) e.view = new SignView();
        return (SignView) e.view;
    }

    /** Texture de ce dessin, ou null la toute première fois. L'ancienne reste affichée pendant que la nouvelle se prépare. */
    private ResourceLocation draw(String name, Object key, Supplier<BufferedImage> art) {
        Slot s = slots.computeIfAbsent(name, k -> new Slot());
        NativeImage[] l = s.ready;
        if (l != null) {
            s.ready = null;
            if (s.tex != null) s.tex.close();
            s.tex = new ImageTexture(l);
            s.busy = false;
        }
        if (!key.equals(s.key) && !s.busy) {
            s.key = key;
            s.busy = true;
            WebImages.WORK.execute(() -> {
                NativeImage[] n;
                try {
                    n = ImageTexture.levels(art.get());
                } catch (Throwable t) {
                    com.cinematv.CinemaTV.LOGGER.warn("Panneau de cinéma non dessiné", t);
                    s.busy = false;
                    return;
                }
                synchronized (this) {
                    if (closed) for (NativeImage i : n) i.close();
                    else s.ready = n;
                }
            });
        }
        return s.tex == null ? null : s.tex.id;
    }

    /** Pixels pour un côté de {@code blocks}, selon la plus grande dimension du panneau. */
    private static int[] size(float w, float h) {
        float k = Math.max(48, Math.min(256, 1280 / Math.max(w, h)));
        return new int[]{Math.max(32, Math.round(w * k)), Math.max(32, Math.round(h * k))};
    }

    public ResourceLocation message(int slot, float w, float h, String title, String sub) {
        int[] p = size(w, h);
        return draw("m" + slot, List.of(p[0], p[1], title, sub), () -> SignArt.message(p[0], p[1], title, sub));
    }

    public ResourceLocation band(float w, float h, String text, boolean lit) {
        int[] p = size(w, h);
        return draw("band", List.of(p[0], p[1], text, lit), () -> SignArt.band(p[0], p[1], text, lit));
    }

    /** Panneau de salle, à l'heure qu'il est. */
    public ResourceLocation board(CineSignBlockEntity e, float w, float h) {
        int[] p = size(w, h);
        int color = e.color;
        String name = e.board.getString("name"), number = number(e.label, name);
        if (e.mode == CineSignBlockEntity.NUMBER)
            return draw("board", List.of(p[0], p[1], color, number, name), () -> SignArt.number(p[0], p[1], number, name, color));
        long now = CineTime.now(e.getLevel());
        if (e.mode == CineSignBlockEntity.PROGRAMME) {
            String cinema = e.board.getString("cinema"), title = cinema.isEmpty() ? "Cinéma" : cinema, clock = CineTime.hour(now / (10 * CineTime.MINUTE) * (10 * CineTime.MINUTE));
            List<SignArt.Row> rows = rows(e, now);
            return draw("board", List.of(p[0], p[1], color, title, clock, rows), () -> SignArt.programme(p[0], p[1], title, clock, rows, color));
        }
        SignArt.Room r = room(e, number, name, now);
        return draw("board", List.of(p[0], p[1], color, r), () -> SignArt.room(p[0], p[1], r, color));
    }

    /** Affiche du film projeté depuis Internet, ou null : pas d'affiche, pas encore là, ou lien refusé. */
    public static WebImages.Entry poster(CineSignBlockEntity e) {
        if (e.mode != CineSignBlockEntity.ROOM) return null;
        for (CompoundTag s : shows(e)) {
            if (!s.getBoolean("run") || s.getString("img").isEmpty()) continue;
            WebImages.Entry i = WebImages.get(s.getString("img"));
            return i.texture() == null ? null : i;
        }
        return null;
    }

    /** Place de cette affiche sur un panneau de {@code w} sur {@code h} : x, y depuis le haut, largeur, hauteur. */
    public static float[] posterAt(WebImages.Entry i, float w, float h) { return SignArt.poster(w, h, ratio(i)); }

    private static float ratio(WebImages.Entry i) { return i == null ? 0 : i.width() / (float) i.height(); }

    /** Écrit à la main, sinon le nombre du nom de la salle (« Salle 3 »), sinon son nom entier. */
    static String number(String label, String name) {
        if (!label.isEmpty()) return label;
        Matcher m = DIGITS.matcher(name);
        return m.find() ? m.group() : name.isEmpty() ? "–" : name;
    }

    private static List<CompoundTag> shows(CineSignBlockEntity e) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag t : e.board.getList("shows", Tag.TAG_COMPOUND)) out.add((CompoundTag) t);
        return out;
    }

    /** Durée restante réelle d'une séance en cours (ms), ou -1 si elle est inconnue. */
    private static long remains(CompoundTag s) {
        if (!s.contains("dur")) return -1;
        return Math.max(0, s.getLong("dur") - position(s));
    }

    private static long position(CompoundTag s) {
        return s.contains("paused") ? s.getLong("paused") : Math.max(0, CinemaClient.now() - s.getLong("t0"));
    }

    private static SignArt.Room room(CineSignBlockEntity e, String number, String name, long now) {
        for (CompoundTag s : shows(e)) {
            if (!s.getBoolean("run")) continue;
            long left = remains(s);
            if (left == 0) continue; // le serveur l'annoncera dans un instant
            boolean pause = s.contains("paused");
            float part = left < 0 ? -1 : Math.round(20f * position(s) / s.getLong("dur")) / 20f; // la barre avance de 5 % en 5 % : peu de dessins à refaire
            return new SignArt.Room(number, name, pause ? "EN PAUSE" : "EN COURS", 3, s.getString("f"), left < 0 || pause ? "" : "Fin à " + CineTime.hour(s.getLong("end")), "", part, ratio(poster(e)));
        }
        for (CompoundTag s : shows(e)) {
            long at = s.getLong("at");
            if (s.getBoolean("run") || at <= now) continue;
            int left = s.getInt("left");
            boolean soon = at - now < CineTime.HOUR;
            String seats = left < 0 ? "" : left == 0 ? "Complet" : left == 1 ? "1 place" : left + " places", day = CineTime.day(at, now);
            return new SignArt.Room(number, name, soon ? "ENTRÉE OUVERTE" : "PROCHAINE SÉANCE", soon ? 2 : 0, s.getString("f"), CineTime.hour(at), seats.isEmpty() ? day : day + " · " + seats, -1, 0);
        }
        return new SignArt.Room(number, name, "SALLE FERMÉE", 0, "Pas de séance prévue", "", "", -1, 0);
    }

    private static List<SignArt.Row> rows(CineSignBlockEntity e, long now) {
        List<SignArt.Row> out = new ArrayList<>();
        for (CompoundTag s : shows(e)) {
            boolean run = s.getBoolean("run");
            long at = s.getLong("at");
            if (run ? remains(s) == 0 : at <= now) continue;
            int left = s.getInt("left");
            String state = run ? "En cours" : left == 0 ? "Complet" : at - now < CineTime.HOUR ? "Entrée" : left > 0 && left <= 10 ? left + (left > 1 ? " places" : " place") : "";
            out.add(new SignArt.Row(run ? "En salle" : CineTime.hour(at), s.getString("f"), s.getString("h"), state, run || left == 0 ? 3 : state.equals("Entrée") ? 2 : 1));
        }
        return out;
    }

    @Override
    public void close() {
        synchronized (this) {
            closed = true;
            for (Slot s : slots.values()) if (s.ready != null) for (NativeImage i : s.ready) i.close();
        }
        for (Slot s : slots.values()) if (s.tex != null) s.tex.close();
        slots.clear();
    }
}
