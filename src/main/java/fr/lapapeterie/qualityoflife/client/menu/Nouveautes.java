package fr.lapapeterie.qualityoflife.client.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.qualityoflife.client.menu.ui.PageNotes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Notes de mise à jour de tous les mods, la plus récente en premier. Le fichier est distribué avec le modpack, à part du
 * mod : ajouter une note ne demande pas de nouvelle version.
 */
final class Nouveautes {
    private Nouveautes() {}

    private static final Path FICHIER = FabricLoader.getInstance().getConfigDir().resolve("fancymenu/assets/lapapeterie/nouveautes.json");
    /** Dernière note vue par le joueur. */
    private static final Path VUE = FabricLoader.getInstance().getConfigDir().resolve("lapapeterie_nouveautes_vues.txt");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);

    private static List<PageNotes.Note> notes = List.of();
    private static long lu = -1;
    private static int neuves;

    private static String texte(JsonObject o, String cle) { return o.has(cle) ? o.get(cle).getAsString() : ""; }

    private static String cle(JsonObject n) { return texte(n, "mod") + " " + texte(n, "version"); }

    static void lis() {
        try {
            long d = Files.exists(FICHIER) ? Files.getLastModifiedTime(FICHIER).toMillis() : 0;
            if (d == lu) return;
            lu = d;
            notes = List.of();
            neuves = 0;
            if (d == 0) return;
            String vue = Files.exists(VUE) ? Files.readString(VUE).strip() : "";
            List<PageNotes.Note> l = new ArrayList<>();
            JsonArray a = JsonParser.parseString(Files.readString(FICHIER)).getAsJsonObject().getAsJsonArray("notes");
            boolean neuf = true;
            for (JsonElement e : a) {
                JsonObject n = e.getAsJsonObject();
                if (cle(n).equals(vue)) neuf = false;
                if (neuf) neuves++;
                List<PageNotes.Partie> p = new ArrayList<>();
                for (JsonElement q : n.getAsJsonArray("parties")) {
                    JsonObject o = q.getAsJsonObject();
                    List<String> pts = new ArrayList<>();
                    for (JsonElement s : o.getAsJsonArray("points")) pts.add(s.getAsString());
                    p.add(new PageNotes.Partie(texte(o, "titre"), pts));
                }
                String jour = texte(n, "date");
                try { jour = LocalDate.parse(jour).format(JOUR); } catch (Exception ignored) {}
                l.add(new PageNotes.Note(texte(n, "titre"), texte(n, "mod"), texte(n, "version"), jour, neuf, p));
            }
            notes = l;
        } catch (Exception e) {
            LogUtils.getLogger().warn("Notes de mise à jour illisibles", e);
        }
    }

    static String pastille() { return neuves == 0 ? null : neuves > 9 ? "9+" : String.valueOf(neuves); }

    static Screen ecran(Screen parent) {
        lis();
        List<PageNotes.Note> l = notes;
        EcranMenu e = new EcranMenu("Nouveautés", parent);
        e.surface = new Surface(new PageNotes(l, e::onClose), Surface.Fond.JEU);
        if (neuves > 0) {
            neuves = 0;
            lu = -1; // relu la prochaine fois, sans les pastilles
            try { Files.writeString(VUE, l.get(0).mod() + " " + l.get(0).version()); } catch (Exception ignored) {}
        }
        return e;
    }
}
