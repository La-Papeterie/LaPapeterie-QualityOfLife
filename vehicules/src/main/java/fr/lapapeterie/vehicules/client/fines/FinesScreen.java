package fr.lapapeterie.vehicules.client.fines;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Écran /amendes : les mêmes fonctions que l'appli du téléphone, sans téléphone. */
public class FinesScreen extends Screen {
    private static final int WIDTH = 240;
    private static final int HEIGHT = 300;

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final FinesView view = new FinesView();
    private final List<Hit> hits = new ArrayList<>();
    private int left;
    private int top;

    public FinesScreen() {
        super(Component.literal("Amendes"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(4, (height - HEIGHT) / 2);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 3, top - 3, left + WIDTH + 3, top + panelHeight() + 3, 0xFF1C1C1E);
        hits.clear();
        view.render(graphics, font, left, top, WIDTH, panelHeight(), (x, y, w, h, action) -> hits.add(new Hit(x, y, w, h, action)));
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int panelHeight() {
        return Math.min(HEIGHT, height - 8);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (mouseX >= hit.x() && mouseX < hit.x() + hit.w() && mouseY >= hit.y() && mouseY < hit.y() + hit.h()) {
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        view.scroll(delta);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // Échap
            if (view.back()) {
                return true;
            }
            onClose();
            return true;
        }
        return view.keyPressed(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return view.charTyped(codePoint) || super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
