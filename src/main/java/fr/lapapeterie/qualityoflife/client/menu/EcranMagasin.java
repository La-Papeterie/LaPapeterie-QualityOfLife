package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.mobilier.client.AtelierVue;
import fr.lapapeterie.mobilier.client.MobilierClient;
import fr.lapapeterie.qualityoflife.client.menu.Magasin.Allee;
import fr.lapapeterie.qualityoflife.client.menu.Magasin.Produit;
import fr.lapapeterie.qualityoflife.client.menu.Magasin.Rayon;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

/**
 * « Quality », un grand magasin dans un livre ouvert, comme le catalogue des meubles : rayons sur la tranche, allées à gauche.
 * En créatif on s'y sert. En survie on n'y prend rien : un clic montre la recette, et la pose à l'établi, qui se voit à côté du livre.
 */
public final class EcranMagasin extends Screen {
    private static final int PAPIER = 0xFFF7F4EC, ENCRE = 0xFF1C2230, SOURD = 0xFF6C7280, BLEU = 0xFF1F4E79, SOLEIL = 0xFFF0B429, CASE = 0xFFEBE6DA;
    private static final float DUREE = .32f, MARGE = 24, CH = 110, TITRE = 40, HAUT = 58, BARRE = 66, CI = 52, ALLEES = 236, SIGNETS = 190;
    /** Cases d'inventaire de Minecraft : armure, sac, barre, main gauche. */
    private static final int ARMURE = 5, SAC = 9, BARRE0 = 36, GAUCHE = 45;

    /** Libre-service ; sac de survie avec sa petite grille ; à l'établi ; simple lecture par-dessus un autre écran. */
    private enum Mode { CREATIF, SURVIE, ETABLI, LIRE }

    public static final KeyMapping RECETTE = new KeyMapping("key.lapapeterie_qualityoflife.recette", GLFW.GLFW_KEY_R, "key.categories.inventory"),
            USAGE = new KeyMapping("key.lapapeterie_qualityoflife.usage", GLFW.GLFW_KEY_U, "key.categories.inventory");

    /** Une erreur chez nous : le créatif de Minecraft reprend la main jusqu'au prochain démarrage. */
    private static boolean casse;
    /** L'onglet « inventaire » d'origine est ouvert depuis chez nous (équipement, vêtements). */
    private static boolean equipement;
    /** Rang, dans tout le magasin, du premier objet de la page ouverte : on la retrouve, même si les pages n'ont pas la même taille. */
    private static int repere = -1;
    private static boolean sac;
    /** En survie, E ouvre ce qu'on a regardé en dernier : le livre, ou l'inventaire d'origine. */
    private static boolean livreEnSurvie = true;

    /** Ce qui est posé sur une page : un titre d'allée ou une rangée d'objets. */
    private record Ligne(String titre, List<Produit> objets) {}

    /** Page de produits ({@code lignes}), ou {@code genre} 0 : couverture, 1 : sommaire, 3 : page de fin d'un rayon. */
    private record Page(int genre, int rayon, List<Ligne> lignes, List<Integer> allees) {}

    /** Case à l'écran : un objet du magasin, une case d'inventaire, ou rien du tout (fond du sac). {@code vu} : ingrédient à mettre là. */
    private record Zone(float x, float y, float w, float h, Produit produit, int slot, ItemStack vu) {
        Zone(float x, float y, float w, float h, Produit produit, int slot) {
            this(x, y, w, h, produit, slot, ItemStack.EMPTY);
        }
    }

    private final Mode mode;
    /** Établi ouvert sur le serveur, ou null. */
    private final AbstractContainerMenu menu;
    /** Écran à retrouver en sortant de la lecture. */
    private final Screen parent;
    private boolean scene;

    private final Magasin magasin;
    private final Feuille feuille = new Feuille();
    /** Pages du magasin, et celles de la recherche en cours. */
    private List<Page> livre = List.of(), pages = List.of();
    private int[] debut = {};
    private int[][] debutAllee = {};
    private float mesure;
    private int vue, vers = -1, avantRecherche;
    private float tourne;
    private long image;
    private Ui ui;
    private Toile t;
    private final List<Zone> zones = new ArrayList<>();
    private final Ui.Defile liste = new Ui.Defile();
    private int listeDe = -1;
    private String cherche = "";
    private boolean ecrit;
    private ItemStack tenu = ItemStack.EMPTY;
    /** L'objet tenu vient de l'inventaire : il y retourne si on ferme l'écran. */
    private boolean aRendre;
    private float lx, ly, pw, ph, cw;
    private int col;

    // recette choisie
    private ItemStack choisi = ItemStack.EMPTY;
    private List<Recettes.Fiche> fiches = List.of();
    private int fiche;
    private boolean usages;
    private final java.util.ArrayDeque<ItemStack> chemin = new java.util.ArrayDeque<>();
    /** Quantité à mettre sur la liste de courses ; {@code compte} : on la tape au clavier. */
    private int combien = 1;
    private boolean compte;
    private int pageListe;
    private final List<Object[]> icones = new ArrayList<>();
    /** « Fabriquer » attend que le serveur ait posé la recette. */
    private int attend;
    // glisser un objet sur plusieurs cases
    private final java.util.LinkedHashSet<Integer> glisse = new java.util.LinkedHashSet<>();
    private int glisseBouton = -1, dernierSlot = -1;
    private long dernierClic;

    private EcranMagasin(Mode mode, AbstractContainerMenu menu, Screen parent) {
        super(Component.literal("Quality"));
        this.mode = mode;
        this.menu = menu;
        this.parent = parent;
        if (mode != Mode.CREATIF) { // l'écran créatif de Minecraft l'a déjà fait
            Minecraft mc = Minecraft.getInstance();
            CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get() && mc.player.canUseGameMasterBlocks(), mc.level.registryAccess());
        }
        magasin = new Magasin();
    }

    /** Une seule page, à droite : l'établi se voit à gauche. */
    private int parVue() {
        return mode == Mode.ETABLI ? 1 : 2;
    }

    private int vues() {
        return (pages.size() + parVue() - 1) / parVue();
    }

    /** Notre écran à la place du créatif d'origine, sauf pour l'équipement. */
    static Screen pour(Screen origine) {
        Minecraft mc = Minecraft.getInstance();
        if (casse || equipement || mc.player == null) return origine;
        try {
            if (origine instanceof CraftingScreen c) {
                EcranMagasin e = new EcranMagasin(Mode.ETABLI, c.getMenu(), null);
                e.scene = AtelierVue.ouvre();
                return e;
            }
            if (origine instanceof InventoryScreen) return livreEnSurvie && !mc.gameMode.hasInfiniteItems() ? new EcranMagasin(Mode.SURVIE, null, null) : origine;
            Screen s = new EcranMagasin(Mode.CREATIF, null, null);
            mc.player.containerMenu = mc.player.inventoryMenu; // le constructeur de l'écran d'origine vient d'y mettre le sien
            return s;
        } catch (RuntimeException | LinkageError e) {
            casse = true;
            LogUtils.getLogger().error("Magasin", e);
            return origine;
        }
    }

    /** Touches « recette » et « utilisations » sur l'objet pointé dans un coffre, un four… */
    static boolean recette(AbstractContainerScreen<?> e, int code, int scan) {
        boolean r = RECETTE.matches(code, scan), u = USAGE.matches(code, scan);
        if (casse || !r && !u || e.hoveredSlot == null || !e.hoveredSlot.hasItem() || e.getFocused() instanceof EditBox b && b.canConsumeInput()) return false;
        lire(e, e.hoveredSlot.getItem(), u);
        return true;
    }

    /** Le livre, ouvert sur un article de la liste de courses. */
    static void surArticle(ItemStack s) {
        livreEnSurvie = true;
        EcranMagasin e = new EcranMagasin(Mode.SURVIE, null, null);
        Minecraft.getInstance().setScreen(e);
        e.choisit(s, false);
    }

    private static void lire(Screen parent, ItemStack s, boolean usages) {
        EcranMagasin e = new EcranMagasin(Mode.LIRE, null, parent);
        e.choisit(s, usages);
        Minecraft.getInstance().setScreen(e);
    }

    /** Vrai pendant que l'inventaire d'origine sert d'écran d'équipement : ses onglets sont cachés. */
    public static boolean equipement() {
        return equipement && !casse;
    }

    /** Écran d'origine sur l'onglet « inventaire » : armure, bijoux, vêtements. */
    private void ouvreEquipement() {
        if (mode == Mode.SURVIE) {
            livreEnSurvie = false;
            minecraft.setScreen(new InventoryScreen(minecraft.player));
            return;
        }
        equipement = true;
        CreativeModeInventoryScreen.selectedTab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.INVENTORY);
        minecraft.setScreen(new CreativeModeInventoryScreen(minecraft.player, minecraft.player.connection.enabledFeatures(), minecraft.options.operatorItemsTab().get()));
    }

    public static void retour() {
        equipement = false;
        livreEnSurvie = true;
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new InventoryScreen(mc.player)); // devient le créatif, puis notre écran
    }

    public static void fini() {
        equipement = false;
    }

    // ------------------------------------------------------------------ pages

    /** Répartit les allées sur des pages. */
    private void pose(List<Page> ou, int rayon, List<Allee> allees, int[] debuts) {
        float place = ph - HAUT - MARGE, reste = 0;
        List<Ligne> l = null;
        List<Integer> ici = null;
        for (int a = 0; a < allees.size(); a++) {
            List<Produit> p = allees.get(a).produits();
            for (int i = 0; i < p.size(); i += col) {
                boolean titre = i == 0;
                if (l == null || reste < CH + (titre ? TITRE : 0)) {
                    ou.add(new Page(2, rayon, l = new ArrayList<>(), ici = new ArrayList<>()));
                    reste = place;
                    titre = true;
                }
                if (titre) {
                    l.add(new Ligne(allees.get(a).nom() + (i == 0 ? "" : " (suite)"), null));
                    ici.add(a);
                    reste -= TITRE;
                    if (i == 0 && debuts != null) debuts[a] = (ou.size() - 1) / parVue();
                }
                l.add(new Ligne(null, p.subList(i, Math.min(p.size(), i + col))));
                reste -= CH;
            }
        }
        if (ou.size() % parVue() == 1) ou.add(new Page(3, rayon, List.of(), List.of()));
    }

    private void relie() {
        List<Rayon> r = magasin.rayons;
        if (!livre.isEmpty()) repere = repere(enRecherche() ? avantRecherche : ici());
        List<Page> l = new ArrayList<>();
        if (parVue() == 2) l.add(new Page(0, -1, List.of(), List.of()));
        l.add(new Page(1, -1, List.of(), List.of()));
        debut = new int[r.size()];
        debutAllee = new int[r.size()][];
        for (int i = 0; i < r.size(); i++) {
            debut[i] = l.size() / parVue();
            pose(l, i, r.get(i).allees(), debutAllee[i] = new int[r.get(i).allees().size()]);
            for (Allee a : r.get(i).allees()) for (Produit p : a.produits()) p.nom = null;
        }
        boolean livreOuvert = cherche.isBlank();
        livre = pages = l;
        vue = 0;
        for (int v = 1; repere >= 0 && v < vues() && repere(v) <= repere; v++) vue = v;
        if (!livreOuvert) recherche();
        vers = -1;
    }

    /** Nombre d'objets rangés avant cette vue ; -1 pour le sommaire. */
    private int repere(int v) {
        int n = 0;
        for (int i = 0; i < v * parVue() && i < livre.size(); i++) for (Ligne l : livre.get(i).lignes) if (l.objets != null) n += l.objets.size();
        return v == 0 ? -1 : n;
    }

    private boolean enRecherche() {
        return pages != livre;
    }

    private void recherche() {
        if (cherche.isBlank()) {
            if (enRecherche()) vue = avantRecherche;
            pages = livre;
        } else {
            if (!enRecherche()) avantRecherche = vue;
            List<Page> l = new ArrayList<>();
            pose(l, -1, magasin.cherche(cherche), null);
            if (l.isEmpty()) l.add(new Page(2, -1, List.of(), List.of()));
            if (l.size() % parVue() == 1) l.add(new Page(3, -1, List.of(), List.of()));
            pages = l;
            vue = 0;
        }
        vers = -1;
    }

    private void va(int v) {
        if (vers >= 0) vue = vers; // la page en route se pose : on n'attend jamais
        vers = -1;
        v = Math.max(0, Math.min(vues() - 1, v));
        if (v == vue) return;
        vers = v;
        tourne = 0;
        feuille.recommence();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.05f + (float) Math.random() * .12f, .7f));
    }

    private void vaLivre(int v) {
        if (enRecherche()) {
            cherche = "";
            ecrit = false;
            avantRecherche = v;
            recherche();
        } else va(v);
    }

    /** Double page montrée, ou bientôt montrée. */
    private int ici() {
        return vers >= 0 ? vers : vue;
    }

    private int rayon() {
        return pages.get(ici() * parVue()).rayon;
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (casse) return;
        try {
            t = Rendu.toile();
            if (ui == null) {
                ui = new Ui(t);
                ui.son = () -> minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, .12f));
            }
            long n = System.nanoTime();
            float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
            image = n;
            Window w = minecraft.getWindow();
            ui.debut(w.getWidth(), w.getHeight(), (float) (mouseX * w.getGuiScale()), (float) (mouseY * w.getGuiScale()), dt);
            zones.clear();
            ph = t.h - 74 - (mode == Mode.CREATIF ? BARRE + 34 : mode == Mode.ETABLI ? 24 : 4 * CI + 62);
            pw = Math.min((t.w - ALLEES - SIGNETS) / 2, ph * 1.05f);
            lx = mode == Mode.ETABLI ? t.w - SIGNETS - pw : ALLEES + (t.w - ALLEES - SIGNETS) / 2;
            ly = 74;
            col = Math.max(3, (int) ((pw - 2 * MARGE) / 97));
            cw = (pw - 2 * MARGE) / col;
            if (mesure != t.w * 7919 + t.h) {
                mesure = t.w * 7919 + t.h;
                relie();
            }
            fond();
            envoie(g);
            if (vers >= 0 && (tourne += dt / DUREE) >= 1) {
                vue = vers;
                vers = -1;
            }
            if (vers < 0) double_(g, vue, true);
            else feuille.dessine(g, t, lx, ly, pw, ph, vue, vers, tourne, mode == Mode.ETABLI, v -> double_(g, v, false));
            autour(g);
            if (mode != Mode.CREATIF) atelier(g);
            else {
                if (sac) monSac(g);
                bas(g);
            }
            if (!t.lots.isEmpty()) envoie(g);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            ItemStack enMain = tenu();
            if (!enMain.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                objet(g, enMain, ui.mx - 26, ui.my - 26, 52, true);
                g.pose().popPose();
            } else {
                ItemStack s = pointe(ui.mx, ui.my);
                if (!s.isEmpty()) g.renderTooltip(font, getTooltipFromItem(minecraft, s), s.getTooltipImage(), mouseX, mouseY);
            }
        } catch (RuntimeException | java.io.IOException | LinkageError e) {
            casse = true;
            LogUtils.getLogger().error("Magasin", e);
            minecraft.execute(() -> {
                if (mode == Mode.CREATIF) minecraft.setScreen(new InventoryScreen(minecraft.player));
                else onClose();
            });
        }
    }

    private void envoie(GuiGraphics g) {
        Rendu.envoie(g, t);
        t.debut(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
    }

    private void objet(GuiGraphics g, ItemStack s, float x, float y, float taille, boolean nombre) {
        float k = t.u / (float) minecraft.getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(x * k, y * k, 0);
        g.pose().scale(taille * k / 16, taille * k / 16, 1);
        g.renderItem(s, 0, 0);
        if (nombre) g.renderItemDecorations(font, s, 0, 0);
        g.pose().popPose();
    }

    /** Ombre, couverture et tranche du livre. */
    private void fond() {
        if (mode == Mode.ETABLI) {
            float x = lx - ALLEES - 60;
            if (!scene) t.rect(0, 0, t.w + 1, t.h + 1, 0xDC080A10);
            t.degrade(x, 0, 180, t.h + 1, 0x00080A10, 0x00080A10, 0xD0080A10, 0xD0080A10);
            t.rect(x + 180, 0, t.w - x, t.h + 1, 0xD0080A10);
            t.ombre(lx, ly + 14, pw, ph, 10, 46, 0xC0000000);
            t.rond(lx - 5, ly - 7, pw + 14, ph + 14, 8, BLEU);
            for (int i = 4; i > 0; i--) t.rect(lx + i * 1.6f, ly + i, pw, ph - i * 2, i % 2 == 0 ? 0xFFE6E1D4 : 0xFFD8D2C3);
            return;
        }
        t.rect(0, 0, t.w + 1, t.h + 1, 0xDC080A10);
        t.ombre(lx - pw, ly + 14, pw * 2, ph, 10, 46, 0xC0000000);
        t.rond(lx - pw - 9, ly - 7, pw * 2 + 18, ph + 14, 8, BLEU);
        for (int i = 4; i > 0; i--) {
            int c = i % 2 == 0 ? 0xFFE6E1D4 : 0xFFD8D2C3;
            t.rect(lx - pw - i * 1.6f, ly + i, pw, ph - i * 2, c);
            t.rect(lx + i * 1.6f, ly + i, pw, ph - i * 2, c);
        }
    }

    private void double_(GuiGraphics g, int v, boolean actif) {
        if (mode == Mode.ETABLI) {
            papier(pages.get(v), v, lx, actif);
            t.degrade(lx, ly, 30, ph, 0x38000000, 0x38000000, 0, 0);
            envoie(g);
            objets(g, pages.get(v), lx);
            g.flush();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            return;
        }
        Page a = pages.get(v * 2), b = pages.get(v * 2 + 1);
        if (a.genre == 0) { // la photo se dessine sous le texte de la couverture
            envoie(g);
            float u = t.u, sx = actif ? Math.max(-1, Math.min(1, ui.mx / t.w * 2 - 1)) : 0, sy = actif ? Math.max(-1, Math.min(1, ui.my / t.h * 2 - 1)) : 0;
            MobilierClient.photo("Jardin", (lx - pw) * u, ly * u, pw * u, ph * u, sx, sy);
        }
        papier(a, v * 2, lx - pw, actif);
        papier(b, v * 2 + 1, lx, actif);
        t.degrade(lx - 46, ly, 46, ph, 0, 0, 0x40000000, 0x40000000);
        t.degrade(lx, ly, 46, ph, 0x38000000, 0x38000000, 0, 0);
        envoie(g);
        objets(g, a, lx - pw);
        objets(g, b, lx);
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private void papier(Page p, int n, float x, boolean actif) {
        if (p.genre == 0) {
            t.degrade(x, ly, pw, ph * .5f, 0xE0102A43, 0x00102A43, 0x00102A43, 0xE0102A43);
            t.texte("LA PAPETERIE", x + 40, ly + 54, 21, 600, SOLEIL);
            t.texte("Quality", x + 36, ly + 122, 104, 600, 0xFFFFFFFF);
            t.texte("Le grand magasin", x + 40, ly + 192, 30, 400, 0xFFFFFFFF);
            t.disque(x + pw - 100, ly + ph - 100, 70, SOLEIL);
            t.centre(String.format(Locale.FRENCH, "%,d", magasin.total), x + pw - 100, ly + ph - 112, 28, 600, ENCRE);
            t.centre("articles", x + pw - 100, ly + ph - 84, 19, 400, ENCRE);
            return;
        }
        t.rect(x, ly, pw, ph, p.genre == 3 ? 0xFFF1ECDF : PAPIER);
        if (p.genre == 1) {
            sommaire(x, actif);
            return;
        }
        boolean gauche = x < lx || mode == Mode.ETABLI;
        if (p.genre == 3) {
            t.centre("La Papeterie", x + pw / 2, ly + ph / 2 - 10, 34, 600, 0xFFD8CFB8);
            t.centre("Quality", x + pw / 2, ly + ph / 2 + 24, 20, 400, 0xFFD8CFB8);
            return;
        }
        String nom = p.rayon < 0 ? "Recherche" : magasin.rayons.get(p.rayon).nom();
        if (gauche) t.texte(nom, x + MARGE, ly + 32, 27, 600, BLEU);
        if (!gauche || mode == Mode.ETABLI && p.rayon < 0) t.droite(p.rayon < 0 ? "« " + t.coupe(cherche, 17, 400, pw / 2) + " »" : nom, x + pw - MARGE, ly + 32, 17, 400, SOURD);
        t.trait(x + MARGE, ly + 50, pw - 2 * MARGE, 0x30000000);
        if (p.lignes.isEmpty()) t.centre("Rien à ce nom dans le magasin.", x + pw / 2, ly + ph / 2, 24, 400, SOURD);
        String num = String.valueOf(n + 1);
        if (gauche) t.texte(num, x + MARGE, ly + ph - 13, 13, 600, SOURD);
        else t.droite(num, x + pw - MARGE, ly + ph - 13, 13, 600, SOURD);
        float y = ly + HAUT;
        for (Ligne l : p.lignes) {
            if (l.titre != null) {
                t.rond(x + MARGE, y + 11, 5, 20, 2.5f, SOLEIL);
                t.texte(t.coupe(l.titre, 18, 600, pw - 2 * MARGE - 20), x + MARGE + 14, y + 21, 18, 600, ENCRE);
                y += TITRE;
                continue;
            }
            for (int i = 0; i < l.objets.size(); i++) {
                Produit q = l.objets.get(i);
                float cx = x + MARGE + i * cw;
                boolean sur = actif && dans(cx, y, cw, CH) && !cache(ui.my);
                if (actif) zones.add(new Zone(cx, y, cw, CH, q, -1));
                t.rond(cx + 3, y + 1, cw - 6, 72, 8, sur ? 0xFFF9DE9C : !choisi.isEmpty() && ItemStack.isSameItemSameTags(choisi, q.s) ? 0xFFF6C95A : CASE);
                if (q.nom == null) q.nom = coupe(q.s.getHoverName().getString(), cw - 8);
                if (q.nom[1] == null) t.centre(q.nom[0], cx + cw / 2, y + 84, 13, 400, ENCRE);
                else {
                    t.centre(q.nom[0], cx + cw / 2, y + 81, 13, 400, ENCRE);
                    t.centre(q.nom[1], cx + cw / 2, y + 96, 13, 400, ENCRE);
                }
            }
            y += CH;
        }
    }

    /** Nom sur deux lignes au plus. */
    private String[] coupe(String s, float l) {
        List<String> m = t.lignes(s, 13, 400, l);
        if (m.size() == 1) return new String[]{m.get(0), null};
        return new String[]{m.get(0), m.size() == 2 ? m.get(1) : t.coupe(m.get(1) + " " + m.get(2) + "…", 13, 400, l)};
    }

    private void objets(GuiGraphics g, Page p, float x) {
        if (p.genre == 1) {
            float h = (ph - 130) / magasin.rayons.size(), k = Math.min(30, h - 4);
            for (int i = 0; i < magasin.rayons.size(); i++) objet(g, magasin.rayons.get(i).image(), x + 50, ly + 104 + i * h + (h - k) / 2, k, false);
        }
        float y = ly + HAUT;
        for (Ligne l : p.lignes) {
            if (l.objets != null) for (int i = 0; i < l.objets.size(); i++) objet(g, l.objets.get(i).s, x + MARGE + (i + .5f) * cw - 29, y + 8, 58, false);
            y += l.titre != null ? TITRE : CH;
        }
    }

    private void sommaire(float x, boolean actif) {
        t.texte("Au sommaire", x + 46, ly + 62, 40, 600, ENCRE);
        float h = (ph - 130) / magasin.rayons.size();
        for (int i = 0; i < magasin.rayons.size(); i++) {
            Rayon r = magasin.rayons.get(i);
            float y = ly + 104 + i * h;
            int k = debut[i];
            float a = actif ? ui.anim("s" + i, ui.zone("s" + i, x + 40, y, pw - 80, h, () -> va(k))) : 0;
            t.rond(x + 40, y + 1, pw - 80, h - 2, 9, Toile.voile(SOLEIL, a * .55f));
            t.texte(r.nom(), x + 94 + 6 * a, y + h / 2, 21, 600, ENCRE);
            t.droite(r.nombre() + (r.nombre() > 1 ? " articles   p. " : " article   p. ") + (k * parVue() + 1), x + pw - 54, y + h / 2, 16, 400, SOURD);
            t.trait(x + 48, y + h, pw - 96, 0x18000000);
        }
    }

    /** Recherche, rayons sur la tranche, allées à gauche, flèches. */
    private void autour(GuiGraphics g) {
        t.texte("Quality", 34, 40, 34, 600, 0xFFFFFFFF);
        float rw = 460, rx = mode == Mode.ETABLI ? lx + (pw - rw) / 2 : lx - rw / 2;
        ui.zone("cherche", rx, 16, rw, 42, () -> ecrit = true);
        t.rond(rx, 16, rw, 42, 21, ecrit ? 0xFFFFFFFF : 0xFFE9E4D8);
        t.icone("chercher", rx + 26, 37, 22, 2.2f, BLEU);
        String vu = cherche;
        while (t.largeur(vu, 19, 400) > rw - 110) vu = vu.substring(1);
        float fin = cherche.isEmpty() && !ecrit ? t.texte("Chercher un article", rx + 48, 37, 19, 400, SOURD) : t.texte(vu, rx + 48, 37, 19, 400, ENCRE);
        if (ecrit && ui.temps % 1 < .5f) t.rect(fin + 2, 26, 2, 22, BLEU);
        if (!cherche.isEmpty()) {
            ui.zone("efface", rx + rw - 42, 16, 42, 42, () -> {
                cherche = "";
                recherche();
            });
            t.icone("croix", rx + rw - 22, 37, 20, 2.2f, SOURD);
        }
        int r = rayon(), n = magasin.rayons.size();
        float h = Math.min(44, (ph - 6) / (n + 1)), x = lx + pw + 9;
        for (int i = -1; i < n; i++) { // signets sur la tranche
            int k = i < 0 ? 0 : debut[i];
            float y = ly + 3 + (i + 1) * h;
            boolean la = !enRecherche() && r == i;
            float a = ui.anim("o" + i, ui.zone("o" + i, x, y, 176, h - 4, () -> vaLivre(k)) || la);
            t.rond(x - 10, y, 176 + 10 * a, h - 4, 9, la ? SOLEIL : Toile.melange(0xFF2C5F8C, 0xFF3B78AC, a));
            t.texte(t.coupe(i < 0 ? "Sommaire" : magasin.rayons.get(i).nom(), 14.5f, 600, 134), x + 30, y + (h - 4) / 2, 14.5f, 600, la ? ENCRE : 0xFFFFFFFF);
            if (i < 0) for (int j = 0; j < 3; j++) t.rond(x + 6, y + (h - 4) / 2 - 7 + j * 6, 15, 2, 1, la ? ENCRE : 0xFFFFFFFF);
        }
        allees(r);
        if (ici() > 0) ui.rondIcone("avant", "gauche", rx - 34, 37, 20, 0xFFFFFFFF, () -> va(ici() - 1));
        if (ici() < vues() - 1) ui.rondIcone("apres", "droite", rx + rw + 34, 37, 20, 0xFFFFFFFF, () -> va(ici() + 1));
        envoie(g);
        float c = Math.min(24, h - 10);
        for (int i = 0; i < n; i++) objet(g, magasin.rayons.get(i).image(), x - 1, ly + 3 + (i + 1) * h + (h - 4 - c) / 2, c, false);
        g.flush();
    }

    /** Allées du rayon ouvert ; celles qu'on voit sont dorées. */
    private void allees(int r) {
        if (r < 0) return;
        List<Allee> l = magasin.rayons.get(r).allees();
        float h = 36, x = mode == Mode.ETABLI ? lx - ALLEES + 8 : Math.max(14, lx - pw - ALLEES + 14), w = ALLEES - 32;
        List<Integer> a = pages.get(ici() * parVue()).allees, b = pages.get(Math.min(pages.size() - 1, ici() * parVue() + parVue() - 1)).allees;
        if (listeDe != r) {
            listeDe = r;
            liste.zero();
        }
        ui.defile("liste", liste, x + w + 2, ly, ph, l.size() * h);
        t.entre(x, ly, w, ph);
        for (int i = 0; i < l.size(); i++) {
            float y = ly + i * h - liste.pos;
            if (y < ly - h || y > ly + ph) continue;
            int k = debutAllee[r][i];
            boolean vu = a.contains(i) || b.contains(i);
            float s = ui.anim("a" + r + "/" + i, ui.zone("a" + i, x, y, w, h - 3, () -> va(k)));
            t.rond(x, y, w, h - 3, 8, vu ? Toile.voile(SOLEIL, .95f) : Toile.voile(0xFFFFFFFF, .07f + .12f * s));
            t.texte(t.coupe(l.get(i).nom(), 14, vu ? 600 : 400, w - 52), x + 10, y + (h - 3) / 2, 14, vu ? 600 : 400, vu ? ENCRE : 0xFFFFFFFF);
            t.droite(String.valueOf(l.get(i).produits().size()), x + w - 8, y + (h - 3) / 2, 12, 400, vu ? ENCRE : Ui.GRIS);
        }
        t.sort();
    }

    // ------------------------------------------------------------------ inventaire du joueur

    private Slot slot(int i) {
        return conteneur().getSlot(i);
    }

    private AbstractContainerMenu conteneur() {
        return menu != null ? menu : minecraft.player.inventoryMenu;
    }

    /** Vrai si les cases se manient comme dans un coffre : le serveur décide. */
    private boolean vivant() {
        return mode == Mode.SURVIE || mode == Mode.ETABLI;
    }

    private ItemStack tenu() {
        return vivant() ? conteneur().getCarried() : tenu;
    }

    private void clicServeur(int slot, int bouton, ClickType type) {
        minecraft.gameMode.handleInventoryMouseClick(conteneur().containerId, slot, bouton, type, minecraft.player);
    }

    private int debutSac() {
        return menu != null ? 10 : SAC;
    }

    // ------------------------------------------------------------------ recette et établi

    private StackedContents possede() {
        StackedContents c = new StackedContents();
        minecraft.player.getInventory().fillStackedContents(c);
        if (conteneur() instanceof RecipeBookMenu<?> r) r.fillCraftSlotsStackedContents(c);
        return c;
    }

    /** Montre comment faire cet objet (ou à quoi il sert), et pose la recette si on a de quoi. */
    private void choisit(ItemStack s, boolean u) {
        if (minecraft == null) minecraft = Minecraft.getInstance();
        boolean encore = !u && !usages && ItemStack.isSameItemSameTags(s, choisi) && !fiches.isEmpty();
        if (!encore) {
            choisi = s.copyWithCount(1);
            usages = u;
            fiches = u ? Recettes.avec(s, possede()) : Recettes.de(s, possede());
            fiche = 0;
            combien = 1;
        }
        compte = false;
        attend = 0;
        if (!u) pose(hasShiftDown());
    }

    private Recettes.Fiche fiche() {
        return fiches.isEmpty() ? null : fiches.get(fiche);
    }

    private boolean tient(Recettes.Fiche f) {
        return f != null && f.pose() != null && (mode == Mode.ETABLI || mode == Mode.SURVIE && f.petite());
    }

    private boolean pose(boolean tout) {
        Recettes.Fiche f = fiche();
        if (!tient(f) || AtelierVue.fabrique() || !possede().canCraft(f.pose(), null)) return false;
        minecraft.gameMode.handlePlaceRecipe(conteneur().containerId, f.pose(), tout);
        return true;
    }

    private void change(int de) {
        fiche = Math.floorMod(fiche + de, fiches.size());
        attend = 0;
        if (!usages) pose(false);
    }

    private void fabriquer(boolean tout) {
        if (AtelierVue.fabrique()) return;
        if (!tout && !slot(0).getItem().isEmpty()) travaille();
        else if (pose(tout)) attend = 40;
        else if (!slot(0).getItem().isEmpty()) travaille();
    }

    /** Le travail se joue sur l'établi, puis l'objet va dans le sac. */
    private void travaille() {
        attend = 0;
        Runnable prend = () -> clicServeur(0, 0, ClickType.QUICK_MOVE);
        if (scene) AtelierVue.fabrique(slot(0).getItem(), prend);
        else prend.run();
    }

    /** Fiche de la recette, grille, résultat et sac : sous le livre, ou sous l'établi. */
    private void atelier(GuiGraphics g) {
        boolean etabli = mode == Mode.ETABLI;
        float grille = 3 * CI, large = grille + 28 + 9 * CI, haut = 4 * CI + 8, info = etabli ? large : 330;
        float x = etabli ? Math.max(16, (lx - ALLEES - large) / 2) : lx - (info + 24 + large) / 2, y = t.h - haut - 26, gx = etabli ? x : x + info + 24, ix = x, iy = etabli ? y - 118 : y;
        float fx = x - 14, fy = (etabli ? iy : y) - 12, fw = etabli ? large + 28 : info + 24 + large + 28, fh = t.h - 14 - fy;
        t.ombre(fx, fy, fw, fh, 14, 26, 0x90000000);
        t.rond(fx, fy, fw, fh, 14, PAPIER);
        zones.add(new Zone(fx, fy, fw, fh, null, -1));
        if (mode == Mode.SURVIE) bouton("equipement", "Équipement", fx + fw + 16, t.h - 74, 156, this::ouvreEquipement);
        Recettes.Fiche f = fiche();
        int cote = menu != null ? 3 : 2;
        List<ItemStack> table = new ArrayList<>();
        if (vivant()) for (int i = 1; i <= cote * cote; i++) table.add(slot(i).getItem());
        boolean vide = table.stream().allMatch(ItemStack::isEmpty);
        boolean[] manque = f == null ? new boolean[9] : Recettes.manque(f, minecraft.player.getInventory(), table);
        int absents = 0;
        for (boolean b : manque) if (b) absents++;
        List<Object[]> fantomes = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            float cx = gx + i % 3 * CI, cy = y + i / 3 * CI;
            boolean vraie = vivant() && i % 3 < cote && i / 3 < cote;
            int n = vraie ? 1 + i / 3 * cote + i % 3 : -1;
            ItemStack[] l = f == null || !vide ? new ItemStack[0] : f.cases().get(i);
            ItemStack vu = l.length == 0 ? ItemStack.EMPTY : l[(int) (System.currentTimeMillis() / 1200 % l.length)];
            zones.add(new Zone(cx, cy, CI, CI, null, n, vu));
            t.rond(cx + 2, cy + 2, CI - 4, CI - 4, 8, dans(cx, cy, CI, CI) && (vraie || !vu.isEmpty()) || glisse.contains(n) ? 0xFFF9DE9C : !vu.isEmpty() && manque[i] ? 0xFFF3C9BF : vraie || !vu.isEmpty() ? 0xFFDCE3EA : 0xFFEFEBE0);
            if (!vu.isEmpty()) fantomes.add(new Object[]{vu, cx, cy});
        }
        float ry = y + 3 * CI + 8;
        t.icone("bas", gx + CI / 2, ry + CI / 2, 26, 2.4f, SOURD);
        boolean pret = vivant() && !slot(0).getItem().isEmpty();
        ItemStack futur = !pret && f != null ? f.resultat() : ItemStack.EMPTY;
        zones.add(new Zone(gx + CI, ry, CI, CI, null, vivant() ? 0 : -1, futur));
        t.rond(gx + CI + 1, ry + 1, CI - 2, CI - 2, 9, pret ? SOLEIL : 0xFFDCE3EA);
        if (!futur.isEmpty()) fantomes.add(new Object[]{futur, gx + CI, ry});
        float sx = gx + grille + 28;
        for (int i = 0; i < 4; i++) cases(g, sx, y + i * CI + (i == 3 ? 8 : 0), CI, suite(debutSac() + 9 * i, 9));
        icones.clear();
        fiche(f, ix, iy, info, absents, pret, etabli);
        if (etabli && !Courses.LISTE.isEmpty()) Courses.dessine(t, ui, 20, 74, 300, (s, px, py, k) -> icones.add(new Object[]{s, px, py, k}), a -> {
            chemin.clear();
            choisit(a.objet, false);
        });
        envoie(g);
        for (Object[] o : icones) Courses.objet(g, t, (ItemStack) o[0], (float) o[1], (float) o[2], (float) o[3]);
        if (vivant()) {
            for (int i = 0; i < cote; i++) contenu(g, gx, y + i * CI, CI, suite(1 + i * cote, cote));
            contenu(g, gx + CI, ry, CI, new int[]{0});
        }
        for (int i = 0; i < 4; i++) contenu(g, sx, y + i * CI + (i == 3 ? 8 : 0), CI, suite(debutSac() + 9 * i, 9));
        for (Object[] o : fantomes) objet(g, (ItemStack) o[0], (float) o[1] + 6, (float) o[2] + 6, CI - 12, true);
        g.flush();
        for (Object[] o : fantomes) t.rond((float) o[1] + 3, (float) o[2] + 3, CI - 6, CI - 6, 8, 0x70F7F4EC); // pâle : pas encore là
        envoie(g);
    }

    private void fiche(Recettes.Fiche f, float x, float y, float w, int absents, boolean pret, boolean etabli) {
        if (choisi.isEmpty() && !etabli && !Courses.LISTE.isEmpty()) {
            liste(x, y, w);
            return;
        }
        if (choisi.isEmpty()) {
            t.texte(etabli ? "Que veux-tu fabriquer ?" : "Quality", x, y + 18, 23, 600, ENCRE);
            float cy = y + 48;
            for (String l : t.lignes(etabli ? "Clique sur un article : sa recette se pose sur l'établi." : mode == Mode.SURVIE ? "Clique sur un article pour voir comment le fabriquer. Les petites recettes se posent ici, les autres à l'établi." : "Clique sur un article pour voir comment le fabriquer.", 15.5f, 400, w)) {
                t.texte(l, x, cy, 15.5f, 400, SOURD);
                cy += 21;
            }
            return;
        }
        ItemStack s = f == null ? choisi : f.resultat();
        t.texte(t.coupe(s.getHoverName().getString() + (s.getCount() > 1 ? "  × " + s.getCount() : ""), 21, 600, w - 110), x, y + 16, 21, 600, ENCRE);
        if (fiches.size() > 1) {
            ui.zone("f<", x + w - 104, y, 30, 32, () -> change(-1));
            ui.zone("f>", x + w - 30, y, 30, 32, () -> change(1));
            t.icone("gauche", x + w - 90, y + 16, 22, 2.4f, BLEU);
            t.icone("droite", x + w - 14, y + 16, 22, 2.4f, BLEU);
            t.centre(fiche + 1 + "/" + fiches.size(), x + w - 52, y + 16, 14, 600, SOURD);
        }
        String ou = usages ? "Avec " + choisi.getHoverName().getString() + " · " : "", etat;
        int c = SOURD;
        if (f == null) etat = usages ? "Ne sert dans aucune recette." : "Pas de recette : cet objet s'achète, se trouve ou se donne.";
        else if (f.pose() == null) etat = "Se fait ici : " + f.lieu() + ".";
        else if (absents > 0) {
            etat = "Il manque " + absents + (absents > 1 ? " ingrédients, en rouge." : " ingrédient, en rouge.");
            c = 0xFFC0392B;
        } else if (!tient(f)) etat = mode == Mode.LIRE ? "À fabriquer à l'établi." : "Trop grand pour ta grille : va à un établi.";
        else {
            etat = AtelierVue.fabrique() ? "Au travail…" : "Tout est là.";
            c = 0xFF2E8B57;
        }
        float cy = y + 44;
        List<String> l = t.lignes(ou + etat, 15, 400, w);
        for (int i = 0; i < Math.min(2, l.size()); i++, cy += 19) t.texte(l.get(i), x, cy, 15, 400, c);
        float by = etabli ? y + 72 : y + 96, bx = x;
        if (vivant() && (pret || tient(f) && absents == 0)) {
            bx = petit("faire", "Fabriquer", bx, by, true, () -> fabriquer(false));
            if (tient(f) && absents == 0) bx = petit("tout", "Le plus possible", bx, by, false, () -> fabriquer(true));
        }
        if (!etabli && bx > x) {
            bx = x;
            by += 44;
        }
        if (!usages) {
            float qx = etabli ? x + w - 246 : x, qy = etabli ? by : y + 180;
            rondPetit("q-", "moins", qx + 17, qy + 18, () -> combien = Math.max(1, combien - (hasShiftDown() ? 10 : 1)));
            ui.zone("q", qx + 38, qy, 56, 36, () -> {
                compte = true;
                combien = 0;
            });
            t.rond(qx + 38, qy + 2, 56, 32, 8, compte ? 0xFFFFFFFF : 0xFFE9E4D8);
            t.centre((combien == 0 ? "" : String.valueOf(combien)) + (compte && ui.temps % 1 < .5f ? "|" : ""), qx + 66, qy + 18, 17, 600, ENCRE);
            rondPetit("q+", "plus", qx + 115, qy + 18, () -> combien = Math.min(9999, (hasShiftDown() && combien == 1 ? 0 : combien) + (hasShiftDown() ? 10 : 1)));
            float lx2 = petit("liste", etabli ? "À ma liste" : "Ajouter", qx + 140, qy, false, () -> {
                Courses.ajoute(s, Math.max(1, combien), f == null ? "" : f.id());
                compte = false;
                combien = 1;
                if (mode != Mode.ETABLI) {
                    choisi = ItemStack.EMPTY; // la liste se montre à la place de la fiche
                    fiches = List.of();
                }
            });
            if (etabli) w -= 256;
            else if (!Courses.LISTE.isEmpty()) petit("maliste", "Ma liste", lx2, qy, true, () -> {
                choisi = ItemStack.EMPTY;
                fiches = List.of();
            });
        }
        if (!chemin.isEmpty()) bx = petit("avant2", "‹ " + t.coupe(chemin.peek().getHoverName().getString(), 15, 600, 110), bx, by, false, () -> choisit(chemin.pop(), false));
        if (!usages && bx + 130 < x + w) petit("sert", "Sert à faire…", bx, by, false, () -> choisit(choisi, true));
    }

    /** Liste de courses dans le livre : on y change les quantités. */
    private void liste(float x, float y, float w) {
        t.texte("Ma liste", x, y + 16, 21, 600, ENCRE);
        float cy = y + 36;
        int n = Courses.LISTE.size(), feuilles = (n + 4) / 5;
        pageListe = Math.min(pageListe, feuilles - 1);
        for (int i = pageListe * 5; i < Math.min(n, pageListe * 5 + 5); i++, cy += 35) {
            Courses.Tache a = Courses.LISTE.get(i);
            float s = ui.anim("l" + i, ui.zone("l" + i, x, cy, w - 132, 33, () -> choisit(a.objet, false)));
            t.rond(x - 4, cy, w + 8, 33, 8, Toile.voile(SOLEIL, .4f * s));
            icones.add(new Object[]{a.objet, x, cy + 3, 27f});
            t.texte(t.coupe(a.objet.getHoverName().getString(), 15, 600, w - 174), x + 34, cy + 16, 15, 600, a.finie > 0 ? 0xFF2E8B57 : ENCRE);
            rondPetit("l-" + i, "moins", x + w - 116, cy + 16, () -> Courses.change(a, -Math.min(hasShiftDown() ? 10 : 1, Math.max(1, a.combien - 1))));
            t.centre(String.valueOf(a.combien), x + w - 79, cy + 16, 15, 600, ENCRE);
            rondPetit("l+" + i, "plus", x + w - 42, cy + 16, () -> Courses.change(a, hasShiftDown() ? 10 : 1));
            rondPetit("lx" + i, "croix", x + w - 10, cy + 16, () -> Courses.change(a, -a.combien));
        }
        if (feuilles > 1) {
            rondPetit("ll", "gauche", x + w - 86, y + 14, () -> pageListe = Math.floorMod(pageListe - 1, (Courses.LISTE.size() + 4) / 5));
            t.centre(pageListe + 1 + "/" + feuilles, x + w - 48, y + 14, 14, 600, SOURD);
            rondPetit("lr", "droite", x + w - 10, y + 14, () -> pageListe = Math.floorMod(pageListe + 1, (Courses.LISTE.size() + 4) / 5));
        }
    }

    private void rondPetit(String id, String icone, float cx, float cy, Runnable clic) {
        float a = ui.anim("r" + id, ui.zone("r" + id, cx - 15, cy - 15, 30, 30, clic));
        t.disque(cx, cy, 14, Toile.melange(0xFFE3DCCB, SOLEIL, a));
        t.icone(icone, cx, cy, 18, 2.4f, ENCRE);
    }

    private float petit(String id, String nom, float x, float y, boolean or, Runnable clic) {
        float w = t.largeur(nom, 15, 600) + 28, a = ui.anim("p" + id, ui.zone("p" + id, x, y, w, 36, clic));
        t.rond(x, y, w, 36, 18, or ? Toile.melange(SOLEIL, 0xFFFFCB57, a) : Toile.melange(0xFFE3DCCB, 0xFFD6CCB4, a));
        t.centre(nom, x + w / 2, y + 18, 15, 600, ENCRE);
        return x + w + 8;
    }

    private void cases(GuiGraphics g, float x, float y, float c, int[] slots) {
        for (int i = 0; i < slots.length; i++) {
            float cx = x + i * c;
            zones.add(new Zone(cx, y, c, c, null, slots[i]));
            boolean main = slots[i] == debutSac() + 27 + minecraft.player.getInventory().selected;
            t.rond(cx + 2, y + 2, c - 4, c - 4, 8, dans(cx, y, c, c) || glisse.contains(slots[i]) ? 0xFFF9DE9C : mode == Mode.CREATIF && (slots[i] < SAC || slots[i] == GAUCHE) ? 0xFFDCE3EA : CASE);
            if (main) {
                t.rond(cx + 8, y + c - 7, c - 16, 4, 2, SOLEIL);
            }
        }
    }

    private void contenu(GuiGraphics g, float x, float y, float c, int[] slots) {
        for (int i = 0; i < slots.length; i++) if (!slot(slots[i]).getItem().isEmpty()) objet(g, slot(slots[i]).getItem(), x + i * c + 6 + (c > 60 ? 6 : 0), y + 6 + (c > 60 ? 6 : 0), c > 60 ? 42 : c - 12, true);
    }

    private static int[] suite(int de, int n) {
        int[] r = new int[n];
        for (int i = 0; i < n; i++) r[i] = de + i;
        return r;
    }

    /** Barre d'objets, toujours visible, et les boutons autour. */
    private void bas(GuiGraphics g) {
        float w = 9 * BARRE, x = lx - w / 2, y = t.h - BARRE - 12;
        t.rond(x - 8, y - 6, w + 16, BARRE + 12, 14, PAPIER);
        zones.add(new Zone(x - 8, y - 6, w + 16, BARRE + 12, null, -1));
        cases(g, x, y, BARRE, suite(BARRE0, 9));
        bouton("sac", sac ? "Fermer le sac" : "Mon sac", x - 178, y + 10, 156, () -> sac = !sac);
        bouton("equipement", "Équipement", x + w + 22, y + 10, 156, this::ouvreEquipement);
        envoie(g);
        contenu(g, x, y, BARRE, suite(BARRE0, 9));
        g.flush();
    }

    private void bouton(String id, String nom, float x, float y, float w, Runnable clic) {
        float a = ui.anim(id, ui.zone(id, x, y, w, 46, clic));
        t.rond(x, y, w, 46, 23, Toile.melange(0xFF2C5F8C, 0xFF3B78AC, a));
        t.centre(nom, x + w / 2, y + 23, 18, 600, 0xFFFFFFFF);
    }

    private float hautSac() {
        return t.h - BARRE - 34 - 3 * BARRE - 22;
    }

    private boolean cache(float y) {
        return sac && y > hautSac() && Math.abs(ui.mx - lx) < 6.5f * BARRE;
    }

    /** Sac, armure et main gauche, au-dessus de la barre. */
    private void monSac(GuiGraphics g) {
        float w = 9 * BARRE, x = lx - w / 2, y = hautSac(), l = 2 * BARRE + 14;
        t.ombre(x - l - 14, y - 10, w + l + 28, 3 * BARRE + 20, 14, 30, 0xA0000000);
        t.rond(x - l - 14, y - 10, w + l + 28, 3 * BARRE + 20, 14, PAPIER);
        zones.add(new Zone(x - l - 14, y - 10, w + l + 28, 3 * BARRE + 20, null, -1));
        int[][] equip = {{ARMURE, ARMURE + 1}, {ARMURE + 2, ARMURE + 3}, {GAUCHE}};
        for (int i = 0; i < 3; i++) {
            cases(g, x - l, y + i * BARRE, BARRE, equip[i]);
            cases(g, x, y + i * BARRE, BARRE, suite(SAC + 9 * i, 9));
        }
        t.centre("Main", x - l + 1.5f * BARRE, y + 2.5f * BARRE - 8, 13, 400, SOURD);
        t.centre("gauche", x - l + 1.5f * BARRE, y + 2.5f * BARRE + 8, 13, 400, SOURD);
        envoie(g);
        for (int i = 0; i < 3; i++) {
            contenu(g, x - l, y + i * BARRE, BARRE, equip[i]);
            contenu(g, x, y + i * BARRE, BARRE, suite(SAC + 9 * i, 9));
        }
        g.flush();
    }

    // ------------------------------------------------------------------ souris et clavier

    private boolean dans(float x, float y, float w, float h) {
        return ui.mx >= x && ui.mx < x + w && ui.my >= y && ui.my < y + h;
    }

    /** Dernière zone posée sous ce point : celle qu'on voit. */
    private Zone zone(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h) return z;
        }
        return null;
    }

    private ItemStack pointe(float x, float y) {
        Zone z = zone(x, y);
        return z == null ? ItemStack.EMPTY : z.produit != null ? z.produit.s : z.slot >= 0 && !slot(z.slot).getItem().isEmpty() ? slot(z.slot).getItem() : z.vu;
    }

    /** Change une case, ici et sur le serveur. */
    private void met(int i, ItemStack s) {
        slot(i).set(s);
        minecraft.gameMode.handleCreativeModeItemAdd(s, i);
    }

    private void prend(ItemStack s, boolean aNous) {
        tenu = s;
        aRendre = aNous && !s.isEmpty();
    }

    private void jette(ItemStack s) {
        if (s.isEmpty()) return;
        minecraft.player.drop(s, true);
        minecraft.gameMode.handleCreativeModeItemDrop(s);
    }

    /** Mêmes gestes que dans le créatif de Minecraft. */
    private void surProduit(ItemStack s, int b, boolean maj) {
        if (b == 2) prend(s.copyWithCount(s.getMaxStackSize()), false);
        else if (tenu.isEmpty()) prend(s.copyWithCount(maj ? s.getMaxStackSize() : s.getCount()), false);
        else if (ItemStack.isSameItemSameTags(tenu, s)) {
            if (b == 1) tenu.shrink(1);
            else tenu.setCount(maj ? tenu.getMaxStackSize() : Math.min(tenu.getMaxStackSize(), tenu.getCount() + 1));
        } else if (b == 0) prend(ItemStack.EMPTY, false); // reposé en rayon
        else tenu.shrink(1);
    }

    private void surCase(int i, int b, boolean maj) {
        Slot c = slot(i);
        ItemStack la = c.getItem();
        if (b == 2) {
            if (!la.isEmpty()) prend(la.copyWithCount(la.getMaxStackSize()), false);
        } else if (maj) {
            if (la.isEmpty()) return;
            if (sac && i >= SAC && i < GAUCHE) { // sac ouvert : entre le sac et la barre
                int de = i < BARRE0 ? BARRE0 : SAC;
                for (int k = de; k < (i < BARRE0 ? GAUCHE : BARRE0); k++) if (slot(k).getItem().isEmpty()) {
                    met(k, la.copy());
                    met(i, ItemStack.EMPTY);
                    return;
                }
            } else met(i, ItemStack.EMPTY);
        } else if (tenu.isEmpty()) {
            if (la.isEmpty()) return;
            int n = b == 1 ? (la.getCount() + 1) / 2 : la.getCount();
            prend(la.copyWithCount(n), true);
            met(i, n == la.getCount() ? ItemStack.EMPTY : la.copyWithCount(la.getCount() - n));
        } else if (c.mayPlace(tenu)) {
            int max = Math.min(c.getMaxStackSize(tenu), tenu.getMaxStackSize());
            boolean pareil = ItemStack.isSameItemSameTags(tenu, la);
            if (la.isEmpty() || pareil) {
                int n = Math.min(b == 1 ? 1 : tenu.getCount(), max - la.getCount());
                if (n <= 0) return;
                met(i, tenu.copyWithCount(la.getCount() + n));
                tenu.shrink(n);
            } else if (tenu.getCount() <= max) {
                ItemStack pris = la.copy();
                met(i, tenu);
                prend(pris, true);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (ui == null || casse) return false;
        double k = minecraft.getWindow().getGuiScale() / t.u;
        float x = (float) (mx * k), y = (float) (my * k);
        ecrit = false;
        compte = false;
        if (combien == 0) combien = 1;
        Zone z = zone(x, y);
        if (mode != Mode.CREATIF) return clicSurvie(z, x, y, b, (float) (mx * k * t.u), (float) (my * k * t.u));
        if (z != null && (z.produit != null || z.slot >= 0)) {
            if (b > 2) return false;
            if (z.produit != null) surProduit(z.produit.s, b, hasShiftDown());
            else surCase(z.slot, b, hasShiftDown());
            return true;
        }
        if (z != null) return true;
        if (b == 0 && ui.clic((float) (mx * k * t.u), (float) (my * k * t.u))) return true;
        boolean livre = x > lx - pw && x < lx + pw && y > ly && y < ly + ph;
        if (!tenu.isEmpty() && b < 2) {
            if (livre) { // reposé en rayon
                if (b == 0) prend(ItemStack.EMPTY, false);
                else tenu.shrink(1);
            } else jette(b == 0 ? tenu : tenu.split(1));
            if (!livre && b == 0) prend(ItemStack.EMPTY, false);
        }
        return true;
    }

    /** En survie : on ne prend rien dans le livre ; les cases du sac et de la grille se manient comme d'habitude. */
    private boolean clicSurvie(Zone z, float x, float y, int b, float px, float py) {
        if (b > 2) return false;
        if (b == 0 && ui.clic(px, py)) return true;
        if (z != null && z.produit != null) {
            chemin.clear();
            choisit(z.produit.s, b == 1);
            return true;
        }
        if (z != null) {
            ItemStack la = z.slot >= 0 ? slot(z.slot).getItem() : ItemStack.EMPTY;
            if (la.isEmpty() && !z.vu.isEmpty() && tenu().isEmpty()) { // ingrédient à trouver : comment le faire ?
                if (z.slot == 0 || ItemStack.isSameItemSameTags(z.vu, choisi)) return true;
                if (!usages) chemin.push(choisi);
                choisit(z.vu, false);
                return true;
            }
            if (!vivant() || z.slot < 0) return true;
            if (AtelierVue.fabrique()) {
                AtelierVue.passe();
                return true;
            }
            if (z.slot == 0) {
                if (!la.isEmpty()) travaille();
                return true;
            }
            long n = System.currentTimeMillis();
            boolean deux = b == 0 && z.slot == dernierSlot && n - dernierClic < 250 && !tenu().isEmpty();
            dernierSlot = z.slot;
            dernierClic = n;
            if (deux) clicServeur(z.slot, 0, ClickType.PICKUP_ALL);
            else if (b == 2) clicServeur(z.slot, 2, ClickType.CLONE);
            else if (hasShiftDown()) clicServeur(z.slot, b, ClickType.QUICK_MOVE);
            else if (tenu().isEmpty()) clicServeur(z.slot, b, ClickType.PICKUP);
            else { // au relâchement : posé ici, ou réparti sur les cases parcourues
                glisse.clear();
                glisse.add(z.slot);
                glisseBouton = b;
            }
            return true;
        }
        if (AtelierVue.fabrique()) AtelierVue.passe();
        else if (vivant() && b < 2 && !tenu().isEmpty() && !dans(lx - (parVue() - 1) * pw, ly, parVue() * pw, ph)) clicServeur(-999, b, ClickType.PICKUP);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (glisseBouton < 0) return false;
        double k = minecraft.getWindow().getGuiScale() / t.u;
        Zone z = zone((float) (mx * k), (float) (my * k));
        if (z == null || z.slot <= 0 || tenu().getCount() <= glisse.size()) return true;
        Slot s = slot(z.slot);
        if (s.mayPlace(tenu()) && AbstractContainerMenu.canItemQuickReplace(s, tenu(), true)) glisse.add(z.slot);
        return true;
    }

    private void repartit() {
        if (glisseBouton < 0) return;
        if (glisse.size() == 1) clicServeur(glisse.iterator().next(), glisseBouton, ClickType.PICKUP);
        else {
            clicServeur(-999, AbstractContainerMenu.getQuickcraftMask(0, glisseBouton), ClickType.QUICK_CRAFT);
            for (int i : glisse) clicServeur(i, AbstractContainerMenu.getQuickcraftMask(1, glisseBouton), ClickType.QUICK_CRAFT);
            clicServeur(-999, AbstractContainerMenu.getQuickcraftMask(2, glisseBouton), ClickType.QUICK_CRAFT);
        }
        glisse.clear();
        glisseBouton = -1;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (ui == null) return false;
        repartit();
        ui.relache();
        return ui.lache();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (ui == null) return false;
        if (ui.mx < lx - (parVue() - 1) * pw - 12 && ui.mx > lx - (parVue() - 1) * pw - ALLEES && liste.max > 0) return liste.molette(d);
        va(ici() + (d < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (ui == null) return super.keyPressed(k, scan, mods);
        var o = minecraft.options;
        if (compte) {
            if (k == GLFW.GLFW_KEY_BACKSPACE) combien /= 10;
            else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER || k == GLFW.GLFW_KEY_ESCAPE) {
                compte = false;
                combien = Math.max(1, combien);
            }
            return true;
        }
        if (ecrit) {
            if (k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) ecrit = false;
            else if (k == GLFW.GLFW_KEY_BACKSPACE && !cherche.isEmpty()) {
                cherche = hasControlDown() ? "" : cherche.substring(0, cherche.length() - 1);
                recherche();
            } else if (isPaste(k)) {
                for (char c : minecraft.keyboardHandler.getClipboard().toCharArray()) charTyped(c, 0);
            } else if (k == GLFW.GLFW_KEY_RIGHT || k == GLFW.GLFW_KEY_PAGE_DOWN) va(ici() + 1);
            else if (k == GLFW.GLFW_KEY_LEFT || k == GLFW.GLFW_KEY_PAGE_UP) va(ici() - 1);
            return true;
        }
        if (k == GLFW.GLFW_KEY_RIGHT || k == GLFW.GLFW_KEY_PAGE_DOWN) va(ici() + 1);
        else if (k == GLFW.GLFW_KEY_LEFT || k == GLFW.GLFW_KEY_PAGE_UP) va(ici() - 1);
        else if (k == GLFW.GLFW_KEY_HOME) vaLivre(0);
        else if (o.keyInventory.matches(k, scan)) onClose();
        else if (o.keyChat.matches(k, scan) || k == GLFW.GLFW_KEY_F && hasControlDown()) {
            ecrit = true;
            ignore = !hasControlDown();
        } else if (!surTouche(k, scan)) return super.keyPressed(k, scan, mods);
        return true;
    }

    /** La touche qui ouvre la recherche ne s'y écrit pas. */
    private boolean ignore;

    /** Touches sur l'objet pointé : barre, main gauche, jeter, recettes. */
    private boolean surTouche(int k, int scan) {
        var o = minecraft.options;
        Zone z = zone(ui.mx, ui.my);
        ItemStack s = pointe(ui.mx, ui.my);
        if (!s.isEmpty() && (RECETTE.matches(k, scan) || USAGE.matches(k, scan))) {
            if (mode == Mode.CREATIF) lire(this, s, USAGE.matches(k, scan));
            else {
                chemin.clear();
                choisit(s, USAGE.matches(k, scan));
            }
            return true;
        }
        int vers = -1;
        for (int i = 0; i < 9; i++) if (o.keyHotbarSlots[i].matches(k, scan)) vers = BARRE0 + i;
        if (o.keySwapOffhand.matches(k, scan)) vers = GAUCHE;
        if (z == null) return false;
        if (mode != Mode.CREATIF) {
            if (!vivant() || z.slot <= 0 || !tenu().isEmpty()) return false;
            if (vers >= 0) clicServeur(z.slot, vers == GAUCHE ? 40 : vers - BARRE0, ClickType.SWAP);
            else if (o.keyDrop.matches(k, scan) && !s.isEmpty()) clicServeur(z.slot, hasControlDown() ? 1 : 0, ClickType.THROW);
            else return false;
            return true;
        }
        if (vers >= 0 && tenu.isEmpty()) {
            if (z.produit != null) met(vers, s.copyWithCount(s.getMaxStackSize()));
            else if (z.slot >= 0 && z.slot != vers && (slot(vers).getItem().isEmpty() || slot(z.slot).mayPlace(slot(vers).getItem()))) {
                ItemStack a = s.copy(), b = slot(vers).getItem().copy();
                met(vers, a);
                met(z.slot, b);
            }
            return true;
        }
        if (o.keyDrop.matches(k, scan) && !s.isEmpty()) {
            if (z.produit != null) jette(s.copyWithCount(hasControlDown() ? s.getMaxStackSize() : 1));
            else {
                ItemStack r = s.copy();
                jette(r.split(hasControlDown() ? r.getCount() : 1));
                met(z.slot, r);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (ignore) {
            ignore = false;
            return true;
        }
        if (compte) {
            if (c >= '0' && c <= '9' && combien < 1000) combien = combien * 10 + c - '0';
            return true;
        }
        if (!ecrit || c < ' ' || cherche.length() > 60) return false;
        cherche += c;
        recherche();
        return true;
    }

    @Override
    public void tick() {
        if (mode == Mode.CREATIF && !minecraft.gameMode.hasInfiniteItems() || mode == Mode.SURVIE && minecraft.gameMode.hasInfiniteItems()) minecraft.setScreen(new InventoryScreen(minecraft.player));
        if (mode == Mode.ETABLI && (!minecraft.player.isAlive() || minecraft.player.isRemoved())) minecraft.player.closeContainer();
        if (mode == Mode.ETABLI) for (int i = 0; i < 9; i++) AtelierVue.grille(i, slot(i + 1).getItem());
        if (attend > 0 && --attend < 37 && !slot(0).getItem().isEmpty()) travaille(); // deux ou trois tics : le serveur a eu le temps de remplir la grille
    }

    @Override
    public void onClose() {
        if (vivant()) minecraft.player.closeContainer(); // prévient le serveur : il rend ce qui est resté dans la grille
        else minecraft.setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        if (!livre.isEmpty()) repere = repere(enRecherche() ? avantRecherche : ici());
        AtelierVue.ferme();
        if (menu != null && minecraft.player != null) menu.removed(minecraft.player);
        if (aRendre && !tenu.isEmpty() && minecraft.player != null && minecraft.gameMode.hasInfiniteItems()) {
            for (int[] p : new int[][]{suite(BARRE0, 9), suite(SAC, 27)}) for (int i : p) if (!tenu.isEmpty() && slot(i).getItem().isEmpty()) {
                met(i, tenu);
                tenu = ItemStack.EMPTY;
            }
        }
        tenu = ItemStack.EMPTY;
        feuille.libere();
    }
}
