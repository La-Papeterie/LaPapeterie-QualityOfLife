package com.persomanager.clothing;

import java.util.List;
import java.util.Set;

/** Vêtement de l'autre rayon le plus proche, quand un admin change le sexe d'un personnage. */
public final class Equivalents {
    private Equivalents() {}

    /** Réservé à l'autre sexe (sexe « M » ou « F »). */
    public static boolean unfit(String id, String sex) {
        String g = Clothes.GENDER.getOrDefault(id, "");
        return !g.isEmpty() && !g.equals(sex);
    }

    /** Remplaçant de même famille et de même couleur si possible ; une pièce déjà possédée passe avant. "" = aucun. */
    public static String of(String id, String sex, Set<String> owned) {
        List<String> ok = candidates(id).stream().filter(c -> Clothes.SLOT_OF.get(c) == Clothes.SLOT_OF.get(id) && !unfit(c, sex)).toList();
        for (String c : ok) if (owned.contains(c)) return c;
        return ok.isEmpty() ? "" : ok.get(0);
    }

    /** Pantalon à mettre à la place du bas d'une robe. */
    public static String trousers(Set<String> owned) {
        for (String c : List.of("jean_bleu", "jean_noir", "chino_beige")) if (owned.contains(c)) return c;
        return "jean_bleu";
    }

    private static List<String> candidates(String id) {
        String c = id.replaceFirst("^(crop_top|soutien_gorge|brassiere_sport|maillot_corps|[a-z]+)_?", "")
                .replaceFirst("noire$", "noir").replaceFirst("blanche$", "blanc").replaceFirst("bleue$", "bleu").replaceFirst("verte$", "vert").replaceFirst("^ete_", "");
        boolean dark = c.equals("noir") || c.equals("bleu") || c.equals("carreaux") || c.startsWith("gris");
        if (id.equals("robe_fleurie")) return List.of("chemise_hawai", "tshirt_blanc");
        if (id.endsWith("tournesol") && !id.startsWith("pantalon")) return List.of("tshirt_jaune", "tshirt_blanc");
        if (id.startsWith("robe") || id.startsWith("crop_top")) return List.of("tshirt_" + c, "tshirt_blanc");
        if (id.equals("jupe_jean")) return List.of("short_jean", "jean_bleu");
        if (id.startsWith("jupe") || id.startsWith("pantalon")) return List.of("chino_" + c, "chino_beige");
        if (id.startsWith("legging")) return List.of("jogging_" + c, "jogging_gris");
        if (id.startsWith("talons") || id.equals("ballerines")) return List.of("chaussures_ville", "mocassins");
        if (id.equals("veste_costume")) return List.of("blazer_marine");
        if (id.startsWith("slip")) return List.of(dark ? "culotte_noire" : "culotte_blanche");
        if (id.startsWith("boxer") || id.startsWith("calecon")) return List.of(dark ? "shorty_noir" : "shorty_blanc");
        if (id.startsWith("maillot_corps")) return List.of(dark ? "brassiere_sport_noire" : "soutien_gorge_blanc");
        if (id.startsWith("culotte")) return List.of(dark ? "slip_noir" : "slip_blanc");
        if (id.startsWith("shorty")) return List.of(dark ? "boxer_noir" : "calecon_blanc");
        return List.of(); // soutien-gorge, brassière : pas de haut obligatoire
    }
}
