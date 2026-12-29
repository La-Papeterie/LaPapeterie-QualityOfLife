package com.minephone.services;

/** Quand rappeler une échéance du véhicule. Sans classe de Minecraft (testé par RappelsTest). */
public final class Rappels {
    private Rappels() {}

    /** Rien à dire, bientôt, très bientôt, dépassé. */
    public static final int RIEN = 0, BIENTOT = 1, URGENT = 2, DEPASSE = 3;

    /** @param reste jours avant la fin, 0 le dernier jour, négatif une fois expiré */
    public static int echeance(long reste, int premier, int dernier) {
        return reste < 0 ? DEPASSE : reste <= dernier ? URGENT : reste <= premier ? BIENTOT : RIEN;
    }

    /** @param usure en pour cent de l'intervalle d'entretien */
    public static int entretien(int usure) {
        return usure >= 100 ? DEPASSE : usure >= 95 ? URGENT : usure >= 80 ? BIENTOT : RIEN;
    }

    /** Un seul message par palier : il faut monter d'un cran depuis le dernier dit. */
    public static boolean dire(int niveau, int dernierDit) {
        return niveau > dernierDit;
    }

    public static String texte(String quoi, long reste) {
        return reste < 0 ? quoi + " : expiré" + (quoi.equals("Assurance") ? "e" : "") : reste == 0 ? quoi + " : dernier jour" : quoi + " : encore " + reste + (reste > 1 ? " jours" : " jour");
    }
}
