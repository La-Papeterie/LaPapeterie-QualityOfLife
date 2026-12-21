package fr.lapapeterie.economie.money;

/**
 * Pièces et billets en euros, valeurs exprimées en centimes.
 */
public enum Denomination {
    PIECE_1_CENTIME("piece_1_centime", 1, false),
    PIECE_2_CENTIMES("piece_2_centimes", 2, false),
    PIECE_5_CENTIMES("piece_5_centimes", 5, false),
    PIECE_10_CENTIMES("piece_10_centimes", 10, false),
    PIECE_20_CENTIMES("piece_20_centimes", 20, false),
    PIECE_50_CENTIMES("piece_50_centimes", 50, false),
    PIECE_1_EURO("piece_1_euro", 100, false),
    PIECE_2_EUROS("piece_2_euros", 200, false),
    BILLET_5_EUROS("billet_5_euros", 500, true),
    BILLET_10_EUROS("billet_10_euros", 1_000, true),
    BILLET_20_EUROS("billet_20_euros", 2_000, true),
    BILLET_50_EUROS("billet_50_euros", 5_000, true),
    BILLET_100_EUROS("billet_100_euros", 10_000, true),
    BILLET_200_EUROS("billet_200_euros", 20_000, true),
    BILLET_500_EUROS("billet_500_euros", 50_000, true);

    private static final Denomination[] DESCENDING;

    static {
        Denomination[] values = values();
        DESCENDING = new Denomination[values.length];
        for (int i = 0; i < values.length; i++) {
            DESCENDING[i] = values[values.length - 1 - i];
        }
    }

    private final String id;
    private final long cents;
    private final boolean bill;

    Denomination(String id, long cents, boolean bill) {
        this.id = id;
        this.cents = cents;
        this.bill = bill;
    }

    public String id() {
        return id;
    }

    public long cents() {
        return cents;
    }

    public boolean isBill() {
        return bill;
    }

    /** Du plus gros billet à la plus petite pièce. */
    public static Denomination[] descending() {
        return DESCENDING.clone();
    }
}
