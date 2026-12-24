package com.minephone.skills.client;

import static com.minephone.skills.client.HudDraw.*;

import fr.lapapeterie.qualityoflife.client.menu.EcranMagasin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** De l'inventaire d'origine au magasin, au style de l'inventaire. */
public final class BoutonRetour extends Button {
    public static final int LARGE = 104;

    public BoutonRetour(int x, int y, String nom) {
        super(x, y, LARGE, 18, Component.literal(nom), b -> EcranMagasin.retour(), DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        if (isHoveredOrFocused()) chosen(g, getX(), getY(), width, height, 7);
        else plate(g, getX(), getY(), width, height, 7, 0.98f);
        text(g, getMessage().getString(), getX() + width / 2f, getY() + 5.5f, 0.95f, isHoveredOrFocused() ? ENCRE : BLANC, 0.5f);
    }
}
