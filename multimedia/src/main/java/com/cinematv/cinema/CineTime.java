package com.cinematv.cinema;

import fr.lapapeterie.temps.Horloge;
import fr.lapapeterie.temps.WorldCalendar;
import net.minecraft.world.level.Level;

/**
 * Heure des séances : celle du calendrier du monde (La Papeterie - Temps), pas celle des joueurs.
 * Un instant compte les millisecondes du calendrier depuis minuit de son premier jour ; il suit donc un changement de date, une nuit
 * passée à dormir ou un serveur éteint. La lecture du film, elle, reste en temps réel.
 */
public final class CineTime {
    public static final long MINUTE = 60_000L, HOUR = 60 * MINUTE, DAY = 24 * HOUR;

    private CineTime() {}

    /** Instant du calendrier pour une heure de Minecraft ({@code getDayTime()}). */
    public static long of(long dayTime) {
        return Math.round((Horloge.clockOf(dayTime) + WorldCalendar.DAY_SHIFT) * 3600) + WorldCalendar.cfg.offsetDays * DAY;
    }

    public static long now(Level level) {
        return of(level.getDayTime());
    }

    /** Durée réelle d'une durée du calendrier (ms). Journée de 72 minutes : 1 h dure 3 minutes. */
    public static long real(long world) {
        return Math.round(world * (WorldCalendar.cfg.dayLengthMinutes * MINUTE / DAY));
    }

    public static long world(long real) {
        return Math.round(real / (WorldCalendar.cfg.dayLengthMinutes * MINUTE / DAY));
    }

    public static WorldCalendar.Date date(long at) {
        return WorldCalendar.of(Math.floorDiv(at, DAY) - WorldCalendar.cfg.offsetDays);
    }

    /** « 20h30 ». */
    public static String hour(long at) {
        long m = Math.floorMod(at, DAY) / MINUTE;
        return String.format("%02dh%02d", m / 60, m % 60);
    }

    /** « Aujourd'hui », « Demain » ou « Mardi 22 Mars ». */
    public static String day(long at, long now) {
        long d = Math.floorDiv(at, DAY) - Math.floorDiv(now, DAY);
        var t = date(at);
        return d == 0 ? "Aujourd'hui" : d == 1 ? "Demain" : t.weekdayName() + " " + t.day() + " " + t.monthName();
    }
}
