package com.minephone.services;

/** Prix et règles chiffrées des services. Sans classe de Minecraft (testé par TarifsTest). Montants en centimes. */
public final class Tarifs {
    private Tarifs() {}

    /** Taxi : 3 € de prise en charge puis 1 € les 100 mètres, 500 € au plus. */
    public static long taxi(double metres) {
        return Math.min(500_00, 300 + Math.max(0, Math.round(metres)));
    }

    public static final long LIVRAISON_MIN = 1_00, LIVRAISON_MAX = 1_000_00;

    /** Assurance, contrôle technique, constat : prix, et durées en jours de jeu (72 min : 20 jours = 24 h de serveur). */
    public static final long ASSURANCE = 150_00;
    public static final int ASSURANCE_JOURS = 140, CONTROLE_JOURS = 600, SINISTRE_JOURS = 40;

    /** Mètres roulés jusqu'à l'entretien ; au-delà, le moteur cale de temps en temps. */
    public static final double ENTRETIEN = 20_000;

    public static int usure(double metres) {
        return (int) Math.min(100, metres * 100 / ENTRETIEN);
    }

    /** Contrôle technique : ce qui le refuse, ou "" s'il est accordé. */
    public static String refus(int carrosserie, int usure, int pneusAPlat) {
        return pneusAPlat > 0 ? "pneu à plat" : carrosserie < 70 ? "carrosserie sous 70 %" : usure >= 80 ? "entretien à faire" : "";
    }

    /** Nouvelle fin d'assurance : prolonge un contrat en cours, sans dépasser deux périodes d'avance. -1 si c'est trop tôt. */
    public static long assure(long jour, long fin) {
        long f = Math.max(jour, fin) + ASSURANCE_JOURS;
        return f > jour + 2 * ASSURANCE_JOURS ? -1 : f;
    }
}
