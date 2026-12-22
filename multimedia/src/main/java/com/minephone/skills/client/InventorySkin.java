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

/** Inventaire du joueur au style du HUD. Les cases gardent leur place (Trinkets, JEI… s'y accrochent). */
public final class InventorySkin {
    private InventorySkin() {}

    private static final int GAP = 4;

    /** Largeur de la fiche du personnage à gauche de l'inventaire, 0 s'il n'y a pas la place. */
    public static int cardWidth(int left) {
        int w = Math.min(112, left - GAP - 4);
        return w < 56 ? 0 : w;
    }

    public static boolean onCard(double mx, double my, int left, int top) {
        int w = cardWidth(left);
        return w > 0 && mx >= left - GAP - w && mx < left && my >= top && my < top + 166;
    }

    /** Petit panneau opaque (saisie du chat, effets de potion). */
    public static void bar(GuiGraphics g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, 5);
    }

    static void panel(GuiGraphics g, float x, float y, float w, float h, float r) {
        plate(g, x, y, w, h, r, 0.98f);
    }

    public static void background(GuiGraphics g, int x, int y, AbstractContainerMenu menu, boolean card) {
        panel(g, x, y, 176, 166, 8);
        for (int i = 0; i < Math.min(46, menu.slots.size()); i++) { // au-delà : cases ajoutées par d'autres mods
            Slot s = menu.slots.get(i);
            boolean bar = i >= 36 && i < 45;
            if (i == 0) chosen(g, x + s.x - 3, y + s.y - 3, 22, 22, 6);
            else slot(g, x + s.x, y + s.y, bar);
        }
        // flèche de fabrication
        round(g, x + 136, y + 35.2f, 9, 1.6f, 0.8f, SOFT);
        arrow(g, x + 143.5f, y + 36, 3, SOFT);
        text(g, "Fabrication", x + 98, y + 6, 1, BLANC, 0);
        if (card) stats(g, x + 27, y + 8);
        else round(g, x + 26, y + 8, 49, 70, 5, 0xFF2A2F3B, 0xFF151922);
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

    /** À la place du petit aperçu : vie, armure, faim, soif. */
    private static void stats(GuiGraphics g, float x, float y) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        stat(g, x, y, HEART, ROUGE, Mth.ceil(p.getHealth()) + "/" + Mth.ceil(p.getMaxHealth()), p.getHealth() / p.getMaxHealth());
        stat(g, x, y + 17, SHIELD, 0xFFAEBBCB, String.valueOf(p.getArmorValue()), p.getArmorValue() / 20f);
        stat(g, x, y + 34, FOOD, 0xFFEFA04B, p.getFoodData().getFoodLevel() * 5 + " %", p.getFoodData().getFoodLevel() / 20f);
        stat(g, x, y + 51, DROP, 0xFF62B4F0, Math.round(ClientSkills.thirst) + " %", ClientSkills.thirst / 100f);
    }

    private static void stat(GuiGraphics g, float x, float y, int icon, int color, String value, float v) {
        disc(g, x + 7, y + 8, 7, alpha(color, 0.2f));
        icon(g, icon, x + 7, y + 8, 8.5f, mix(color, WHITE, 0.3f));
        text(g, value, x + 17, y + 1, 1, WHITE, 0);
        round(g, x + 17, y + 11.5f, 30, 2.5f, 1.25f, TRACK);
        if (v > 0.01f) round(g, x + 17, y + 11.5f, Math.max(2.5f, 30 * Mth.clamp(v, 0, 1)), 2.5f, 1.25f, color);
    }

    /** Fiche à gauche de l'inventaire. */
    public static void card(GuiGraphics g, int left, int top, float mx, float my) {
        int w = cardWidth(left);
        character(g, left - GAP - w, top, w, 166, mx, my);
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
