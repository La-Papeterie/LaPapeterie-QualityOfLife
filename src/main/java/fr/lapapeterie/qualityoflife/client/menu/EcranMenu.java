package fr.lapapeterie.qualityoflife.client.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Écran entier dessiné par une page (options, nouveautés). */
class EcranMenu extends Screen {
    protected Surface surface;
    protected final Screen parent;

    EcranMenu(String titre, Screen parent) { super(Component.literal(titre)); this.parent = parent; }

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

    @Override public boolean charTyped(char c, int mods) { return surface.caractere(c); }

    @Override public boolean isPauseScreen() { return true; }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void removed() {
        surface.ferme();
        Flou.libere();
    }
}
