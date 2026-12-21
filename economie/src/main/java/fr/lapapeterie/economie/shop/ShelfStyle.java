package fr.lapapeterie.economie.shop;

import fr.lapapeterie.economie.block.FridgeBlock;
import fr.lapapeterie.economie.block.ShelfBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Modèles de présentoir : nombre de niveaux et hauteur (en pixels) du dessus de chaque planche. */
public enum ShelfStyle {
    /** Étagère en bois, 2 niveaux. */
    ETAGERE(16, 1, 8.5F),
    /** Gondole de supermarché blanche, 3 niveaux. */
    GONDOLE(16, 1, 6, 11),
    /** Rayonnage mural à montants, 3 niveaux. */
    MURALE(16, 1, 6, 11),
    /** Portant à vêtements (1,5 bloc) : chaussures en bas, vêtements suspendus à la barre. */
    DRESSING(24, 2, 9),
    /** Frigo vitré (2 blocs), 4 clayettes. */
    FRIGO(32, 1.5F, 9, 16.5F, 24),
    /** Étal à paniers pour fruits et légumes : un rang de paniers devant, un rang plus haut derrière. */
    ETAL(16, 4, 10);

    private final float height;
    private final float[] bases;

    ShelfStyle(float height, float... bases) {
        this.height = height;
        this.bases = bases;
    }

    public static ShelfStyle of(BlockState state) {
        if (state.getBlock() instanceof ShelfBlock shelf) {
            return shelf.style();
        }
        return state.getBlock() instanceof FridgeBlock ? FRIGO : ETAGERE;
    }

    /** Hauteur du meuble, en blocs. */
    public float height() {
        return height / 16F;
    }

    public int levels() {
        return bases.length;
    }

    public int slots() {
        return bases.length * 3;
    }

    /** Hauteur (en blocs) de la planche du niveau. */
    public float base(int level) {
        return bases[level] / 16F;
    }

    /** Niveau supérieur suspendu (portant). */
    public boolean hanging(int level) {
        return this == DRESSING && level == 1;
    }

    /** Centre (profondeur, vers l'avant positif) des articles du niveau. */
    public float depth(int level) {
        return this == ETAL ? (level == 0 ? 0.2F : -0.2F) : 0;
    }

    /** Écart en profondeur entre les rangées d'articles. */
    public float depthStep() {
        return this == ETAL ? 0.11F : 0.25F;
    }

    /** Hauteur du texte du prix. */
    public float stripY(int level) {
        if (hanging(level)) {
            return 23.4F / 16;
        }
        if (this == ETAL) {
            return (level == 0 ? 7.0F : 13.0F) / 16;
        }
        // haut du texte : réglette centrée ~0,35 px sous la planche, demi-hauteur des chiffres 0,0175
        return base(level) - 0.35F / 16 + 0.0175F;
    }

    /** Profondeur du texte du prix (face avant de la réglette). */
    public float stripZ(int level) {
        if (this == ETAL) {
            return level == 0 ? 0.408F : 0.0015F;
        }
        return 0.3895F;
    }

    /** Niveau correspondant à une hauteur dans le meuble. */
    public int levelAt(double y) {
        if (this == DRESSING) {
            return y >= 0.6 ? 1 : 0;
        }
        int level = 0;
        for (int i = 1; i < bases.length; i++) {
            if (y >= base(i) - 0.04) {
                level = i;
            }
        }
        return level;
    }
}
