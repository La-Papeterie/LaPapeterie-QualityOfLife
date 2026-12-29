package fr.lapapeterie.vehicules.carburant;

import java.util.Locale;

/**
 * Ce qu'un véhicule accepte dans son réservoir, sans classe de Minecraft (voir RegleTest). Le moteur monté décide.
 * @param e85 converti à l'E85 : il n'accepte plus que lui ; sans effet si le moteur n'est pas à essence
 * @param sp98 sportive : pas de SP95. Le jeu n'a qu'un seul fluide « essence » : seule la pompe fait la différence
 */
public record Regle(Famille famille, boolean e85, boolean sp98) {
    public enum Famille { AUCUN_MOTEUR, GAZOLE, ESSENCE, ELECTRIQUE, AUTRE }

    public Regle {
        if (famille != Famille.ESSENCE) e85 = sp98 = false;
    }

    /** @param type carburant du moteur dans le pack ; « diesel » et « Diesel » s'y trouvent tous les deux */
    public static Famille famille(boolean electrique, String type) {
        if (electrique) return Famille.ELECTRIQUE;
        return switch (type == null ? "" : type.toLowerCase(Locale.ROOT)) {
            case "diesel" -> Famille.GAZOLE;
            case "gasoline" -> Famille.ESSENCE;
            default -> Famille.AUTRE;
        };
    }

    /** Ce fluide peut entrer dans le réservoir. Sans moteur ou moteur inconnu : Immersive Vehicles décide, sauf pour la lave. */
    public boolean accepte(String fluide) {
        return switch (famille) {
            case AUCUN_MOTEUR -> true;
            case AUTRE -> !fluide.equals("lava");
            case GAZOLE -> fluide.equals("diesel") || fluide.equals("biodiesel");
            case ESSENCE -> fluide.equals(e85 ? "ethanol" : "gasoline");
            case ELECTRIQUE -> fluide.equals("electricity");
        };
    }

    /**
     * Ce produit d'une station convient.
     * @param vendSp98 la station vend du SP98 ; sinon une sportive prend l'essence qu'il y a
     */
    public boolean accepte(String fluide, String produit, boolean vendSp98) {
        return accepte(fluide) && !(sp98 && !e85 && vendSp98 && !estSp98(produit));
    }

    public static boolean estSp98(String produit) {
        return produit.contains("98");
    }

    /** Pour le joueur. */
    public String nom() {
        return switch (famille) {
            case AUCUN_MOTEUR -> "aucun moteur";
            case AUTRE -> "carburant spécial";
            case GAZOLE -> "gazole";
            case ESSENCE -> e85 ? "E85 (moteur converti)" : sp98 ? "SP98 seulement" : "SP95-E10 ou SP98";
            case ELECTRIQUE -> "électricité";
        };
    }
}
