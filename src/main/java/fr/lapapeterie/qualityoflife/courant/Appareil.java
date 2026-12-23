package fr.lapapeterie.qualityoflife.courant;

/** Entité de bloc qui a besoin du réseau 230 V d'Electricity : on la branche à une prise avec la mallette, ou on l'accole à un câble. */
public interface Appareil {
    String SANS_COURANT = "Pas de courant : branche-le à une prise avec la mallette d'électricien";

    Branchement branchement();

    /** Faux pour un meuble ou un écran qui n'a pas besoin de courant. */
    boolean electrique();

    /** Puissance demandée en ce moment, en watts. */
    double watts();

    /** Côté serveur : la tension vient de changer. */
    void courantChange();
}
