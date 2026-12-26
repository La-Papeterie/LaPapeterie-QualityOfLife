package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.pc.Navigateur;
import com.minephone.client.pc.Vitre;
import net.minecraft.client.gui.GuiGraphics;

/** Internet du téléphone : le même navigateur et les mêmes sites que l'ordinateur (sans Google ni Chromium). */
public class IntranetApp extends App {
    private Navigateur nav;
    private Vitre vitre;
    private String start = "";

    @Override public void open(String arg) { start = arg; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (nav == null) {
            nav = new Navigateur(start, true);
            vitre = new Vitre(nav);
        }
        nav.enLigne(ClientPhone.internet());
        nav.tic();
        g.fill(x, y, x + w, y + h, 0xFFF7F8FB);
        vitre.rend(g, x, y + TOP, w, h - TOP - 10, mx, my);
    }

    /** Appelé par l'écran du téléphone avant ses propres zones cliquables. */
    public boolean click(double mx, double my) {
        if (nav == null || my < y + TOP || my > y + h - 10) return false;
        vitre.clic(mx, my, 0);
        vitre.lache(mx, my, 0);
        return true;
    }

    @Override public boolean key(int key, int scan, int mods) { return nav != null && nav.foyer != null && nav.foyer.key(key); }
    @Override public boolean chr(char c) { return nav != null && nav.foyer != null && nav.foyer.chr(c); }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (nav != null) vitre.molette(mx, my, d);
        return true;
    }

    @Override public boolean lightStatus() { return false; }
}
