package fr.lapapeterie.qualityoflife.client.menu;

import fr.lapapeterie.qualityoflife.client.menu.ui.PageColonne;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;

/** Menu Échap. Reste un PauseScreen : les autres mods le reconnaissent, et la déconnexion passe par le bouton d'origine. */
final class EcranPause extends PauseScreen {
    private final Surface surface;
    private Button quitter;

    EcranPause() {
        super(true);
        PageColonne p = new PageColonne("Pause", () -> minecraft != null && minecraft.isPaused() ? "Le temps est arrêté" : "La ville continue sans vous", null)
                .principal("jouer", "Reprendre", this::onClose)
                .entree("nouveautes", "Nouveautés", Nouveautes::pastille, () -> minecraft.setScreen(Nouveautes.ecran(this)))
                .entree("options", "Options", null, () -> minecraft.setScreen(new EcranOptions(this)))
                .entree("discord", "Discord", null, Liens::discord)
                .entree("quitter", "Quitter la ville", null, this::quitte);
        p.joueurs(() -> minecraft.getConnection() == null ? 0 : minecraft.getConnection().getOnlinePlayers().size());
        surface = new Surface(p, Surface.Fond.JEU);
    }

    @Override
    protected void init() {
        Menus.quitte = false;
        super.init();
        quitter = disconnectButton;
        clearWidgets();
    }

    private void quitte() {
        Menus.quitte = true;
        if (quitter != null) quitter.onPress();
    }

    @Override public void onClose() {
        minecraft.setScreen(null);
        minecraft.mouseHandler.grabMouse();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float dt) { surface.dessine(g, mx, my); }

    @Override public boolean mouseClicked(double x, double y, int b) { return surface.clic(x, y, b); }

    @Override public boolean mouseReleased(double x, double y, int b) { return surface.lache(); }

    @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) { return surface.glisse(x); }

    @Override public boolean mouseScrolled(double x, double y, double d) { return surface.molette(d); }

    @Override
    public boolean keyPressed(int code, int scan, int mods) {
        if (surface.touche(code, scan, mods)) return true;
        if (code != 256) return false;
        onClose();
        return true;
    }

    @Override public void removed() { Flou.libere(); }
}
