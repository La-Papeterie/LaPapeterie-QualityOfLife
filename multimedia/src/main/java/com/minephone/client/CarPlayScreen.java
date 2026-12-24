package com.minephone.client;

import com.minephone.client.gui.Ui;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * CarPlay en grand sur le côté, à la souris. Le jeu continue et MTS lit le clavier lui-même : on conduit pendant ce temps.
 * Échap, clic droit ou clic hors du panneau : retour à la route.
 */
public final class CarPlayScreen extends Screen {
    private final long ouvert = System.currentTimeMillis();
    private final Runnable retour;
    private float px, py, pw, ph;

    /** @param retour remet le regard du conducteur sur la route */
    public CarPlayScreen(Runnable retour) {
        super(Component.literal("CarPlay"));
        this.retour = retour;
    }

    private void place() {
        pw = Math.min(width * .47f, (height * .62f) * CarPlay.forme());
        ph = pw / CarPlay.forme();
        float k = Math.min(1, (System.currentTimeMillis() - ouvert) / 180f), f = 1 - (1 - k) * (1 - k) * (1 - k);
        px = width - (pw + 12) * f;
        py = (height - ph) * .55f;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (CarPlay.voiture() == null) {
            onClose();
            return;
        }
        place();
        for (int i = 5; i > 0; i--) Ui.round(g, px - 5 - i, py - 5 - i + 2, pw + 10 + 2 * i, ph + 10 + 2 * i, 9 + i, 0x14000000, 0x14000000);
        Ui.round(g, px - 5, py - 5, pw + 10, ph + 10, 9, 0xFF2B2D33, 0xFF101114);
        Ui.round(g, px - 4, py - 4, pw + 8, ph + 8, 8, 0xFF050506, 0xFF050506);
        g.flush();
        RenderSystem.disableBlend();
        g.pose().pushPose();
        g.pose().translate(px, py, 0);
        g.pose().scale(pw / 256f, ph / 256f, 1);
        // image de rendu : première ligne en bas
        g.blit(CarPlay.TEX, 0, 0, 256, 256, 0, 256, 256, -256, 256, 256);
        g.pose().popPose();
        RenderSystem.enableBlend();
        g.drawCenteredString(font, CarPlay.ecrit() ? "Entrée : valider   Échap : retour à la route" : "Échap : retour à la route", (int) (px + pw / 2), (int) (py + ph + 9), 0xB0FFFFFF);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 1 || mx < px - 5 || my < py - 5 || my > py + ph + 5) onClose();
        else CarPlay.clic((mx - px) / pw * CarPlay.H * CarPlay.forme(), (my - py) / ph * CarPlay.H);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        CarPlay.molette((mx - px) / pw * CarPlay.H * CarPlay.forme(), d);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        CarPlay.glisse((mx - px) / pw * CarPlay.H * CarPlay.forme());
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        CarPlay.lache();
        return true;
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (k == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return CarPlay.touche(k, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        return CarPlay.lettre(c);
    }

    @Override
    public void removed() {
        CarPlay.lache();
        CarPlay.ferme();
        retour.run();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
