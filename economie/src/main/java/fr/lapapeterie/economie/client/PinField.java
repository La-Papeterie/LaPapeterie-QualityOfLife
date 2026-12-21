package fr.lapapeterie.economie.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Champ de saisie de code de carte : 4 chiffres, affichés masqués.
 * Utilisable par les autres mods de la suite (pompe, préfecture, amendes...).
 */
public final class PinField {
    private PinField() {}

    public static EditBox create(Font font, int x, int y, int width, int height, String hint) {
        EditBox box = new EditBox(font, x, y, width, height, Component.literal(hint));
        box.setMaxLength(4);
        box.setFilter(s -> s.chars().allMatch(Character::isDigit));
        box.setFormatter((text, start) -> FormattedCharSequence.forward("•".repeat(text.length()), Style.EMPTY));
        box.setHint(Component.literal(hint));
        return box;
    }
}
