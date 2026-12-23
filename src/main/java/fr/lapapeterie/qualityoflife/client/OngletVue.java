package fr.lapapeterie.qualityoflife.client;

import static com.minephone.skills.client.HudDraw.*;

import fr.lapapeterie.qualityoflife.Onglet;
import fr.lapapeterie.qualityoflife.Onglet.Page;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Catégories de l'onglet Quality of Life, à gauche de l'inventaire créatif, sur deux colonnes. « Meubles » s'ouvre sur les pièces de la maison. */
public final class OngletVue {
    private static final int COTE = 18, PAS = 19, COLONNES = 2;
    private static Page page = Page.TOUT;

    private OngletVue() {}

    /** Pages proposées ; null : retour aux catégories. */
    private static List<Page> pages() {
        List<Page> l = new ArrayList<>();
        boolean maison = page.meuble || page == Page.MEUBLES;
        if (maison) {
            l.add(null);
            l.add(Page.MEUBLES);
        }
        for (Page p : Page.values()) if (p.meuble == maison && !p.image().isEmpty()) l.add(p); // sans image : le mod de la page n'est pas installé
        return l;
    }

    private static int[] place(int i, int left, int top) {
        return new int[]{left - 5 - COLONNES * PAS + i % COLONNES * PAS, top + 1 + i / COLONNES * PAS};
    }

    private static int vise(double mx, double my, int left, int top) {
        for (int i = pages().size() - 1; i >= 0; i--) {
            int[] p = place(i, left, top);
            if (mx >= p[0] && mx < p[0] + PAS && my >= p[1] && my < p[1] + PAS) return i;
        }
        return -1;
    }

    public static boolean dessus(double mx, double my, int left, int top) {
        return vise(mx, my, left, top) >= 0;
    }

    /** Vrai si une catégorie a été cliquée : la liste est alors à refaire. */
    public static boolean clic(double mx, double my, int left, int top) {
        int i = vise(mx, my, left, top);
        if (i < 0) return false;
        Page p = pages().get(i);
        page = p == null ? Page.TOUT : p;
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.1f));
        return true;
    }

    public static void dessine(GuiGraphics g, int left, int top, int mx, int my) {
        List<Page> l = pages();
        int vise = vise(mx, my, left, top), h = (l.size() + COLONNES - 1) / COLONNES * PAS;
        plate(g, left - 8 - COLONNES * PAS, top - 2, COLONNES * PAS + 5, h + 5, 7, 0.96f);
        for (int i = 0; i < l.size(); i++) {
            int[] p = place(i, left, top);
            if (l.get(i) == page) chosen(g, p[0] + 1, p[1] + 1, COTE - 2, COTE - 2, 4.5f);
            else round(g, p[0] + 0.5f, p[1] + 0.5f, COTE - 1, COTE - 1, 4.5f, i == vise ? 0x40FFFFFF : 0x18FFFFFF);
            if (l.get(i) == null) text(g, "‹", p[0] + COTE / 2f, p[1] + 3, 1.6f, 0xFFFFFFFF, 0.5f);
            else g.renderItem(l.get(i).image(), p[0] + 1, p[1] + 1);
        }
    }

    public static void bulle(GuiGraphics g, int left, int top, int mx, int my) {
        int i = vise(mx, my, left, top);
        if (i < 0) return;
        Page p = pages().get(i);
        g.renderTooltip(Minecraft.getInstance().font, Component.literal(p == null ? "Toutes les catégories" : p == Page.MEUBLES && page.meuble ? "Tous les meubles" : p.nom), mx, my);
    }

    public static String titre() {
        return page == Page.TOUT ? "Quality of Life" : page.meuble ? "Meubles · " + page.nom : page.nom;
    }

    public static List<ItemStack> objets() {
        Collection<ItemStack> tous = Onglet.ONGLET.getDisplayItems();
        return tous.stream().filter(s -> Onglet.montre(page, s)).sorted(java.util.Comparator.comparing(s -> Onglet.page(s) != page)).toList(); // les objets empruntés à une autre page en dernier
    }
}
