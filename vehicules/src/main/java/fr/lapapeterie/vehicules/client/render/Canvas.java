package fr.lapapeterie.vehicules.client.render;

/**
 * Surface de dessin en unités de bloc (X vers la droite, Y vers le haut, Z vers l'observateur).
 * Ne dépend pas de Minecraft : les dessins peuvent aussi être rendus hors du jeu.
 */
public interface Canvas {
    void rect(float x1, float y1, float x2, float y2, float z, int argb, boolean glow);

    void box(float x1, float y1, float z1, float x2, float y2, float z2, int argb);

    /** Texte ancré en haut (y), hauteur {@code size} blocs ; align 0 = gauche, 1 = centré, 2 = droite. */
    void text(String text, float x, float y, float z, float size, int rgb, int align);

    /** Largeur du texte pour une hauteur de 1 bloc. */
    float textWidth(String text);

    /** Taille de texte pour que le texte tienne dans la largeur donnée. */
    default float fit(String text, float maxWidth, float maxSize) {
        float width = textWidth(text);
        return width <= 0 ? maxSize : Math.max(0.01F, Math.min(maxSize, maxWidth / width));
    }

    /** Coupe le texte pour qu'il tienne dans la largeur à cette taille. */
    default String cut(String text, float maxWidth, float size) {
        String s = text;
        while (!s.isEmpty() && textWidth(s) * size > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    static int shade(int argb, float factor) {
        int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((argb & 0xFF) * factor));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Cadre creux (4 bandes) autour d'un rectangle. */
    default void frame(float x1, float y1, float x2, float y2, float z, float t, int argb) {
        rect(x1, y2 - t, x2, y2, z, shade(argb, 1.25F), false);
        rect(x1, y1, x2, y1 + t, z, shade(argb, 0.7F), false);
        rect(x1, y1 + t, x1 + t, y2 - t, z, argb, false);
        rect(x2 - t, y1 + t, x2, y2 - t, z, shade(argb, 0.85F), false);
    }
}
