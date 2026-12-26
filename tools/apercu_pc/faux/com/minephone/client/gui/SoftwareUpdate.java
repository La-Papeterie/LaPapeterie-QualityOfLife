package com.minephone.client.gui;

/** Pour l'aperçu : jamais de mise à jour. */
public final class SoftwareUpdate {
    public static SoftwareUpdate pending(String id, String name, int accent) { return null; }
    public boolean done() { return true; }
    public void render(net.minecraft.client.gui.GuiGraphics g, int w, int h, int mx, int my) {}
    public void click(double mx, double my, int w, int h) {}
    public void scroll(double d) {}
}
