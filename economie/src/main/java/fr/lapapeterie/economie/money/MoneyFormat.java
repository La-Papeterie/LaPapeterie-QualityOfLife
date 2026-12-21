package fr.lapapeterie.economie.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Formatage « à la française » : 1 234,56 €.
 */
public final class MoneyFormat {
    private MoneyFormat() {}

    public static String format(long cents) {
        boolean negative = cents < 0;
        long abs = Math.abs(cents);
        String euros = Long.toString(abs / 100);
        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < euros.length(); i++) {
            if (i > 0 && (euros.length() - i) % 3 == 0) {
                grouped.append(' ');
            }
            grouped.append(euros.charAt(i));
        }
        long rest = abs % 100;
        return (negative ? "-" : "") + grouped + "," + (rest < 10 ? "0" : "") + rest + " €";
    }

    /** Convertit un montant en euros (ex : 12.5) en centimes. */
    public static long toCents(double euros) {
        return BigDecimal.valueOf(euros).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    /**
     * Lit un montant saisi par un joueur : « 12 », « 12,50 », « 12.5 € ».
     * @return le montant en centimes, ou -1 si la saisie est invalide.
     */
    public static long parse(String input) {
        if (input == null) {
            return -1;
        }
        String cleaned = input.replace("€", "").replace(" ", "").replace(',', '.').trim();
        if (cleaned.isEmpty()) {
            return -1;
        }
        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.signum() < 0 || value.stripTrailingZeros().scale() > 2) {
                return -1;
            }
            return value.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            return -1;
        }
    }
}
