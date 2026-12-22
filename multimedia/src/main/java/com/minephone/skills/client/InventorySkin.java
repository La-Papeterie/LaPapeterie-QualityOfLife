package com.minephone.skills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import static com.minephone.skills.client.HudDraw.*;
import static com.minephone.skills.client.SkillHud.*;

/**
 * Inventaire du joueur, en trois cartes : personnage, tenue, sac. Les cases sont déplacées ici, à l'écran seulement :
 * leur ordre et leurs numéros ne changent pas, le serveur ne voit aucune différence.
 */
public final class InventorySkin {
    private InventorySkin() {}

    /** Cartes « tenue » et « sac » côte à côte ; le personnage est à gauche, en dehors, quand il y a la place. */
    public static final int WIDTH = 289, HEIGHT = 156;
    private static final int GAP = 4, GEAR = 101, BAG = GEAR + GAP;
    /** Colonnes que JEI doit garder à droite de l'inventaire. */
    private static final int JEI = 112;
    private static final String[] ROWS = {"Tête", "Torse", "Jambes", "Pieds", "Mains"};

    /** Bord gauche : centré avec la carte du personnage, sans prendre la place de JEI. */
    public static int left(int screen, int width) {
        return Math.max(4, Math.min((screen - width + 100) / 2, screen - width - JEI));
    }

    /** Largeur de la carte du personnage, 0 s'il n'y a pas la place. */
    public static int cardWidth(int left) {
        int w = Math.min(96, left - GAP - 4);
        return w < 56 ? 0 : w;
    }

    public static boolean onCard(double mx, double my, int left, int top, int h) {
        int w = cardWidth(left);
        return w > 0 && mx >= left - GAP - w && mx < left && my >= top && my < top + h;
    }

    // ------------------------------------------------------------------ place des cases

    /** Rangée d'une case d'équipement (0 tête … 4 mains), -1 pour les autres. */
    static int row(Slot s, int i) {
        String group = Trinket.group(s);
        if (group != null) return switch (group) {
            case "head" -> 0;
            case "chest" -> 1;
            case "legs" -> 2;
            case "feet" -> 3;
            default -> 4;
        };
        return i >= 5 && i < 9 ? i - 5 : i == 45 ? 4 : -1;
    }

    public static void layout(AbstractContainerMenu menu) {
        int[] used = {1, 1, 1, 1, 1}; // la première colonne est à l'armure et à la main gauche
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (i == 0) at(s, 265, 26);
            else if (i < 5) at(s, 213 + (i - 1) % 2 * 19, 15 + (i - 1) / 2 * 19);
            else if (i >= 9 && i < 36) at(s, BAG + 8 + i % 9 * 19, 67 + (i / 9 - 1) * 19);
            else if (i >= 36 && i < 45) at(s, BAG + 8 + (i - 36) * 19, 132);
            else {
                int r = row(s, i);
                if (r < 0) continue;
                int c = i < 46 ? 0 : used[r]++;
                for (int k = 1; c > 3 && k < 5; k++) { // rangée pleine : première place libre plus bas
                    int o = (r + k) % 5;
                    if (used[o] <= 3) {
                        r = o;
                        c = used[o]++;
                    }
                }
                at(s, 8 + c * 23, 15 + r * 29);
            }
        }
        back(menu);
    }

    /** Le Traveler's Backpack dessine le sac porté à une place fixe (77, 44) : la case « dos » y va. */
    private static void back(AbstractContainerMenu menu) {
        Slot back = null, there = null;
        for (int i = 46; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (Trinket.is(s, "chest", "back")) back = s;
            if (s.x == 77 && s.y == 44) there = s;
        }
        if (back == null || back == there) return;
        if (there != null) at(there, back.x, back.y);
        at(back, 77, 44);
    }

    static void at(Slot s, int x, int y) {
        s.x = x;
        s.y = y;
    }

    // ------------------------------------------------------------------ dessin

    /** Petit panneau opaque (saisie du chat, effets de potion). */
    public static void bar(GuiGraphics g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, 5);
    }

    static void panel(GuiGraphics g, float x, float y, float w, float h, float r) {
        plate(g, x, y, w, h, r, 0.98f);
    }

    public static void background(GuiGraphics g, int x, int y, AbstractContainerMenu menu) {
        panel(g, x, y, GEAR, HEIGHT, 9);
        panel(g, x + BAG, y, WIDTH - BAG, HEIGHT, 9);
        for (int r = 0; r < 5; r++) text(g, ROWS[r], x + 8, y + 6 + r * 29, 0.75f, GRIS, 0);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (i == 0) chosen(g, x + s.x - 3, y + s.y - 3, 22, 22, 6);
            else slot(g, x + s.x, y + s.y, i >= 36 && i < 45);
        }

        float bx = x + BAG + 8;
        text(g, "Santé", bx, y + 5, 0.75f, GRIS, 0);
        vitals(g, bx + 11, y + 26);
        text(g, "Fabrication", x + 213, y + 5, 0.75f, GRIS, 0);
        round(g, x + 252, y + 33.7f, 5, 1.6f, 0.8f, SOFT);
        arrow(g, x + 256, y + 34.5f, 3, SOFT);

        round(g, bx, y + 53, WIDTH - BAG - 16, 0.8f, 0.4f, 0x20FFFFFF);
        text(g, "Sac", bx, y + 57, 0.75f, GRIS, 0);
        int free = 0;
        for (int i = 9; i < 45; i++) if (!menu.slots.get(i).hasItem()) free++;
        text(g, free == 0 ? "Plein" : free + (free > 1 ? " cases libres" : " case libre"), x + WIDTH - 8, y + 57, 0.75f, free == 0 ? ROUGE : GRIS, 1);
        int held = Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getInventory().selected;
        for (int i = 0; i < 9; i++) text(g, String.valueOf(i + 1), bx + 8 + i * 19, y + 124.5f, 0.65f, i == held ? OR : 0x80A9AEBB, 0.5f);
    }

    /** Case d'inventaire ; celles de la barre du bas sont plus claires. */
    static void slot(GuiGraphics g, float x, float y, boolean bar) {
        round(g, x - 0.5f, y - 0.5f, 17, 17, 4, bar ? 0x30FFFFFF : 0x18FFFFFF, bar ? 0x24FFFFFF : 0x12FFFFFF);
    }

    /** Fond d'une infobulle (x, y, w, h : place du texte). */
    public static void tooltip(GuiGraphics g, int x, int y, int w, int h) {
        round(g, x - 5.7f, y - 5.7f, w + 11.4f, h + 11.4f, 6.2f, 0x90E3AE4F, 0x30E3AE4F);
        round(g, x - 5, y - 5, w + 10, h + 10, 5.5f, 0xFA141924, 0xFA0A0D14);
    }

    /** Case survolée. */
    public static void highlight(GuiGraphics g, int x, int y) {
        round(g, x - 0.5f, y - 0.5f, 17, 17, 4, 0x70EDBB60, 0x50DDA443);
    }

    /** Vie, armure, faim, soif : les jauges rondes du HUD, avec leur valeur. */
    private static void vitals(GuiGraphics g, float x, float y) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        vital(g, x, y, HEART, ROUGE, String.valueOf(Mth.ceil(p.getHealth())), p.getHealth() / p.getMaxHealth());
        vital(g, x + 24, y, SHIELD, 0xFFAEBBCB, String.valueOf(p.getArmorValue()), p.getArmorValue() / 20f);
        vital(g, x + 48, y, FOOD, 0xFFEFA04B, p.getFoodData().getFoodLevel() * 5 + "%", p.getFoodData().getFoodLevel() / 20f);
        vital(g, x + 72, y, DROP, 0xFF62B4F0, Math.round(ClientSkills.thirst) + "%", ClientSkills.thirst / 100f);
    }

    private static void vital(GuiGraphics g, float cx, float cy, int icon, int color, String value, float v) {
        disc(g, cx, cy, 10.6f, 0xFF090C12);
        ring(g, cx, cy, 9.2f, 1.9f, 1, TRACK);
        ring(g, cx, cy, 9.2f, 1.9f, v, color);
        icon(g, icon, cx, cy, 9, mix(color, BLANC, 0.5f));
        text(g, value, cx, cy + 13.5f, 0.75f, BLANC, 0.5f);
    }

    /** Personnage à gauche de l'inventaire. */
    public static void card(GuiGraphics g, int left, int top, int h, float mx, float my) {
        int w = cardWidth(left);
        if (w > 0) character(g, left - GAP - w, top, w, h, mx, my);
    }

    /** Grand personnage sur fond éclairé, avec son nom et son niveau ; il suit la souris du regard. */
    static void character(GuiGraphics g, float x, float y, float w, float h, float mx, float my) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        panel(g, x, y, w, h, 8);
        float cx = x + w / 2, feet = y + h - 28, s = Math.min((h - 58) / 1.95f, (w - 10) / 1.2f);
        round(g, x + 4, y + 20, w - 8, h - 42, 7, 0xFF4A4D58, 0xFF1B1F29);
        glow(g, cx, feet - s * 1.05f, w * 0.48f, s * 1.05f, 0x90F2DDB8); // lumière derrière : un skin sombre se détache aussi
        glow(g, cx, feet, s * 0.6f, s * 0.13f, 0xB0000000);
        String name = p.getGameProfile().getName();
        text(g, name, cx, y + 6, Math.min(1.2f, (w - 10) / Math.max(1, width(name, 1))), WHITE, 0.5f);

        float k = HudDraw.zoom;
        g.flush();
        g.enableScissor(Math.round((x + 4) * k), Math.round((y + 20) * k), Math.round((x + w - 4) * k), Math.round((y + h - 22) * k));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, Math.round(cx), Math.round(feet), Math.round(s), (cx - mx) * 0.6f, (feet - s * 1.62f - my) * 0.6f, p);
        g.disableScissor();

        String lv = "Niveau " + p.experienceLevel;
        round(g, x + 6, y + h - 17, w - 12, 12, 6, TRACK);
        fill(g, x + 6, y + h - 17, w - 12, 12, p.experienceProgress, OR_HAUT, OR_BAS);
        text(g, lv, cx, y + h - 14.4f, 0.95f, p.experienceProgress > 0.62f ? ENCRE : BLANC, 0.5f);
    }
}
