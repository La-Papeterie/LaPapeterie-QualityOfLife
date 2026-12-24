package com.electricity.grid;

import java.util.List;

/** Un élément du réseau (câble, source, tableau ou appareil). Sans classe de Minecraft : testable seul. */
public final class Node {
    public enum Kind {
        CABLE(true), PANEL(true), SOLAR(true), BATTERY(true), DYNAMO(true),
        LAMP(false), SWITCH(false), OUTLET(false), FURNACE(false), FURNITURE(false),
        /** Ruban lumineux : consomme et laisse passer le courant vers le ruban voisin. */
        STRIP(true),
        /** Support de ligne aérienne : relié de loin à d'autres supports. */
        PYLON(true);

        /** Le courant traverse-t-il cet élément pour aller vers ses voisins ? */
        public final boolean conducts;

        Kind(boolean conducts) { this.conducts = conducts; }

        public boolean source() { return this == DYNAMO || this == SOLAR; }
        public boolean load() { return this == LAMP || this == OUTLET || this == FURNACE || this == FURNITURE || this == STRIP; }
        /** Bout de ligne : ne fait pas partie de l'arbre entre sources et tableaux. */
        boolean leaf() { return !conducts; }
    }

    public static final long NONE = Long.MIN_VALUE;

    public final long pos;
    public final Kind kind;
    /** Côtés raccordables, un bit par direction (ordre de Direction). */
    public int faces;
    public CableType cable = CableType.MM1_5;
    /** Appareil : puissance demandée sous 230 V. Source : puissance disponible (W). */
    public double watts;
    /** Batterie : énergie stockée (Wh). Tableau : énergie comptée (Wh). */
    public double energy;
    /** Batterie : énergie maximale (Wh). */
    public double capacity = Solver.BATTERY_WH;
    /** Panneau solaire : voit-il le ciel ? */
    public boolean sky;
    /** Tableau et circuit de cet appareil. */
    public long panel = NONE;
    public int circuit;
    public String name = "";
    public Panel board;

    // Résultats du calcul
    /** Voisins : un par direction, puis, pour un support de ligne, un par ligne aérienne. */
    public Node[] near = new Node[6];
    /** Support de ligne : positions des supports reliés. */
    public final java.util.LinkedHashSet<Long> lines = new java.util.LinkedHashSet<>();
    public Net net;
    public double volts, amps, temp = Solver.AMBIENT;
    /** Appareil alimenté (tension suffisante). */
    public boolean live;
    /** Circuit qui charge le plus ce câble (-1 : arrivée, -2 : aucun). */
    public int busiest = -2;
    /** Puissance fournie (+) ou absorbée (-) par une source ou une batterie. */
    public double output;
    List<Node> path = List.of();
    /** Sens du courant pour l'affichage : le voisin vers lequel il va. */
    public Node toward;
    double drop, flow, share;
    Node parent, next;
    int mark;

    public Node(long pos, Kind kind, int faces) {
        this.pos = pos;
        this.kind = kind;
        this.faces = faces;
        if (kind == Kind.PANEL) board = new Panel();
    }

    public double ohms() {
        return kind == Kind.CABLE ? cable.ohms() : 0.0004;
    }
}
