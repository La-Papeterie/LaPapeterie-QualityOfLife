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
        PYLON(true),
        /** Poste électrique : reçoit la ligne et dessert un quartier. */
        POSTE(true),
        /** Tableau général d'un immeuble : entre le poste et les compteurs. */
        TGBT(true);

        /** Le courant traverse-t-il cet élément pour aller vers ses voisins ? */
        public final boolean conducts;

        Kind(boolean conducts) { this.conducts = conducts; }

        public boolean source() { return this == DYNAMO || this == SOLAR; }
        public boolean load() { return this == LAMP || this == OUTLET || this == FURNACE || this == FURNITURE || this == STRIP; }
        /** Poste ou tableau général : une arrivée, des départs, un disjoncteur qui coupe tout ce qui suit. */
        public boolean distributes() { return this == POSTE || this == TGBT; }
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
    /** Poste, tableau général ou tableau : côtés de l'arrivée, un bit par direction ; les autres côtés sont des départs. 0 : ancien tableau, tout mélangé. */
    public int in;
    /** Poste ou tableau général qui l'alimente, ou null. */
    public Node up;
    /** Poste ou tableau général : puissance qui en sort (W). */
    public double out;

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
    /** Un tableau de ce réseau atteint cet appareil. */
    boolean reached;
    /** Avant un poste : la ligne est en haute tension, elle porte beaucoup de puissance pour peu de courant. */
    public boolean high;
    /** Le courant d'une source arrive jusqu'ici, en traversant chaque équipement de l'entrée vers la sortie. */
    public boolean fed;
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
        if (kind.distributes()) {
            board = new Panel();
            board.main.amps = kind == Kind.POSTE ? Panel.POSTE_AMPS : Panel.TGBT_AMPS;
        }
    }

    /** Le courant passe-t-il ? Un poste ou un tableau général coupé sépare le réseau en deux. */
    public boolean conducts() { return kind.conducts && (!kind.distributes() || board.main.closed()); }

    /** Bout de ligne : ne fait pas partie de l'arbre entre sources et tableaux. */
    boolean leaf() { return !conducts(); }

    /** Équipement qui sépare son arrivée de ses départs. */
    public boolean splits() { return in != 0; }

    /** Ce côté est-il un départ ? */
    public boolean departs(int side) { return in == 0 || side >= 6 || (in & 1 << side) == 0; }

    public double ohms() {
        return kind == Kind.CABLE ? cable.ohms() : 0.0004;
    }
}
