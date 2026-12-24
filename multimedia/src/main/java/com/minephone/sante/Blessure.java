package com.minephone.sante;

import java.util.EnumSet;
import java.util.Set;

/** Blessures : nom, soin et durée avant de guérir toute seule. Sans classe de Minecraft (testé par BlessureTest). */
public enum Blessure {
    SAIGNEMENT("Saignement", "bandage", 3 * 60, 0xFFE0463A),
    FRACTURE("Fracture", "attelle", 10 * 60, 0xFFD9B26A),
    BRULURE("Brûlure", "pommade", 8 * 60, 0xFFEF8B3C);

    /** Points de vie perdus d'un coup (cumulés pour le feu) à partir desquels on se blesse. */
    public static final float SEUIL = 6;

    public final String nom, objet;
    /** Secondes avant guérison sans soin : seul en pleine nature, personne ne reste blessé pour toujours. */
    public final int duree, couleur;

    Blessure(String nom, String objet, int duree, int couleur) {
        this.nom = nom;
        this.objet = objet;
        this.duree = duree;
        this.couleur = couleur;
    }

    /** CHUTE : tombé de haut. ARME : lame, flèche, morsure. CHOC : explosion, accident de la route, objet lourd. FEU : perte cumulée. */
    public enum Cause {CHUTE, ARME, CHOC, FEU, AUTRE}

    public static Set<Blessure> de(Cause cause, float perte) {
        if (perte < SEUIL) return EnumSet.noneOf(Blessure.class);
        return switch (cause) {
            case CHUTE -> EnumSet.of(FRACTURE);
            case ARME -> EnumSet.of(SAIGNEMENT);
            case CHOC -> perte < SEUIL * 2 ? EnumSet.of(SAIGNEMENT) : EnumSet.of(SAIGNEMENT, FRACTURE);
            case FEU -> EnumSet.of(BRULURE);
            case AUTRE -> EnumSet.noneOf(Blessure.class);
        };
    }
}
