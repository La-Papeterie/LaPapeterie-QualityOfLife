package com.minephone.justice.client;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import com.mojang.blaze3d.platform.Window;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Menu de l'agent face à une personne menottée : escorte, fouille, véhicule, garde à vue. Le serveur vérifie tout. */
public class InterpellationScreen extends Screen {
    private static final String[] MOTIFS = {"Agression", "Vol", "Cambriolage", "Dégradation", "Outrage", "Trouble à l'ordre", "Conduite dangereuse"};
    private static final int[] MINUTES = {5, 10, 20};
    private final UUID id;
    private CompoundTag v;
    private Ui ui;
    private long image;
    private int ticks, motif, minutes;

    public InterpellationScreen(UUID id) {
        super(Component.literal("Interpellation"));
        this.id = id;
    }

    void recoit(CompoundTag t) {
        if (!t.getUUID("id").equals(id)) return;
        if (!t.getBoolean("menotte")) onClose();
        else v = t;
    }

    @Override
    public void tick() {
        if (ticks++ % 20 == 0) ClientJustice.envoie("justice_vue", id);
        if (v == null && ticks > 40) onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (!minecraft.options.keyInventory.matches(k, scan)) return super.keyPressed(k, scan, mods);
        onClose();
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

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (v == null) return;
        try {
            dessine(g, mouseX, mouseY);
        } catch (Exception x) {
            MinePhone.LOGGER.error("Écran d'interpellation", x);
            minecraft.execute(this::onClose);
        }
    }

    private void dessine(GuiGraphics g, int mouseX, int mouseY) throws Exception {
        Toile t = Rendu.toile();
        if (ui == null) ui = new Ui(t);
        long n = System.nanoTime();
        float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
        image = n;
        Window win = minecraft.getWindow();
        ui.debut(win.getWidth(), win.getHeight(), (float) (mouseX * win.getGuiScale()), (float) (mouseY * win.getGuiScale()), dt);
        boolean cellule = v.getBoolean("cellule");
        float w = 560, in = w - 68, bw = (in - 12) / 2, h = 130 + 3 * 72 + (cellule ? 250 : 60), x = t.w - w - 60, y = (t.h - h) / 2;
        t.ombre(x, y + 10, w, h, 26, 40, 0x90000000);
        t.rond(x, y, w, h, 26, 0xF0141823);
        x += 34;
        t.texte(t.coupe(v.getString("nom"), 36, 600, in), x, y + 50, 36, 600, 0xFFFFFFFF);
        int c = v.getInt("n");
        t.texte(c == 0 ? "Casier vierge" : c + (c > 1 ? " inscriptions" : " inscription") + " au casier", x, y + 90, 22, 400, c == 0 ? 0xFF7FD6A0 : 0xFFFFB36B);
        y += 124;
        List<Object[]> l = new ArrayList<>();
        boolean assis = v.getBoolean("assis");
        l.add(new Object[]{assis ? "Faire descendre" : v.getBoolean("escorte") ? "Arrêter l'escorte" : "Escorter", (Runnable) () -> {
            ClientJustice.envoie("justice_escorte", id);
            onClose();
        }});
        l.add(new Object[]{"Fouiller", (Runnable) () -> ClientJustice.envoie("justice_fouille", id)});
        l.add(new Object[]{"Installer dans le véhicule", v.getBoolean("vehicule") ? (Runnable) () -> ClientJustice.envoie("justice_vehicule", id) : null});
        l.add(new Object[]{"Retirer les menottes", (Runnable) () -> ClientJustice.envoie("justice_retire", id)});
        for (int i = 0; i < l.size(); i++)
            ui.bouton("a" + i, (String) l.get(i)[0], x + i % 2 * (bw + 12), y + i / 2 * 72, bw, 60, false, (Runnable) l.get(i)[1]);
        y += 156;
        if (!cellule) {
            t.texte("Garde à vue : amène-le devant une cellule", x, y + 24, 20, 400, 0x90FFFFFF);
            Rendu.envoie(g, t);
            return;
        }
        t.texte("Garde à vue", x, y + 12, 26, 600, 0xFFFFFFFF);
        t.droite("Reste dehors : il ressortira où tu es", x + in, y + 13, 17, 400, 0x90FFFFFF);
        ui.bouton("motif", "Motif : " + MOTIFS[motif], x, y + 40, in, 56, false, () -> motif = (motif + 1) % MOTIFS.length);
        float mw = (in - 24) / 3;
        for (int i = 0; i < 3; i++) {
            int k = i;
            ui.bouton("m" + i, MINUTES[i] + " min", x + i * (mw + 12), y + 108, mw, 56, minutes == i, () -> minutes = k);
        }
        ui.bouton("gav", "Placer en garde à vue", x, y + 176, in, 60, true, () -> {
            CompoundTag q = ClientJustice.action("justice_gav", id);
            q.putString("motif", MOTIFS[motif]);
            q.putInt("minutes", MINUTES[minutes]);
            Net.toServer(q);
            onClose();
        });
        Rendu.envoie(g, t);
    }
}
