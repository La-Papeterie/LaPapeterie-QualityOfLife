package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;

/** Pour l'aperçu : les réponses du jeu, inventées. */
public final class Jeu {
    public record Image(Object tex, int w, int h) {}
    static GuiGraphics g;

    public static UUID moi() { return new UUID(0, 0); }
    public static String pseudo() { return "Bready"; }
    public static String heure() { return "14:05"; }
    public static String jour() { return "22/03/2010"; }
    public static String jourEntier() { return "Lundi 22 Mars 2010"; }
    public static String heure(long ts) { return "14:05"; }
    public static String date(long ts) { return "22/03/2010"; }
    public static String dateHeure(long ts) { return "22/03 14:05"; }
    public static void copie(String s) {}
    private static Image lis(String f) {
        try {
            java.awt.image.BufferedImage i = javax.imageio.ImageIO.read(new java.io.File(f));
            return new Image(i, i.getWidth(), i.getHeight());
        } catch (Exception e) { return null; }
    }
    private static final Image[] FONDS = new Image[5];
    public static Image fond(int i) {
        if (FONDS[i] == null) FONDS[i] = lis("multimedia/src/main/resources/assets/multimedia/textures/gui/wall/pc" + i + ".png");
        return FONDS[i];
    }
    public static Image photo(long pid) { return pid <= 0 ? null : fond((int) (pid % 5)); }
    public static void joue(long pid) {}
    public static void visage(Toile t, UUID id, float x, float y, float s) { t.rond(x, y, s, s, s * .1f, 0xFFE2B48F); t.rect(x, y, s, s * .3f, 0xFF4A2F1D); t.rect(x + s * .2f, y + s * .45f, s * .15f, s * .12f, 0xFF2B3A67); t.rect(x + s * .65f, y + s * .45f, s * .15f, s * .12f, 0xFF2B3A67); }
    public static void appli(Toile t, String id, float x, float y, float s) { t.rond(x, y, s, s, s * .24f, 0xFF7A8AA5, 0xFF4F5E78); }
    public static void objet(Toile t, String id, float x, float y, float s) { t.rond(x, y, s, s, s * .2f, 0xFF9A7B4F); }
    public static List<String> commandes() { return List.of("effect", "gamemode", "give", "kill", "say", "summon", "time", "tp", "weather", "xp"); }
    public static List<String> usages(String c) { return List.of("<targets> <item> [<count>]", "<targets>"); }
}
