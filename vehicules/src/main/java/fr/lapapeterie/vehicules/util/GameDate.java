package fr.lapapeterie.vehicules.util;


import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Date commune La Papeterie : calendrier du monde de MinePhone (jour, mois, année du monde, heure du jeu).
 * Un instant réel (ms) est ramené au temps du monde (20 ticks par seconde). Sans MinePhone : date réelle.
 */
public final class GameDate {
    private static Method ofTime, full;
    private static boolean tried;

    private GameDate() {}

    private static long dayTimeNow() {
        var s = fr.lapapeterie.vehicules.LaPapeterieVehicules.server();
        if (s != null) return s.overworld().getDayTime();
        if ((net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT)) {
            var l = net.minecraft.client.Minecraft.getInstance().level;
            if (l != null) return l.getDayTime();
        }
        return Long.MIN_VALUE;
    }

    /** Temps du monde (getDayTime) correspondant à un instant réel. */
    public static long dayTimeAt(long millis) {
        long now = dayTimeNow();
        if (now == Long.MIN_VALUE) return Long.MIN_VALUE;
        return now - Math.max(0, System.currentTimeMillis() - millis) / 50;
    }

    public static String format(long millis, boolean withTime) {
        long dt = dayTimeAt(millis);
        try {
            if (!tried) {
                tried = true;
                Class<?> c = Class.forName("com.minephone.WorldCalendar");
                ofTime = c.getMethod("ofTime", long.class);
                full = ofTime.getReturnType().getMethod("full");
            }
            if (ofTime != null && dt != Long.MIN_VALUE) {
                String d = (String) full.invoke(ofTime.invoke(null, dt));
                if (!withTime) return d;
                long t = Math.floorMod(dt + 6000, 24000);
                return d + String.format(" %02d:%02d", t / 1000, t % 1000 * 60 / 1000);
            }
        } catch (Throwable ignored) {
            ofTime = null;
        }
        return new SimpleDateFormat(withTime ? "dd/MM/yyyy HH:mm" : "dd/MM/yyyy", Locale.FRANCE).format(new Date(millis));
    }
}
