package com.minephone.skills;

/**
 * Hygiène : on compte les jours de jeu passés sans se laver, de 0 à {@link #MAX}. Rien ne se voit le premier jour, puis elle
 * perd 50 points par jour. Sans classe de Minecraft (testé par PropreteTest).
 */
public enum Proprete {
    PROPRE("Propre", 60, 0xFF46C9C2, "Une douche ou un bain par jour suffit."),
    NEGLIGE("Négligé", 30, 0xFFE8C25A, "Il est temps de prendre une douche ou un bain."),
    SALE("Sale", 10, 0xFFE08A3A, "Les plaies guérissent mal, et personne ne t'embauchera."),
    CRASSEUX("Crasseux", 0, 0xFFD2503A, "Tu tombes malade. Lave-toi vite.");

    /** Jours sans se laver au bout desquels l'hygiène est à 0. */
    public static final float MAX = 3;
    /** Secondes sous la douche ou dans le bain pour redevenir propre depuis 0. */
    public static final int LAVAGE = 20;

    public final String nom, conseil;
    public final int seuil, couleur;

    Proprete(String nom, int seuil, int couleur, String conseil) {
        this.nom = nom;
        this.seuil = seuil;
        this.couleur = couleur;
        this.conseil = conseil;
    }

    /** Hygiène de 0 à 100. */
    public static float hygiene(float jours) {
        return Math.max(0, Math.min(100, 150 - 50 * jours));
    }

    /** L'inverse, pour le menu d'administration. */
    public static float jours(float hygiene) {
        return hygiene >= 100 ? 0 : 3 - Math.max(0, hygiene) / 50;
    }

    public static Proprete de(float hygiene) {
        for (Proprete p : values()) if (hygiene >= p.seuil) return p;
        return CRASSEUX;
    }

    /** Plaies qui guérissent mal, embauche refusée. */
    public boolean sale() {
        return compareTo(SALE) >= 0;
    }
}
