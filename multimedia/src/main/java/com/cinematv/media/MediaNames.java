package com.cinematv.media;

import java.util.Comparator;
import java.util.Locale;

/**
 * Rangement des vidéos dans {@code <monde>/cinematv_media/} : {@code papeflix/films/Titre.mp4} et
 * {@code papeflix/series/NomDeLaSerie/episode1.mp4} (un dossier de saison est possible entre les deux).
 * Le nom du fichier est le titre. Les fichiers posés directement dans cinematv_media restent des films.
 */
public final class MediaNames {
    public static boolean video(String name) {
        return name.toLowerCase(Locale.ROOT).matches(".*[.](webm|mp4|m4v|mkv|mov)$");
    }

    /** Titre d'un film ou d'un épisode : le nom du fichier, sans dossier ni extension. */
    public static String title(String name) {
        return pretty(name.substring(name.lastIndexOf('/') + 1).replaceAll("[.][^.]+$", ""), false);
    }

    /** « GameOfThrone » devient « Game Of Throne », « Prison_Break » devient « Prison Break ». */
    private static String pretty(String s, boolean camel) {
        s = s.replace('_', ' ').trim();
        return camel && !s.contains(" ") ? s.replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", " ") : s;
    }

    /** Place du dossier de la série dans le chemin, ou -1 si ce n'est pas un épisode. */
    private static int seriesAt(String[] p) {
        for (int i = 0; i + 2 < p.length; i++) if (p[i].matches("(?iu)s[ée]ries?")) return i + 1;
        return -1;
    }

    /** Nom de la série, ou "" pour un film. */
    public static String series(String name) {
        String[] p = name.split("/");
        int i = seriesAt(p);
        return i < 0 ? "" : pretty(p[i], true);
    }

    /** Saison (dossier entre la série et l'épisode), ou "". */
    public static String season(String name) {
        String[] p = name.split("/");
        int i = seriesAt(p);
        return i < 0 || i + 2 >= p.length ? "" : pretty(p[i + 1], true);
    }

    /** Titre complet, compréhensible seul : « Game Of Throne · Saison 1 · episode1 ». */
    public static String label(String name) {
        String s = series(name), n = season(name);
        return (s.isEmpty() ? "" : s + " · ") + (n.isEmpty() ? "" : n + " · ") + title(name);
    }

    /** Films d'abord, puis les séries ; « episode2 » avant « episode10 ». */
    public static final Comparator<String> ORDER = (a, b) -> {
        boolean sa = !series(a).isEmpty(), sb = !series(b).isEmpty();
        return sa != sb ? sa ? 1 : -1 : natural(label(a), label(b));
    };

    static int natural(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            if (Character.isDigit(a.charAt(i)) && Character.isDigit(b.charAt(j))) {
                int x = i, y = j;
                while (x < a.length() && Character.isDigit(a.charAt(x))) x++;
                while (y < b.length() && Character.isDigit(b.charAt(y))) y++;
                int c = new java.math.BigInteger(a.substring(i, x)).compareTo(new java.math.BigInteger(b.substring(j, y)));
                if (c != 0) return c;
                i = x;
                j = y;
                continue;
            }
            int c = Character.compare(Character.toLowerCase(a.charAt(i++)), Character.toLowerCase(b.charAt(j++)));
            if (c != 0) return c;
        }
        return (a.length() - i) - (b.length() - j);
    }

    private MediaNames() {}
}
