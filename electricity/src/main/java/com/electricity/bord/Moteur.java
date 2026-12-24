package com.electricity.bord;

/** Moteur relié à un bord. */
public interface Moteur extends Piece {
    Reglage reglage();

    boolean arbre();

    /** Régime réel, de -1 à 1 : il suit la manette avec un peu de retard. */
    double regime();

    void regime(double r);

    /** Watts tirés des batteries, en temps réel. */
    double watts();

    /** Watts tirés au temps accéléré du monde (dynamo entraînée par l'arbre) : sans cela, un moteur et une dynamo rechargeraient la batterie tout seuls. */
    default double wattsMonde() { return 0; }
}
