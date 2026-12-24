package com.minephone.sante.client;

import com.minephone.MinePhone;
import com.mojang.blaze3d.platform.Window;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Ce que voit un joueur inconscient : la vue se brouille, le temps restant, l'appel au 15 et l'abandon. */
public class InconscientScreen extends Screen {
    private Ui ui;
    private long image;
    private boolean arrete;

    public InconscientScreen() {
        super(Component.literal("Inconscient"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (k == GLFW.GLFW_KEY_ESCAPE) minecraft.setScreen(new PauseScreen(true));
        else if (minecraft.options.keyChat.matches(k, scan)) minecraft.execute(() -> minecraft.setScreen(new ChatScreen("")));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double k = minecraft.getWindow().getGuiScale();
        return b == 0 && ui != null && ui.clic((float) (mx * k), (float) (my * k));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        return ui != null && ui.lache();
    }

    static String temps(int ticks) {
        int s = (ticks + 19) / 20;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (arrete) { // sans la police : l'essentiel reste lisible, et les touches marchent
            g.fill(0, 0, width, height, 0xC0000000);
            g.drawCenteredString(font, "Tu es inconscient · " + temps(ClientSante.ko), width / 2, height / 2, 0xFFFFFFFF);
            return;
        }
        try {
            Toile t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long n = System.nanoTime();
            float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
            image = n;
            Window w = minecraft.getWindow();
            ui.debut(w.getWidth(), w.getHeight(), (float) (mouseX * w.getGuiScale()), (float) (mouseY * w.getGuiScale()), dt);
            float souffle = .5f + .5f * (float) Math.sin(n / 1e9 * 1.15), cx = t.w / 2, y = t.h * .4f;
            t.rect(0, 0, t.w + 1, t.h + 1, Toile.voile(0xFF05060A, .5f + .22f * souffle));
            int bord = Toile.voile(0xFF2A0406, .85f);
            float b = 220 + 60 * souffle;
            t.degrade(0, 0, t.w + 1, b, bord, 0, 0, bord);
            t.degrade(0, t.h - b, t.w + 1, b + 1, 0, bord, bord, 0);
            t.centre("Tu es inconscient", cx, y, 64, 600, 0xFFFFFFFF);
            t.centre(temps(ClientSante.ko), cx, y + 84, 46, 600, ClientSante.ko < 1200 ? 0xFFFF7A6B : Ui.OR);
            t.centre(ClientSante.appel ? "Le SAMU est prévenu : ne bouge pas, on vient te chercher"
                    : ClientSante.secours ? "Des soignants sont en service" : "Aucun soignant en service : n'importe qui peut te ranimer", cx, y + 140, 24, 400, 0xD8FFFFFF);
            float bw = 340, by = y + 200;
            boolean peut = ClientSante.abandon == 0;
            ui.bouton("appel", ClientSante.appel ? "Appel envoyé" : "Appeler le 15", cx - bw - 12, by, bw, 66, !ClientSante.appel,
                    ClientSante.appel ? () -> {} : () -> ClientSante.envoie("sante_appel", null, ""));
            ui.bouton("abandon", peut ? "Abandonner" : "Abandonner (" + temps(ClientSante.abandon) + ")", cx + 12, by, bw, 66, false,
                    peut ? () -> ClientSante.envoie("sante_abandon", null, "") : null);
            t.centre("Abandonner te fait mourir : tu réapparais, tes affaires restent ici", cx, by + 104, 19, 400, 0x90FFFFFF);
            Rendu.envoie(g, t);
        } catch (Exception x) {
            arrete = true;
            MinePhone.LOGGER.error("Écran inconscient", x);
        }
    }
}
