package com.minephone.skills.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import static com.minephone.skills.client.HudDraw.*;

/** Inventaire créatif au style des menus. Onglets, cases et barre de défilement gardent leur place : seul le dessin change. */
public final class CreativeSkin {
    private CreativeSkin() {}

    /** Onglet de recherche : le titre s'arrête avant le champ. */
    private static boolean search;

    /** @param page image de fond que Minecraft allait dessiner : liste, recherche ou inventaire */
    public static void background(GuiGraphics g, int x, int y, int w, int h, String page, AbstractContainerMenu menu) {
        plate(g, x, y, w, h, 9, 0.98f);
        boolean own = page.endsWith("tab_inventory.png");
        for (Slot s : menu.slots) {
            if (s.x < 0 || s.y < 0 || !s.isActive()) continue; // fabrication et cases de Trinkets, cachées
            InventorySkin.slot(g, x + s.x, y + s.y, s.y > 100);
        }
        if (own) {
            round(g, x + 73, y + 6, 32, 43, 5, 0xFF4A4D58, 0xFF1B1F29);
            round(g, x + 172.5f, y + 111.5f, 17, 17, 4, 0x50E5735F, 0x38E5735F); // jeter
            text(g, "×", x + 181, y + 115.5f, 1.2f, 0xC0FFFFFF, 0.5f);
        } else round(g, x + 176, y + 18, 10, 110, 5, 0x18FFFFFF);
        search = page.endsWith("tab_item_search.png");
        if (search) {
            round(g, x + 78.5f, y + 2.5f, 92, 13, 6.5f, 0x30FFFFFF);
            round(g, x + 79, y + 3, 91, 12, 6, 0xFF07090D);
        }
    }

    /** Onglet : pastille au-dessus ou au-dessous du panneau, dorée quand il est ouvert. */
    public static void tab(GuiGraphics g, int x, int y, int v) {
        boolean top = v < 64, open = v % 64 != 0;
        float ty = y + (top ? 5.5f : 4.5f);
        if (open) chosen(g, x + 1.5f, ty, 23, 22, 6);
        else plate(g, x + 1.5f, ty, 23, 22, 6, 0.9f);
    }

    public static void scroller(GuiGraphics g, int x, int y, boolean on) {
        if (on) round(g, x + 2, y, 8, 15, 4, OR_HAUT, OR_BAS);
        else round(g, x + 2, y, 8, 15, 4, 0x30FFFFFF);
    }

    public static void title(GuiGraphics g, String s, int x, int y) {
        float w = width(s, 1), room = search ? 66 : 160, k = w > room ? Math.max(0.75f, room / w) : 1;
        text(g, s, x, y + (1 - k) * 3.5f, k, BLANC, 0);
    }
}
