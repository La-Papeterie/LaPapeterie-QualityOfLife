package com.electricity.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Écran dessiné sur une planche de taille fixe, mise à l'échelle de la fenêtre. Les zones cliquables se déclarent pendant le dessin. */
public abstract class Board extends Screen {
    protected static final int INK = 0xFFF2F4F7, SOFT = 0xFF9BA3AF, CARD = 0xF0202329, FIELD = 0xFF2C3038, ACCENT = 0xFF3D8BFF, GOOD = 0xFF35C46A, BAD = 0xFFFF4B3E, WARN = 0xFFFFB020;

    private record Hit(float x, float y, float w, float h, Consumer<float[]> action, boolean drag) {}

    private final float bw, bh;
    private final List<Hit> hits = new ArrayList<>();
    private Hit held;
    protected float scale = 1, left, top;
    /** Champ en cours de saisie, et ce qu'il devient une fois validé. */
    private String typing, value = "";
    private int limit;
    private Consumer<String> done;

    protected Board(String title, float w, float h) {
        super(Component.translatable(title));
        bw = w;
        bh = h;
    }

    protected abstract void paint(GuiGraphics g, float mx, float my);

    /** Molette ; dir > 0 vers le bas. */
    protected void wheel(float mx, float my, int dir) {}

    protected void hit(float x, float y, float w, float h, Runnable r) { hits.add(new Hit(x, y, w, h, p -> r.run(), false)); }

    /** Zone qui suit la souris tant que le bouton est tenu : reçoit la position dans la zone, de 0 à 1. */
    protected void slide(float x, float y, float w, float h, Consumer<float[]> r) { hits.add(new Hit(x, y, w, h, r, true)); }

    protected static boolean in(float mx, float my, float x, float y, float w, float h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    /** Champ de texte : un clic pour écrire, Entrée ou un clic ailleurs pour valider. */
    protected void field(GuiGraphics g, String id, String now, String hint, float x, float y, float w, float h, int max, Consumer<String> set) {
        boolean on = id.equals(typing);
        Paint.round(g, x, y, w, h, 5, on ? 0xFF3A414D : FIELD);
        if (on) Paint.round(g, x, y + h - 1.2F, w, 1.2F, 0.6F, ACCENT);
        String s = on ? value + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : " ") : now.isEmpty() ? hint : now;
        Paint.fit(g, s, x + 7, y + h / 2 - 4.5F, 1, w - 14, on || !now.isEmpty() ? INK : SOFT, 0);
        hit(x, y, w, h, () -> {
            typing = id;
            value = now;
            limit = max;
            done = set;
        });
    }

    private void validate() {
        if (typing == null) return;
        typing = null;
        done.accept(value.strip());
    }

    protected void button(GuiGraphics g, String label, float x, float y, float w, float h, int color, boolean hover, Runnable r) {
        Paint.round(g, x, y, w, h, 6, hover ? lighter(color) : color);
        Paint.fit(g, label, x + w / 2, y + h / 2 - 4.5F, 1, w - 8, INK, 1);
        hit(x, y, w, h, r);
    }

    protected static int lighter(int c) {
        int out = c & 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) out |= Math.min(255, (c >> s & 255) + 18) << s;
        return out;
    }

    protected void toggle(GuiGraphics g, float x, float y, boolean on, Runnable r) {
        Paint.round(g, x, y, 28, 16, 8, on ? GOOD : 0xFF4A505B);
        Paint.round(g, on ? x + 14 : x + 2, y + 2, 12, 12, 6, 0xFFFFFFFF);
        hit(x - 2, y - 2, 32, 20, r);
    }

    protected void slider(GuiGraphics g, float x, float y, float w, float v, Consumer<Float> set, int... colors) {
        Paint.round(g, x, y + 3, w, 6, 3, 0xFF3A404A);
        if (colors.length > 1) Paint.gradient(g, x + 3, y + 3, w - 6, 6, colors);
        else Paint.round(g, x, y + 3, Math.max(6, w * v), 6, 3, colors.length == 1 ? 0xFF000000 | colors[0] : ACCENT);
        Paint.round(g, x + (w - 12) * v, y, 12, 12, 6, 0xFFFFFFFF);
        slide(x - 4, y - 4, w + 8, 20, p -> set.accept(Math.max(0, Math.min(1, (p[0] * (w + 8) - 10) / (w - 12)))));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        scale = Math.min(1.6F, Math.min(width / (bw + 12), height / (bh + 12)));
        left = (width - bw * scale) / 2;
        top = (height - bh * scale) / 2;
        hits.clear();
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        paint(g, (mx - left) / scale, (my - top) / scale);
        g.pose().popPose();
    }

    private boolean run(Hit h, double mx, double my) {
        float x = (float) (mx - left) / scale, y = (float) (my - top) / scale;
        h.action.accept(new float[]{(x - h.x) / h.w, (y - h.y) / h.h});
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        float x = (float) (mx - left) / scale, y = (float) (my - top) / scale;
        validate();
        List<Hit> now = List.copyOf(hits);
        for (int i = now.size() - 1; i >= 0; i--) {
            Hit h = now.get(i);
            if (!in(x, y, h.x, h.y, h.w, h.h)) continue;
            if (h.drag) held = h;
            return run(h, mx, my);
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return held != null && run(held, mx, my); }

    /** Le bouton est relâché après un glissement : dernier moment pour envoyer la valeur. */
    protected void dropped() {}

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (held != null) {
            held = null;
            dropped();
        }
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        wheel((float) (mx - left) / scale, (float) (my - top) / scale, d < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (typing != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) validate();
            else if (key == GLFW.GLFW_KEY_ESCAPE) typing = null;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !value.isEmpty()) value = value.substring(0, value.length() - 1);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (typing == null) return false;
        if (value.length() < limit && c >= 32 && c != '§' && c != 127) value += c;
        return true;
    }

    @Override
    public void onClose() {
        validate();
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
}
