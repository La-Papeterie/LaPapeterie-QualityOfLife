package fr.lapapeterie.qualityoflife;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Musculature des joueurs, commune à Multimédia et à PersoManager.
 * Multimédia la calcule, la sauvegarde, l'envoie à tous les clients et la dépose ici ; PersoManager la lit pour dessiner le corps.
 * Valeurs de 0 (corps d'origine, état de départ) à 1 (développement maximal).
 */
public final class Musculature {
    private Musculature() {}

    public enum Zone { BRAS, EPAULES, PECTORAUX, DOS, JAMBES, FESSIERS }

    /** Côté client seulement : en solo, le serveur intégré ne doit pas écrire ici. */
    private static final Map<UUID, float[]> CLIENT = new ConcurrentHashMap<>();

    /** Une valeur par zone, dans l'ordre de {@link Zone}. */
    public static void setClient(UUID joueur, float[] valeurs) {
        float[] v = new float[Zone.values().length];
        for (int i = 0; i < v.length && i < valeurs.length; i++) v[i] = Math.max(0f, Math.min(1f, valeurs[i]));
        CLIENT.put(joueur, v);
    }

    /** 0 pour un joueur inconnu ou un PNJ. */
    public static float client(UUID joueur, Zone zone) {
        float[] v = CLIENT.get(joueur);
        return v == null ? 0f : v[zone.ordinal()];
    }

    /** À appeler à la déconnexion. */
    public static void clearClient() { CLIENT.clear(); }
}
