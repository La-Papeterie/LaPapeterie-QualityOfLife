package fr.lapapeterie.mobilier.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Devant un miroir : on se voit de face, en vrai, dans la pièce. */
final class MiroirScreen extends Screen {
    private CameraType avant;

    MiroirScreen() {
        super(Component.literal("Miroir"));
    }

    @Override
    protected void init() {
        if (avant != null) return;
        avant = minecraft.options.getCameraType();
        minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
    }

    @Override
    public boolean mouseDragged(double x, double y, int b, double dx, double dy) {
        minecraft.player.turn(dx * 2, dy * 2);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int b) {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.drawCenteredString(font, "Glisse pour te tourner · Échap pour t'éloigner du miroir", width / 2, height - 24, 0xFFFFFF);
    }

    @Override
    public void removed() {
        minecraft.options.setCameraType(avant);
    }

    @Override public boolean isPauseScreen() { return false; }
}
