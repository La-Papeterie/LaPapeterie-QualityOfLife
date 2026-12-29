package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.lapapeterie.vehicules.mts.CompteurChoix;
import fr.lapapeterie.vehicules.mts.Garage;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.CompteurPacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.guis.instances.GUIInstruments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Choix du compteur d'une voiture avec la clé d'Immersive Vehicles : celui de n'importe quelle marque, à l'écran et sur le tableau de bord. */
public final class CompteurScreen extends Screen {
    private static final int COLONNES = 3, ECART = 6, NOM = 11;

    private final EntityVehicleF_Physics voiture;
    private final Cadran[] apercus = new Cadran[CompteurChoix.STYLES.length];
    private int choisi, tl, th, x0, y0;

    private CompteurScreen(EntityVehicleF_Physics voiture) {
        super(Component.literal("Choisir le compteur"));
        this.voiture = voiture;
        choisi = CompteurChoix.numero(voiture);
        for (int i = 0; i < apercus.length; i++) {
            apercus[i] = new Cadran();
            apercus[i].exemple(i == 0 ? CompteurChoix.marque(voiture) : CompteurChoix.STYLES[i]);
        }
    }

    /** Remplace l'écran des instruments de MTS pour une voiture. Faux : à lui de s'ouvrir. */
    public static boolean ouvre(Object entite) {
        if (!(entite instanceof EntityVehicleF_Physics v) || !Garage.voiture(v.definition)) return false;
        Minecraft.getInstance().setScreen(new CompteurScreen(v));
        return true;
    }

    @Override
    protected void init() {
        int rangs = (apercus.length + COLONNES - 1) / COLONNES;
        th = Math.min(46, (height - 62) / rangs - NOM - ECART);
        tl = Math.min(th * CompteurArt.L / CompteurArt.H, (width - 20 - (COLONNES - 1) * ECART) / COLONNES);
        th = tl * CompteurArt.H / CompteurArt.L;
        x0 = (width - COLONNES * tl - (COLONNES - 1) * ECART) / 2;
        int haut = rangs * (th + NOM + ECART);
        y0 = Math.max(26, (height - haut - 28) / 2);
        int y = Math.min(height - 24, y0 + haut + 2);
        addRenderableWidget(Button.builder(Component.literal("Autres instruments"), b -> new GUIInstruments(voiture)).bounds(width / 2 - 124, y, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Terminer"), b -> onClose()).bounds(width / 2 + 4, y, 120, 20).build());
    }

    private int x(int i) {
        return x0 + i % COLONNES * (tl + ECART);
    }

    private int y(int i) {
        return y0 + i / COLONNES * (th + NOM + ECART);
    }

    private int vise(double mx, double my) {
        for (int i = 0; i < apercus.length; i++) if (mx >= x(i) && mx < x(i) + tl && my >= y(i) && my < y(i) + th + NOM) return i;
        return -1;
    }

    @Override
    public void tick() {
        if (!voiture.isValid || minecraft.player == null || MtsBridge.position(voiture).distanceToSqr(minecraft.player.position()) > 100) onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int bouton) {
        int i = bouton == 0 ? vise(mx, my) : -1;
        if (i < 0) return super.mouseClicked(mx, my, bouton);
        choisi = i;
        ModNetwork.sendToServer(new CompteurPacket(voiture.uniqueUUID, i));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, "Compteur — " + MtsBridge.modelName(voiture), width / 2, y0 - 16, 0xFFFFFF);
        int survol = vise(mx, my);
        float s = (float) minecraft.getWindow().getGuiScale(), px = tl * s / CompteurArt.L;
        for (int i = 0; i < apercus.length; i++) {
            int x = x(i), y = y(i), bord = i == choisi ? 0xFFEDBA61 : i == survol ? 0xFFB8C0C8 : 0xFF33383F;
            g.fill(x - 1, y - 1, x + tl + 1, y + th + 1, bord);
            g.fill(x, y, x + tl, y + th, 0xFF08090B);
            Cadran c = apercus[i];
            c.prepare(px);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(1 / s, 1 / s, 1);
            c.dessine(g, px);
            g.pose().popPose();
            g.drawString(font, i == 0 ? "D'origine (" + nom(CompteurChoix.marque(voiture)) + ")" : CompteurChoix.NOMS[i], x, y + th + 3, i == choisi ? 0xEDBA61 : 0xD5DAE0, false);
        }
        super.render(g, mx, my, pt);
    }

    private static String nom(String style) {
        for (int i = 1; i < CompteurChoix.STYLES.length; i++) if (CompteurChoix.STYLES[i].equals(style)) return CompteurChoix.NOMS[i];
        return style;
    }

    @Override
    public void removed() {
        for (Cadran c : apercus) c.ferme();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
