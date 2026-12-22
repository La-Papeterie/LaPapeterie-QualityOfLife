package fr.lapapeterie.qualityoflife.client.menu;

import net.minecraft.client.gui.screens.Screen;

/** Toutes les options du jeu dans un seul écran. */
final class EcranOptions extends EcranMenu {
    /** Catégorie rouverte la fois suivante, tant que le jeu tourne. */
    static int derniere;

    EcranOptions(Screen parent) {
        super("Options", parent);
        surface = new Surface(new Reglages(this), Surface.Fond.JEU);
    }

    @Override
    public void removed() {
        super.removed();
        minecraft.options.save();
    }
}
