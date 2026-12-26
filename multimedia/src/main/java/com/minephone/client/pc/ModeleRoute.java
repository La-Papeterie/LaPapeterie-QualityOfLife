package com.minephone.client.pc;

/** Routes toutes prêtes de la palette du GPS Studio : on en choisit une, puis on la trace sur la carte. */
public enum ModeleRoute {
    DOUBLE("double", "Route", "Double sens, 2 voies", 0, 6, 2, "rue", 50, false),
    ALLER("aller", "Sens unique  →", "Dans le sens du tracé", 1, 3, 1, "rue", 50, false),
    RETOUR("retour", "Sens unique  ←", "À l'inverse du tracé", -1, 3, 1, "rue", 50, false),
    LARGE("large", "Grande route", "Double sens, 4 voies", 0, 12, 4, "boulevard", 70, false),
    CHAUSSEE("chaussee", "Chaussée 2 voies  →", "Un côté d'autoroute", 1, 6, 2, "voie rapide", 110, false),
    ROND("rond", "Rond-point", "Reviens au départ", 1, 5, 1, "rond-point", 30, false),
    CHEMIN("chemin", "Chemin", "Terre ou gravier", 0, 3, 0, "chemin", 30, false),
    PIETON("pieton", "Voie piétonne", "Interdite aux voitures", 0, 3, 0, "piéton", 5, true),
    PARKING("parking", "Allée de parking", "Double sens, lente", 0, 5, 0, "parking", 20, false);

    public final String id, nom, detail, type;
    public final int sens, largeur, voies, vitesse;
    public final boolean pietons;

    ModeleRoute(String id, String nom, String detail, int sens, int largeur, int voies, String type, int vitesse, boolean pietons) {
        this.id = id;
        this.nom = nom;
        this.detail = detail;
        this.sens = sens;
        this.largeur = largeur;
        this.voies = voies;
        this.type = type;
        this.vitesse = vitesse;
        this.pietons = pietons;
    }

    /** Modèle d'une route : celui choisi, sinon le plus ressemblant (routes d'avant la palette). */
    public static ModeleRoute de(String id, String type, int sens, int largeur, boolean pietons) {
        for (ModeleRoute m : values()) if (m.id.equals(id) && m.sens == sens) return m;
        if (type.equals("rond-point")) return ROND;
        if (pietons || type.equals("piéton")) return PIETON;
        if (type.equals("chemin")) return CHEMIN;
        if (type.equals("parking")) return PARKING;
        return sens < 0 ? RETOUR : sens > 0 ? largeur >= 6 ? CHAUSSEE : ALLER : largeur >= 10 ? LARGE : DOUBLE;
    }
}
