package fr.lapapeterie.qualityoflife.noir;

import java.util.HashMap;
import java.util.Map;
import static java.util.Map.entry;

/** Les packs de shaders ajoutent une lumière minimale sans regarder celle du jeu, et un halo flou autour de tout ce qui brille : on coupe les deux par leurs propres réglages. Iris ignore ceux qu'un pack ne connaît pas. */
public final class ReglagesShaders {
    private static final Map<String, String> NOIR = Map.ofEntries(
            entry("CAVE_LIGHTING", "0"), entry("CAVE_FOG", "false"), entry("BLOOM_ENABLED", "-1"), entry("COLORED_LIGHT_FOG", "false"), // Complementary, Rethinking Voxels
            entry("MINLIGHT_I", "0.00"), entry("BLOOM", "false"), // BSL (et Rethinking Voxels)
            entry("MIN_LIGHT_AMOUNT", "0.0"), entry("BLOOM_STRENGTH", "0.0"), entry("BLOOMY_FOG", "0.0"), // Bliss
            entry("minlight", "0.000"), entry("Bloom", "false")); // Sildur

    private ReglagesShaders() {}

    /** Un réglage choisi par le joueur est gardé. */
    public static Map<String, String> noir(Map<String, String> choisis) {
        Map<String, String> m = new HashMap<>(NOIR);
        m.putAll(choisis);
        return m;
    }
}
