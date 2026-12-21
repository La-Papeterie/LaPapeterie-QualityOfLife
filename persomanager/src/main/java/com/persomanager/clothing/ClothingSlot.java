package com.persomanager.clothing;

/** Emplacements de vêtements (= emplacements Trinkets <groupe>/clothing), dans l'ordre du tableau CharacterData.worn. */
public enum ClothingSlot {
    HEAD("Tête", "head"), TOP("Haut", "chest"), LEGS("Bas", "legs"), FEET("Chaussures", "feet");

    public final String label;
    public final String curiosId;

    ClothingSlot(String label, String curiosId) {
        this.label = label;
        this.curiosId = curiosId;
    }
}
