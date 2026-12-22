package com.cinematv.compat;

import fr.lapapeterie.temps.Horloge;
import fr.lapapeterie.temps.WorldCalendar;

/** Date et heure du monde, données par La Papeterie - Temps, pour les tickets et les abonnements. */
public final class Cal {
    private Cal() {}

    /** « Lundi 3 Mars 2026 ». */
    public static String date(long dayTime) {
        return WorldCalendar.ofTime(dayTime).full();
    }

    public static String time(long dayTime) {
        return Horloge.text(dayTime);
    }

    public static String full(long dayTime) {
        return date(dayTime) + " à " + time(dayTime);
    }

    /** Durée en jours de jeu, lisible. */
    public static String span(int days) {
        if (days % 30 == 0 && days >= 30) return days / 30 == 1 ? "1 mois" : days / 30 + " mois";
        if (days % 7 == 0) return days / 7 == 1 ? "1 semaine" : days / 7 + " semaines";
        return days == 1 ? "1 jour" : days + " jours";
    }
}
