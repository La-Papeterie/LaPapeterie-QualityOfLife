package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.qualityoflife.client.menu.ui.PageColonne;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Menus de La Papeterie. L'écran titre et les écrans de connexion gardent leur classe d'origine et sont recouverts ;
 * le menu Échap et les options sont remplacés ({@link #remplace}). En cas d'erreur, les menus de Minecraft reviennent.
 */
public final class Menus implements ClientModInitializer {
    private static boolean casse;
    /** Le joueur quitte la ville : retour à l'accueil plutôt qu'à la liste des serveurs. */
    static boolean quitte;
    /** Entre la connexion et l'arrivée dans le monde (pas pendant un simple changement de dimension). */
    private static boolean arrivee;
    /** Présent seulement dans l'instance de test : ajoute l'entrée Solo à l'accueil. */
    private static final Path SOLO = FabricLoader.getInstance().getConfigDir().resolve("lapapeterie_menu_solo.txt");
    /** Dernier écran recouvert : gardé quand la fenêtre change de taille. */
    private static Screen dernier;
    private static Surface surface;

    @Override
    public void onInitializeClient() {
        CoreShaderRegistrationCallback.EVENT.register(c -> c.register(new ResourceLocation("lapapeterie_qualityoflife", "menu"),
                DefaultVertexFormat.POSITION_TEX_COLOR, s -> Rendu.nuanceur = s));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen.getClass() == InventoryScreen.class) Courses.surInventaire(screen);
            if (screen instanceof AbstractContainerScreen<?> c) ScreenKeyboardEvents.allowKeyPress(screen).register((x, code, scan, mods) -> !EcranMagasin.recette(c, code, scan));
            try {
                if (casse) { if (screen instanceof TitleScreen) secours(mc, screen); return; }
                if (screen != dernier) { surface = pour(mc, screen); dernier = screen; }
                if (surface != null) recouvre(screen, surface);
            } catch (Throwable e) {
                echec(e);
            }
        });
        Courses.init();
        KeyBindingHelper.registerKeyBinding(EcranMagasin.RECETTE);
        KeyBindingHelper.registerKeyBinding(EcranMagasin.USAGE);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.screen instanceof TitleScreen) Liens.tick();
            if (mc.screen == null && mc.level != null) arrivee = false;
        });
    }

    private static Surface pour(Minecraft mc, Screen screen) {
        if (screen.getClass() == TitleScreen.class) {
            arrivee = quitte = false;
            Nouveautes.lis();
            PageColonne p = new PageColonne("La Papeterie", () -> "Bienvenue, ", () -> mc.getUser().getName())
                    .principal("jouer", "Rejoindre la ville", () -> { Liens.arrete(); Liens.rejoindre(screen); });
            if (Files.exists(SOLO)) p.entree("general", "Solo (test)", null, () -> mc.setScreen(new SelectWorldScreen(screen)));
            p.entree("nouveautes", "Nouveautés", Nouveautes::pastille, () -> mc.setScreen(Nouveautes.ecran(screen)))
                    .entree("options", "Options", null, () -> mc.setScreen(new EcranOptions(screen)))
                    .entree("site", "Site web", null, Liens::site)
                    .entree("discord", "Discord", null, Liens::discord)
                    .entree("quitter", "Quitter le jeu", null, mc::stop)
                    .joueurs(Liens::joueurs);
            return new Surface(p, Surface.Fond.RIEN);
        }
        if (screen instanceof ConnectScreen c) {
            arrivee = true;
            return new Surface(new PageColonne("En route", () -> c.status.getString(), null).attente()
                    .entree("retour", "Annuler", null, () -> { for (GuiEventListener b : c.children()) if (b instanceof Button x) { x.onPress(); return; } }), Surface.Fond.VILLE);
        }
        if (screen instanceof ReceivingLevelScreen && arrivee)
            return new Surface(new PageColonne("En route", () -> "Arrivée en ville…", null).attente(), Surface.Fond.VILLE);
        if ((screen instanceof ProgressScreen || screen instanceof GenericDirtMessageScreen) && (arrivee || quitte)) // chargement du monde, puis départ
            return new Surface(new PageColonne(quitte ? "À bientôt" : "En route", () -> quitte ? "Retour à l’accueil…" : "Arrivée en ville…", null).attente(), Surface.Fond.VILLE);
        if (screen.getClass() == DisconnectedScreen.class) {
            DisconnectedScreen d = (DisconnectedScreen) screen;
            PageColonne p = new PageColonne("Déconnecté", () -> ChatFormatting.stripFormatting(d.reason.getString()), null)
                    .principal("jouer", "Réessayer", () -> Liens.rejoindre(new TitleScreen()));
            // lien envoyé par le serveur (téléchargement du launcher) : confirmé avant d'ouvrir, comme dans le chat
            String lien = d.reason.visit((style, texte) -> style.getClickEvent() != null && style.getClickEvent().getAction() == ClickEvent.Action.OPEN_URL
                    ? Optional.of(style.getClickEvent().getValue()) : Optional.<String>empty(), Style.EMPTY).orElse(null);
            if (lien != null && lien.startsWith("https://"))
                p.entree("site", lien.substring(8), null, () -> ConfirmLinkScreen.confirmLinkNow(lien, screen, true));
            p.entree("retour", "Menu principal", null, () -> mc.setScreen(new TitleScreen()));
            return new Surface(p, Surface.Fond.VILLE);
        }
        return null;
    }

    private static void recouvre(Screen screen, Surface s) {
        ScreenEvents.afterRender(screen).register((x, g, mx, my, dt) -> { if (!casse) s.dessine(g, mx, my); });
        ScreenMouseEvents.allowMouseClick(screen).register((x, mx, my, b) -> casse || !(s.clic(mx, my, b) | s.opaque()));
        ScreenMouseEvents.allowMouseRelease(screen).register((x, mx, my, b) -> casse || !s.lache());
        ScreenKeyboardEvents.allowKeyPress(screen).register((x, code, scan, mods) -> casse || !(s.touche(code, scan, mods) | s.opaque()));
    }

    /** Appelé à chaque changement d'écran (voir MenuMinecraftMixin). */
    public static Screen remplace(Screen s) {
        if (s != null && (s.getClass() == CreativeModeInventoryScreen.class || s.getClass() == InventoryScreen.class || s.getClass() == CraftingScreen.class)) return EcranMagasin.pour(s);
        if (casse || s == null) return s;
        if (s.getClass() == PauseScreen.class && ((PauseScreen) s).showPauseMenu) return new EcranPause();
        if (s.getClass() == OptionsScreen.class) return new EcranOptions(((OptionsScreen) s).lastScreen);
        if (s.getClass() == JoinMultiplayerScreen.class && quitte) {
            quitte = false;
            return new TitleScreen();
        }
        return s;
    }

    /** Une erreur dans nos menus : ceux de Minecraft reprennent la main, sans fermer le jeu. */
    static void echec(Throwable e) {
        if (casse) return;
        casse = true;
        LogUtils.getLogger().error("Menus de La Papeterie désactivés", e);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.level != null && mc.player != null) mc.setScreen(new PauseScreen(true));
            else if (!(mc.screen instanceof ConnectScreen)) mc.setScreen(new TitleScreen());
        });
    }

    /** Boutons simples : la mise en page du modpack cache ceux de Minecraft sur l'écran titre. */
    private static void secours(Minecraft mc, Screen s) {
        int y = s.height / 2 - 36;
        Screens.getButtons(s).add(Button.builder(Component.literal("Rejoindre la ville"), b -> Liens.rejoindre(s)).bounds(20, y, 160, 20).build());
        Screens.getButtons(s).add(Button.builder(Component.literal("Options"), b -> mc.setScreen(new OptionsScreen(s, mc.options))).bounds(20, y + 24, 160, 20).build());
        Screens.getButtons(s).add(Button.builder(Component.literal("Quitter le jeu"), b -> mc.stop()).bounds(20, y + 48, 160, 20).build());
    }
}
