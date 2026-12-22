package com.persomanager.client;

import com.persomanager.CharacterData;
import net.minecraft.client.gui.GuiGraphics;

/** Remplace la vignette du jeu : même tête, dessinée sans carte graphique. */
final class HeadPreview {
    static void render(GuiGraphics g, float cx, float cy, float size, CharacterData d, long slot, float yaw, int focus) { ApercuEcrans.head(cx, cy, size, d, yaw, focus); }
}
