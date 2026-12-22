package com.minephone.skills.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;

import static com.minephone.skills.client.HudDraw.*;

/**
 * Inventaire créatif, en trois cartes : objets, barre du bas, catégories. La liste des objets reste à sa place d'origine
 * (9, 18, pas de 18) : Immersive Vehicles et les meubles posent leurs filtres à sa gauche, MTR France ses bandeaux dessus.
 */
public final class CreativeSkin {
    private CreativeSkin() {}

    public static final int WIDTH = 247, HEIGHT = 150;
    private static final int MAIN = 195, LIST = 114, TABS = MAIN + 4, CHIP = 18;

    // ------------------------------------------------------------------ place des onglets et des cases

    /** Colonne et rangée de la pastille : 10 catégories sur 2 colonnes, puis barres, recherche, opérateur, inventaire. */
    public static int tabX(CreativeModeTab t) {
        return TABS + 6 + cell(t) % 2 * CHIP;
    }

    public static int tabY(CreativeModeTab t) {
        int c = cell(t);
        return 5 + c / 2 * CHIP + (c >= 10 ? 4 : 0);
    }

    private static int cell(CreativeModeTab t) {
        int row = t.row() == CreativeModeTab.Row.TOP ? 0 : 1, col = t.column();
        return col < 5 ? row * 5 + col : 10 + row * 2 + col - 5;
    }

    public static boolean onTab(CreativeModeTab t, double x, double y) {
        return x >= tabX(t) && x < tabX(t) + CHIP && y >= tabY(t) && y < tabY(t) + CHIP;
    }

    /** Boutons de page des catégories (Fabric), centrés sous les pastilles. */
    public static int pageX(int i) {
        return TABS + 11 + i * 15;
    }

    public static final int PAGE_Y = 136;

    /** @param own onglet « inventaire » : tenue et sac au lieu de la liste d'objets */
    public static void layout(AbstractContainerMenu menu, boolean own) {
        int n = menu.slots.size();
        if (!own) {
            for (int i = 45; i < Math.min(54, n); i++) InventorySkin.at(menu.slots.get(i), 9 + (i - 45) * 18, 125);
            return;
        }
        int gear = 0;
        for (int i = 0; i < n; i++) {
            Slot s = menu.slots.get(i);
            if (i < 5) continue; // fabrication : cachée par Minecraft
            if (i == n - 1) InventorySkin.at(s, 173, 125); // jeter
            else if (i >= 9 && i < 36) InventorySkin.at(s, 9 + i % 9 * 18, 58 + (i / 9 - 1) * 18);
            else if (i >= 36 && i < 45) InventorySkin.at(s, 9 + (i - 36) * 18, 125);
            else {
                InventorySkin.at(s, gear < 18 ? 9 + gear % 9 * 18 : -2000, 14 + gear / 9 * 18);
                gear++;
            }
        }
    }

    // ------------------------------------------------------------------ dessin

    private static boolean search;
    static boolean own;

    /** @param page image de fond que Minecraft allait dessiner : liste, recherche ou inventaire */
    public static void background(GuiGraphics g, int x, int y, String page, AbstractContainerMenu menu) {
        own = page.endsWith("tab_inventory.png");
        search = page.endsWith("tab_item_search.png");
        plate(g, x, y, MAIN, LIST, 9, 0.98f);
        plate(g, x, y + LIST + 4, MAIN, HEIGHT - LIST - 4, 9, 0.98f);
        plate(g, x + TABS, y, WIDTH - TABS, HEIGHT, 9, 0.98f);
        round(g, x + TABS + 8, y + 96.5f, WIDTH - TABS - 16, 0.8f, 0.4f, 0x20FFFFFF);
        for (Slot s : menu.slots) if (s.x >= 0 && s.y >= 0) InventorySkin.slot(g, x + s.x, y + s.y, s.y > LIST);
        if (own) {
            text(g, "Tenue", x + 9, y + 5, 0.75f, GRIS, 0);
            text(g, "Sac", x + 9, y + 49.5f, 0.75f, GRIS, 0);
            round(g, x + 172.5f, y + 124.5f, 17, 17, 4, 0x50E5735F, 0x38E5735F);
            text(g, "×", x + 181, y + 128.5f, 1.2f, 0xC0FFFFFF, 0.5f);
        } else round(g, x + 178, y + 18, 7, 90, 3.5f, 0x18FFFFFF);
        if (search) {
            round(g, x + 78.5f, y + 2.5f, 92, 13, 6.5f, 0x30FFFFFF);
            round(g, x + 79, y + 3, 91, 12, 6, 0xFF07090D);
        }
    }

    /** Pastille d'une catégorie, dorée quand elle est ouverte. */
    public static void tab(GuiGraphics g, float x, float y, boolean open) {
        if (open) chosen(g, x + 0.5f, y + 0.5f, CHIP - 1, CHIP - 1, 5);
        else round(g, x + 0.5f, y + 0.5f, CHIP - 1, CHIP - 1, 5, 0x18FFFFFF, 0x10FFFFFF);
    }

    /** Course du curseur de défilement : 90 px de haut, curseur de 18. */
    public static float scroll(double my, int top) {
        return net.minecraft.util.Mth.clamp((float) (my - top - 18 - 9) / 72, 0, 1);
    }

    public static boolean onScroll(double mx, double my, int left, int top) {
        return mx >= left + 175 && mx < left + 190 && my >= top + 18 && my < top + 108;
    }

    public static void scroller(GuiGraphics g, int left, int top, float at, boolean on) {
        float y = top + 18 + 72 * at;
        if (on) round(g, left + 178, y, 7, 18, 3.5f, OR_HAUT, OR_BAS);
        else round(g, left + 178, y, 7, 18, 3.5f, 0x30FFFFFF);
    }

    public static void title(GuiGraphics g, String s, int x, int y) {
        if (own) return;
        float w = width(s, 1), room = search ? 66 : 172, k = w > room ? Math.max(0.75f, room / w) : 1;
        text(g, s, x, y + (1 - k) * 3.5f, k, BLANC, 0);
    }
}
