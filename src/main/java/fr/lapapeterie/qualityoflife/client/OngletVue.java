package fr.lapapeterie.qualityoflife.client;

import static com.minephone.skills.client.HudDraw.*;

import fr.lapapeterie.qualityoflife.Onglet;
import fr.lapapeterie.qualityoflife.Onglet.Page;
import fr.lapapeterie.vehicules.mts.Garage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Catégories de l'onglet Quality of Life, à gauche de l'inventaire créatif, sur deux colonnes. « Meubles » s'ouvre sur les pièces de la maison, « Véhicules » sur une liste de marques et de genres. */
public final class OngletVue {
    private static final int COTE = 18, PAS = 19, COLONNES = 2;
    private static Page page = Page.TOUT;

    private OngletVue() {}

    // ------------------------------------------------------------------ rayons des véhicules

    private static final int LARGE = 104, LIGNE = 14, HAUT = 134;
    /** Une ligne : un titre de groupe ({@code rayon} et {@code action} nuls), une commande ou un rayon. */
    private record Ligne(String texte, Garage.Rayon rayon, List<ItemStack> objets, Page va) {}
    private static Garage.Rayon rayon;
    private static int defile;
    private static Collection<ItemStack> source;
    private static Map<Garage.Rayon, List<ItemStack>> rayons = Map.of();

    private static List<Ligne> lignes() {
        if (source != Onglet.ONGLET.getDisplayItems() || rayons.isEmpty()) {
            source = Onglet.ONGLET.getDisplayItems();
            rayons = Garage.range(source.stream().filter(s -> Onglet.page(s) == Page.VEHICULES).toList());
        }
        List<Ligne> l = new ArrayList<>();
        l.add(new Ligne("‹  Retour", null, null, Page.TOUT));
        l.add(new Ligne("Tous les véhicules", null, null, Page.VEHICULES));
        String titre = "";
        for (var e : rayons.entrySet()) {
            if (!e.getKey().titre().equals(titre)) l.add(new Ligne(titre = e.getKey().titre(), null, null, null));
            l.add(new Ligne(e.getKey().nom(), e.getKey(), e.getValue(), null));
        }
        return l;
    }

    private static boolean surListe(double mx, double my, int left, int top) {
        return page == Page.VEHICULES && mx >= left - 8 - LARGE && mx < left - 3 && my >= top && my < top + HAUT;
    }

    private static int ligne(double my, int top) {
        return (int) ((my - top + defile) / LIGNE);
    }

    /** Vrai si la molette a servi à la liste. */
    public static boolean roule(double mx, double my, double d, int left, int top) {
        if (!surListe(mx, my, left, top)) return false;
        defile = Math.max(0, Math.min(lignes().size() * LIGNE - HAUT, defile - (int) (d * LIGNE * 2)));
        return true;
    }

    private static void liste(GuiGraphics g, int left, int top, int mx, int my) {
        int x = left - 6 - LARGE;
        plate(g, x - 2, top - 2, LARGE + 1, HAUT + 4, 7, 0.96f);
        List<Ligne> l = lignes();
        int vise = surListe(mx, my, left, top) ? ligne(my, top) : -1;
        g.enableScissor(x, top, x + LARGE, top + HAUT);
        for (int i = Math.max(0, defile / LIGNE); i < l.size() && i * LIGNE - defile < HAUT; i++) {
            Ligne q = l.get(i);
            int y = top + i * LIGNE - defile;
            if (q.rayon == null && q.va == null) {
                text(g, q.texte.toUpperCase(java.util.Locale.FRENCH), x + 4, y + 5, 0.6f, OR, 0);
                continue;
            }
            boolean ici = q.rayon != null ? q.rayon.equals(rayon) : q.va == Page.VEHICULES && rayon == null;
            if (ici) chosen(g, x + 1, y + 1, LARGE - 8, LIGNE - 2, 4);
            else if (i == vise) round(g, x + 1, y + 1, LARGE - 8, LIGNE - 2, 4, 0x30FFFFFF);
            int c = ici ? ENCRE : BLANC;
            if (q.objets != null) {
                g.pose().pushPose();
                g.pose().translate(x + 3, y + 1.5f, 0);
                g.pose().scale(0.69f, 0.69f, 0.69f);
                g.renderItem(q.objets.get(0), 0, 0);
                g.pose().popPose();
                text(g, "" + q.objets.size(), x + LARGE - 11, y + 4.5f, 0.6f, ici ? ENCRE : GRIS, 1);
            }
            text(g, q.texte, x + (q.objets == null ? 5 : 17), y + 3.5f, 0.8f, c, 0);
        }
        g.disableScissor();
        int total = l.size() * LIGNE, h = Math.max(12, HAUT * HAUT / total);
        round(g, x + LARGE - 5, top + (float) (HAUT - h) * defile / Math.max(1, total - HAUT), 2.5f, h, 1.2f, 0x70FFFFFF);
    }

    private static void bruit() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.1f));
    }

    // ------------------------------------------------------------------ catégories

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
        return page == Page.VEHICULES ? surListe(mx, my, left, top) : vise(mx, my, left, top) >= 0;
    }

    /** Vrai si une catégorie a été cliquée : la liste est alors à refaire. */
    public static boolean clic(double mx, double my, int left, int top) {
        if (page == Page.VEHICULES) {
            if (!surListe(mx, my, left, top)) return false;
            List<Ligne> l = lignes();
            int i = ligne(my, top);
            if (i >= l.size() || l.get(i).rayon == null && l.get(i).va == null) return true;
            rayon = l.get(i).rayon;
            if (l.get(i).va != null) page = l.get(i).va;
            bruit();
            return true;
        }
        int i = vise(mx, my, left, top);
        if (i < 0) return false;
        Page p = pages().get(i);
        page = p == null ? Page.TOUT : p;
        rayon = null;
        defile = 0;
        bruit();
        return true;
    }

    public static void dessine(GuiGraphics g, int left, int top, int mx, int my) {
        if (page == Page.VEHICULES) {
            liste(g, left, top, mx, my);
            return;
        }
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
        int i = page == Page.VEHICULES ? -1 : vise(mx, my, left, top);
        if (i < 0) return;
        Page p = pages().get(i);
        g.renderTooltip(Minecraft.getInstance().font, Component.literal(p == null ? "Toutes les catégories" : p == Page.MEUBLES && page.meuble ? "Tous les meubles" : p.nom), mx, my);
    }

    public static String titre() {
        return page == Page.TOUT ? "Quality of Life" : page.meuble ? "Meubles · " + page.nom : page == Page.VEHICULES && rayon != null ? rayon.nom() : page.nom;
    }

    public static List<ItemStack> objets() {
        if (page == Page.VEHICULES) {
            lignes();
            return rayon != null ? rayons.getOrDefault(rayon, List.of()) : rayons.values().stream().flatMap(List::stream).toList();
        }
        Collection<ItemStack> tous = Onglet.ONGLET.getDisplayItems();
        return tous.stream().filter(s -> Onglet.montre(page, s)).sorted(java.util.Comparator.comparing(s -> Onglet.page(s) != page)).toList(); // les objets empruntés à une autre page en dernier
    }
}
