package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.Reseau;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.awt.Color;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;

/** Établi de peinture : on règle sa couleur, puis on la met en pot. */
final class CouleurScreen extends Screen {
    private static final int[] NUANCIER = {0xF2F0EB, 0xE4DDCF, 0xD8B7A5, 0xC9704B, 0x9C3F3A, 0xF1D59B, 0xE0A93B, 0xA9B79A, 0x5F7C6D, 0x2F4F45, 0xB8CFCB, 0x5E8C86,
            0x9CC4DE, 0x4A7396, 0x24384F, 0xC9B8D8, 0x7A5C86, 0xE7C3C9, 0xB6848C, 0xCBB994, 0x8C7458, 0x9A9FA6, 0x4C5158, 0x1E2126};
    private static float h = .42f, s = .24f, v = .6f;
    private final BlockPos pos;
    private Ui ui;
    private long image;
    private boolean arrete;

    CouleurScreen(BlockPos pos) {
        super(Component.literal("Établi de peinture"));
        this.pos = pos;
    }

    private static int hsv(float h, float s, float v) {
        return Color.HSBtoRGB(Math.min(h, .9999f), s, v);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (arrete) return;
        try {
            Toile t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long now = System.nanoTime();
            var w = minecraft.getWindow();
            ui.debut(w.getWidth(), w.getHeight(), (float) (mouseX * w.getGuiScale()), (float) (mouseY * w.getGuiScale()), image == 0 ? 0 : (now - image) / 1e9f);
            image = now;
            float pw = 900, ph = 640, x = (t.w - pw) / 2, y = (t.h - ph) / 2;
            t.rect(0, 0, t.w, t.h, 0x70080A10);
            t.ombre(x, y + 10, pw, ph, 28, 36, 0xA0000000);
            t.rond(x, y, pw, ph, 28, 0xF8161B26, 0xF80A0D14);
            t.texte("Établi de peinture", x + 36, y + 48, 32, 600, Ui.BLANC);
            int c = hsv(h, s, v);
            // essai sur un pan de mur
            float ax = x + 36, ay = y + 92, aw = 330, ah = 420;
            t.rond(ax, ay, aw, ah, 18, c);
            t.degrade(ax + 18, ay, aw - 36, ah, 0x22FFFFFF, 0x00FFFFFF, 0x22000000, 0x10000000);
            boolean clair = v > .62f && s < .6f;
            t.centre(String.format("#%06X", c & 0xFFFFFF), ax + aw / 2, ay + ah - 34, 22, 600, clair ? 0xFF1C2230 : 0xFFFFFFFF);
            float cx = x + 402, cw = pw - 438, cy = y + 104;
            cy = regle(t, "Teinte", cx, cy, cw, h, 0, f -> h = f);
            cy = regle(t, "Intensité", cx, cy, cw, s, 1, f -> s = f);
            cy = regle(t, "Clarté", cx, cy, cw, v, 2, f -> v = f);
            t.texte("Nuancier", cx, cy + 8, 19, 600, Ui.CLAIR);
            cy += 30;
            for (int i = 0; i < NUANCIER.length; i++) {
                int k = NUANCIER[i];
                float px = cx + 22 + i % 12 * (cw - 44) / 11, py = cy + 20 + i / 12 * 46;
                float a = ui.anim("n" + i, ui.zone("n" + i, px - 20, py - 20, 40, 40, () -> {
                    float[] q = Color.RGBtoHSB(k >> 16 & 255, k >> 8 & 255, k & 255, null);
                    h = q[0];
                    s = q[1];
                    v = q[2];
                }));
                t.disque(px, py, 16 + 2 * a, 0xFF000000 | k);
            }
            boolean creatif = minecraft.player.getAbilities().instabuild, pot = creatif, dye = creatif;
            for (ItemStack it : minecraft.player.getInventory().items) {
                pot |= it.is(Mobilier.POT_VIDE);
                dye |= it.getItem() instanceof DyeItem;
            }
            float by = y + ph - 84;
            t.texte("Il faut 1 pot vide", cx, by - 30, 17, 400, pot ? Ui.VERT : Ui.ROUGE);
            t.texte("et 1 colorant, au choix", cx + 170, by - 30, 17, 400, dye ? Ui.VERT : Ui.ROUGE);
            ui.bouton("pot", "Mettre en pot", cx, by, cw, 54, true, pot && dye ? () -> ClientPlayNetworking.send(Reseau.COULEUR, Reseau.couleur(pos, hsv(h, s, v) & 0xFFFFFF)) : null);
            t.texte("Verse le pot dans un bac, trempe le rouleau, peins.", ax, y + ph - 58, 16, 400, Ui.GRIS);
            Rendu.envoie(g, t);
        } catch (Exception e) {
            arrete = true;
            Mobilier.LOG.error("Établi de peinture", e);
            minecraft.execute(this::onClose);
        }
    }

    private interface Pose { void a(float f); }

    private float regle(Toile t, String nom, float x, float y, float w, float val, int genre, Pose p) {
        t.texte(nom, x, y, 19, 600, Ui.CLAIR);
        int n = 24;
        float by = y + 20;
        for (int i = 0; i < n; i++) {
            float a = i / (float) n, b = (i + 1) / (float) n;
            int c0 = genre == 0 ? hsv(a, .8f, .9f) : genre == 1 ? hsv(h, a, v) : hsv(h, s, a), c1 = genre == 0 ? hsv(b, .8f, .9f) : genre == 1 ? hsv(h, b, v) : hsv(h, s, b);
            t.degrade(x + w * a, by, w / n + .6f, 22, c0, c0, c1, c1);
        }
        float a = ui.anim("r" + genre, ui.curseur("r" + genre, x - 8, by - 8, w + 16, 38, f -> p.a((float) Math.max(0, Math.min(1, f))), () -> {}));
        t.disque(x + w * val, by + 11, 15 + 2 * a, 0xFFFFFFFF);
        t.disque(x + w * val, by + 11, 11 + 2 * a, hsv(h, genre == 0 ? .8f : s, genre == 0 ? .9f : v));
        return y + 78;
    }

    private double k() {
        return minecraft.getWindow().getGuiScale();
    }

    @Override public boolean mouseClicked(double mx, double my, int b) { return b == 0 && ui != null && ui.clic((float) (mx * k()), (float) (my * k())); }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return ui != null && ui.glisse((float) (mx * k())); }
    @Override public boolean mouseReleased(double mx, double my, int b) { return ui != null && ui.lache(); }
    @Override public boolean isPauseScreen() { return false; }
}
