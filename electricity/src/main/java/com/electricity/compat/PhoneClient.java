package com.electricity.compat;

import com.electricity.ElectricityMod;
import com.electricity.client.Paint;
import com.minephone.client.gui.Apps;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Ajoute l'appli d'éclairage au téléphone de Quality of Life. À n'appeler que si son module Multimédia est présent. */
public final class PhoneClient {
    public static final String ID = "ambiance";

    private PhoneClient() {}

    public static void init() {
        try {
            Apps.ALL.put(ID, new Apps.Info(ID, "Ambiance", "La Papeterie", "Toutes les ampoules connectées à ta box : pièces, couleurs, intensité et scènes.", "Maison", 12.4F, false, LightsApp::new));
        } catch (LinkageError | RuntimeException e) {
            ElectricityMod.LOGGER.warn("Appli d'éclairage non ajoutée : ce téléphone n'est pas compatible ({})", e.toString());
        }
    }

    public static void receive(CompoundTag t) { LightsApp.receive(t); }

    /** Dessine l'icône de l'appli ; faux pour les autres. */
    public static boolean icon(GuiGraphics g, String id, int x, int y, int s) {
        if (!ID.equals(id)) return false;
        Paint.image(g, "app_ambiance", x, y, s, s, 0xFFFFFFFF);
        return true;
    }
}
