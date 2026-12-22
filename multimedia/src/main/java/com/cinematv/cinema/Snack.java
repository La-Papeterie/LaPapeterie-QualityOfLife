package com.cinematv.cinema;

/** Snacks vendus au cinéma : nom, prix par défaut (centimes), faim rendue et nombre de bouchées. */
public enum Snack {
    POPCORN_SMALL("popcorn_small", "Pop-corn moyen", 450, 3, 4),
    POPCORN_LARGE("popcorn_large", "Grand pop-corn", 700, 3, 8),
    NACHOS("nachos", "Nachos au fromage", 600, 4, 4),
    HOTDOG("hotdog", "Hot-dog", 500, 7, 1),
    CANDY("candy_bag", "Sachet de bonbons", 350, 2, 5),
    SODA("cinema_soda", "Grand soda", 400, 1, 6),
    ICE_CREAM("ice_cream_cup", "Pot de glace", 450, 4, 3);

    public static final Snack[] ALL = values();
    public final String id, label;
    public final int price, food, bites;

    Snack(String id, String label, int price, int food, int bites) {
        this.id = id;
        this.label = label;
        this.price = price;
        this.food = food;
        this.bites = bites;
    }

    public boolean popcorn() {
        return this == POPCORN_SMALL || this == POPCORN_LARGE;
    }

    /** Clé du prix dans une caisse Économie. */
    public String key() {
        return "S_" + id;
    }
}
