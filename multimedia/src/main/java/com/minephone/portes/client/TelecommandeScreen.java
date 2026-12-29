package com.minephone.portes.client;

import com.minephone.MinePhone;
import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import com.minephone.portes.TelecommandeItem;
import com.minephone.portes.Telecommandes;
import com.mojang.blaze3d.platform.Window;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Portes de la télécommande tenue en main : ouvrir, choisir celle du clic droit, renommer, retirer. */
public class TelecommandeScreen extends Screen {
    private Ui ui;
    private long image;
    /** Ligne dont on tape le nom, ou -1 ; ligne dont on demande confirmation, ou -1. */
    private int saisie = -1, sur = -1;
    private String nom = "";

    public TelecommandeScreen() {
        super(Component.literal("Télécommande"));
    }

    private static void envoie(String a, int i, String nom) {
        CompoundTag t = ClientPhone.action(a);
        t.putInt("i", i);
        t.putString("nom", nom);
        Net.toServer(t);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void valide() {
        if (saisie >= 0 && !nom.isBlank()) envoie("porte_nom", saisie, nom);
        saisie = -1;
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (saisie >= 0) {
            if (k == GLFW.GLFW_KEY_BACKSPACE && !nom.isEmpty()) nom = nom.substring(0, nom.length() - 1);
            else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) valide();
            else if (k == GLFW.GLFW_KEY_ESCAPE) saisie = -1;
            return true;
        }
        if (!minecraft.options.keyInventory.matches(k, scan)) return super.keyPressed(k, scan, mods);
        onClose();
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (saisie < 0 || c < ' ' || c == '§' || nom.length() >= 32) return false;
        nom += c;
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double k = minecraft.getWindow().getGuiScale();
        if (b != 0 || ui == null) return false;
        int avant = saisie;
        boolean r = ui.clic((float) (mx * k), (float) (my * k));
        if (avant >= 0 && avant == saisie) valide();
        return r;
    }

    @Override public boolean mouseReleased(double mx, double my, int b) { return ui != null && ui.lache(); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        ItemStack s = TelecommandeItem.tenue(minecraft.player);
        if (s.isEmpty()) {
            onClose();
            return;
        }
        try {
            dessine(g, mouseX, mouseY, s);
        } catch (Exception x) {
            MinePhone.LOGGER.error("Écran de la télécommande", x);
            minecraft.execute(this::onClose);
        }
    }

    private void dessine(GuiGraphics g, int mouseX, int mouseY, ItemStack s) throws Exception {
        Toile t = Rendu.toile();
        if (ui == null) ui = new Ui(t);
        long n = System.nanoTime();
        float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
        image = n;
        Window win = minecraft.getWindow();
        ui.debut(win.getWidth(), win.getHeight(), (float) (mouseX * win.getGuiScale()), (float) (mouseY * win.getGuiScale()), dt);
        ListTag l = TelecommandeItem.portes(s);
        if (saisie >= l.size()) saisie = -1;
        if (sur >= l.size()) sur = -1;
        int choix = TelecommandeItem.choix(s);
        float w = 760, h = 190 + Math.max(1, l.size()) * 78 + (l.isEmpty() ? 0 : 70), x = (t.w - w) / 2, y = (t.h - h) / 2;
        t.ombre(x, y + 10, w, h, 26, 40, 0x90000000);
        t.rond(x, y, w, h, 26, 0xF4141823);
        x += 34;
        w -= 68;
        t.texte("Télécommande", x, y + 48, 34, 600, 0xFFFFFFFF);
        t.droite(l.size() + " / " + Telecommandes.MAX, x + w, y + 48, 22, 500, 0x90FFFFFF);
        t.texte("Le clic droit ouvre la porte cochée. Portée : " + Telecommandes.PORTEE + " blocs.", x, y + 86, 19, 400, 0xA0FFFFFF);
        y += 116;
        if (l.isEmpty()) t.texte("Accroupis-toi et fais un clic droit sur une porte, un portail ou un garage.", x, y + 30, 20, 400, 0xC0FFFFFF);
        String dim = minecraft.level.dimension().location().toString();
        for (int i = 0; i < l.size(); i++) {
            int k = i;
            CompoundTag c = l.getCompound(i);
            float ly = y + i * 78, a = ui.anim("l" + i, ui.zone("l" + i, x - 10, ly, w - 200, 68, () -> envoie("porte_choix", k, "")));
            t.rond(x - 10, ly, w + 20, 68, 14, i == choix ? 0x2E3B82F6 : Toile.voile(0xFFFFFFFF, .04f + .05f * a));
            t.disque(x + 18, ly + 34, 11, 0x60FFFFFF);
            t.disque(x + 18, ly + 34, 9, 0xFF141823);
            if (i == choix) t.disque(x + 18, ly + 34, 6, 0xFF3B82F6);
            boolean ici = c.getString("dim").equals(dim);
            int d = (int) Math.sqrt(BlockPos.of(c.getLong("p")).distSqr(minecraft.player.blockPosition()));
            boolean portee = ici && d <= Telecommandes.PORTEE;
            float tw = w - 330;
            if (saisie == i) {
                t.rond(x + 44, ly + 12, tw, 44, 10, 0xFF0B0F18);
                t.entre(x + 50, ly + 12, tw - 12, 44);
                float fin = t.texte(nom, x + 56, ly + 34, 22, 500, 0xFFFFFFFF);
                if (ui.temps % 1 < .55f) t.rect((nom.isEmpty() ? x + 56 : fin) + 1, ly + 22, 2, 24, 0xFF3B82F6);
                t.sort();
            } else {
                t.texte(t.coupe(c.getString("n"), 22, 600, tw), x + 46, ly + 24, 22, 600, 0xFFFFFFFF);
                t.texte(portee ? "à " + d + " blocs" : "hors de portée", x + 46, ly + 49, 17, 400, portee ? 0xFF7FD6A0 : 0x80FFFFFF);
            }
            ui.bouton("o" + i, "Ouvrir", x + w - 262, ly + 10, 122, 48, true, portee ? () -> envoie("porte_ouvre", k, "") : null);
            ui.rondIcone("n" + i, "document", x + w - 100, ly + 34, 22, 0xFFFFFFFF, () -> {
                saisie = k;
                nom = c.getString("n");
            });
            ui.rondIcone("r" + i, "poubelle", x + w - 40, ly + 34, 22, 0xFFFF9B9B, () -> {
                envoie("porte_retire", k, "");
                sur = saisie = -1;
            });
        }
        if (!l.isEmpty()) {
            float by = y + l.size() * 78 + 14;
            boolean conf = sur == choix;
            ui.bouton("oublie", conf ? "Sûr ? Aucune télécommande n'ouvrira plus cette porte" : "Télécommande perdue : tout oublier pour « " + t.coupe(l.getCompound(choix).getString("n"), 21, 600, 240) + " »",
                    x, by, w, 52, false, () -> {
                        if (conf) envoie("porte_oublie", choix, "");
                        sur = conf ? -1 : choix;
                    });
        }
        Rendu.envoie(g, t);
    }
}
