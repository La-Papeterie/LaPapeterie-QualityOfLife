package com.electricity.grid;

import java.util.ArrayList;
import java.util.List;

/** Ensemble d'éléments reliés entre eux. */
public final class Net {
    public final List<Node> nodes = new ArrayList<>(), panels = new ArrayList<>(), sources = new ArrayList<>(),
            batteries = new ArrayList<>(), loads = new ArrayList<>(), posts = new ArrayList<>();
    /** Câblage entre supports de ligne, sources et équipements en tête (pour la carte) ; null : à recalculer. */
    List<Node[]> links;
    /** Ordre du parcours en largeur : les parents avant leurs enfants. */
    final List<Node> order = new ArrayList<>();
    /** Anciens réseaux que celui-ci remplace. */
    public final java.util.Set<Net> absorbed = new java.util.HashSet<>();
    public double volts, demand, supply;
}
