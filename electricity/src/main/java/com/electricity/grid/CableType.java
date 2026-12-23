package com.electricity.grid;

/** Sections de câble de cuivre, avec le courant admissible (Iz) d'une installation domestique. */
public enum CableType {
    MM1_5("cable_1_5", 1.5, 16, 0.5),
    MM2_5("cable_2_5", 2.5, 24, 0.6),
    MM6("cable_6", 6, 40, 0.8),
    MM25("cable_25", 25, 100, 1.15);

    /** Résistivité du cuivre à chaud, ohm.mm²/m (NF C 15-100). */
    private static final double RHO = 0.0225;

    public final String id;
    /** radius : demi-épaisseur en pixels. */
    public final double section, maxAmps, radius;

    CableType(String id, double section, double maxAmps, double radius) {
        this.id = id;
        this.section = section;
        this.maxAmps = maxAmps;
        this.radius = radius;
    }

    /** Résistance d'un bloc de câble, aller et retour (ohms). */
    public double ohms() {
        return 2 * RHO / section;
    }
}
