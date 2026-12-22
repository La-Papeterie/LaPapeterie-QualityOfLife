package com.minephone.skills.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import static com.minephone.skills.client.HudDraw.*;

/** JEI dessiné avec les formes du HUD, au pixel de l'écran, à la place de ses images. Les noms sont ceux de ses textures. */
public final class JeiSkin {
    private JeiSkin() {}

    /** @return faux si l'image n'est pas une des nôtres : JEI la dessine lui-même */
    public static boolean draw(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h) {
        if (!id.getNamespace().equals("jei")) return false;
        switch (id.getPath()) {
            case "gui_background" -> {
                plate(g, x, y, w, h, 10, 0.98f);
                round(g, x + 1, y + 1, w - 2, 22, 9, 0x1CFFFFFF, 0x00FFFFFF);
            }
            case "ingredient_list_background", "bookmark_list_background" -> plate(g, x, y, w, h, 9, 0.96f);
            case "interactive_ingredient_tooltip_background", "recipe_preview_background" -> InventorySkin.tooltip(g, x + 5, y + 5, w - 10, h - 10);
            case "single_recipe_background" -> {
                round(g, x, y, w, h, 7, 0x24FFFFFF, 0x12FFFFFF);
                round(g, x + 0.7f, y + 0.7f, w - 1.4f, h - 1.4f, 6.4f, 0xFF1A1F2B, 0xFF12161F);
            }
            // une case par objet est dessinée à la place d'un grand fond
            case "ingredient_list_slot_background", "bookmark_list_slot_background", "recipe_catalyst_slot_background", "exclusion_area_shadow" -> {
            }
            case "slot" -> InventorySkin.slot(g, x + 1, y + 1, true);
            case "output_slot" -> chosen(g, x + 2, y + 2, 22, 22, 6);
            case "tab_selected" -> chosen(g, x + 1.5f, y + 1, 21, 21, 6);
            case "tab_unselected" -> plate(g, x + 1.5f, y + 1, 21, 21, 6, 0.92f);
            case "catalyst_tab", "recipe_options_tab" -> plate(g, x, y, w - 2, h, 7, 0.96f);
            case "button_disabled" -> round(g, x + 0.5f, y + 0.5f, w - 1, h - 1, 5, 0x0CFFFFFF);
            case "button_enabled" -> round(g, x + 0.5f, y + 0.5f, w - 1, h - 1, 5, 0x2CFFFFFF, 0x1CFFFFFF);
            case "button_highlight" -> {
                round(g, x, y, w, h, 5.5f, OR_HAUT, OR_BAS);
                round(g, x + 0.9f, y + 0.9f, w - 1.8f, h - 1.8f, 4.6f, 0xFF3A3222, 0xFF241F15);
            }
            case "button_pressed", "button_pressed_highlight" -> round(g, x + 0.5f, y + 0.5f, w - 1, h - 1, 5, 0xB0C08C35, 0xB09A6E25);
            case "search_background" -> {
                round(g, x, y, w, h, 6.5f, 0x40FFFFFF, 0x20FFFFFF);
                round(g, x + 0.7f, y + 0.7f, w - 1.4f, h - 1.4f, 5.8f, 0xFF07090D);
            }
            case "scrollbar_background" -> round(g, x + w / 2f - 3, y, 6, h, 3, 0x1CFFFFFF);
            case "scrollbar_marker" -> round(g, x + w / 2f - 3, y, 6, h, 3, OR_HAUT, OR_BAS);
            case "completion_overlay_background" -> plate(g, x, y, w, h, 5, 1);
            default -> {
                return false;
            }
        }
        RenderSystem.enableDepthTest(); // les formes l'éteignent, JEI s'attend à le trouver allumé
        return true;
    }

    /** Largeur prise à gauche de l'écran par la carte du personnage : les favoris de JEI se mettent plus loin. */
    public static int card(AbstractContainerScreen<?> s, int left) {
        boolean shown = s instanceof InventoryScreen || s instanceof CreativeModeInventoryScreen && CreativeSkin.own;
        int w = shown ? InventorySkin.cardWidth(left) : 0;
        return w > 0 ? w + 4 : 0;
    }

    /** Titre ou numéro de page, dans la police des menus. {@code x} : bord gauche calculé par JEI avec celle de Minecraft. */
    public static void text(GuiGraphics g, Font f, String s, int x, int y) {
        float old = f.width(s), k = Math.min(1, old / Math.max(1, width(s, 1)));
        HudDraw.text(g, s, x + old / 2f, y + (1 - k) * 3.5f, k, BLANC, 0.5f);
    }

    public static void text(GuiGraphics g, Font f, FormattedCharSequence t, int x, int y) {
        StringBuilder s = new StringBuilder();
        t.accept((i, style, c) -> {
            s.appendCodePoint(c);
            return true;
        });
        text(g, f, s.toString(), x, y);
    }
}
