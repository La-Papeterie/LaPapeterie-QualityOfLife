package com.minephone.immo;

/** Règles d'argent et de durée des logements. Sans classe de Minecraft (testé par BailTest). */
public final class Bail {
    private Bail() {}

    /** Une semaine de loyer = 7 jours de jeu où un occupant s'est connecté : on ne paie pas pendant ses vacances. */
    public static final int SEMAINE = 7;
    /**
     * Jours de retard avant de pouvoir expulser, jours de préavis donnés par le propriétaire. Tous les jours du monde comptent, joueur connecté
     * ou non : un jour dure 72 min, soit 24 h et 48 h de serveur, le temps de revenir.
     */
    public static final int RETARD = 20, PREAVIS = 40;
    /** Prix maximal, en centimes. */
    public static final long MAX = 100_000_000_00L;

    /** Part de l'agence : 5 %. */
    public static long commission(long centimes) {
        return centimes / 20;
    }

    public static boolean echeance(int joursPresents) {
        return joursPresents >= SEMAINE;
    }

    /** Montant tapé par un joueur (« 1 200 », « 1200,50 ») en centimes ; vide = 0 ; -1 si illisible, négatif ou trop grand. */
    public static long centimes(String s) {
        s = s.replaceAll("[\\s\u00A0\u202F€]", "").replace(',', '.');
        if (s.isEmpty()) return 0;
        if (!s.matches("\\d{1,12}(\\.\\d{0,2})?")) return -1;
        long c = new java.math.BigDecimal(s.endsWith(".") ? s + "0" : s).movePointRight(2).longValueExact();
        return c > MAX ? -1 : c;
    }
}
