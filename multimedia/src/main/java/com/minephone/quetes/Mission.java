package com.minephone.quetes;

import java.util.Collection;
import java.util.List;

/**
 * Une mission des premiers pas, telle que l'admin l'a réglée sur l'ordinateur. Elles se font dans l'ordre de la liste.
 * Sans classe de Minecraft (testé par MissionTest).
 *
 * @param lieu     l'admin a donné des coordonnées
 * @param nombre   blocs : distance d'arrivée pour {@link #LIEU}, distance à parcourir pour {@link #DISTANCE}
 * @param gps      le trajet se lance tout seul au début de la mission
 */
public record Mission(String id, boolean active, String titre, String texte, int regle, boolean lieu, String dim, int x, int y, int z, int nombre, boolean gps) {
    /** Se valide en arrivant près des coordonnées, en s'éloignant de l'endroit où elle a commencé, ou quand le joueur le dit. */
    public static final int LIEU = 0, DISTANCE = 1, JOUEUR = 2;

    public static final List<Mission> DEPART = List.of(
            new Mission("banque", true, "Va à la banque", "Trouve la station de métro, et prends-le !", LIEU, false, "", 0, 0, 0, 10, false),
            new Mission("mairie", true, "Va à la mairie", "Pour faire tes papiers", LIEU, false, "", 0, 0, 0, 10, false),
            new Mission("explorer", true, "Explore le monde", "La ville d'abord, puis les terres autour", DISTANCE, false, "", 0, 0, 0, 300, false),
            new Mission("choix", true, "Fais ton choix", "Rester à Los Peritos, ou fonder ta propre ville", JOUEUR, false, "", 0, 0, 0, 0, false));

    /** La première mission active pas encore faite, ou null si tout est fini. */
    public static Mission courante(List<Mission> l, Collection<String> faites) {
        for (Mission m : l) if (m.active && !faites.contains(m.id)) return m;
        return null;
    }

    /** Il faut arriver quelque part, mais aucun admin n'a dit où : personne ne peut la finir. */
    public boolean perdue() { return active && regle == LIEU && !lieu; }

    /** Le joueur est en (px, py, pz) ; la mission a commencé pour lui en (ox, oz), dans la dimension {@code odim}. */
    public boolean atteinte(String pdim, double px, double py, double pz, String odim, double ox, double oz) {
        return switch (regle) {
            case LIEU -> lieu && pdim.equals(dim) && carre(px - x - .5) + carre(py - y) + carre(pz - z - .5) <= carre(nombre);
            case DISTANCE -> pdim.equals(odim) && carre(px - ox) + carre(pz - oz) >= carre(nombre);
            default -> false;
        };
    }

    private static double carre(double v) {
        return v * v;
    }

    public static int borne(int regle, int nombre) {
        return regle == LIEU ? Math.max(2, Math.min(64, nombre)) : Math.max(10, Math.min(10000, nombre));
    }
}
