package fr.lapapeterie.economie.bank;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.UUID;

/**
 * RSA : versé à tous les comptes le 5 de chaque mois du calendrier de La Papeterie - Temps
 * (sans Temps : mois de 30 jours Minecraft). Montant réglé par /eco rsa.
 */
public final class Rsa {
    private Rsa() {}

    public static final int PAY_DAY = 5;
    private static Method today;
    private static boolean lookedUp;

    /** {année, mois, jour} du monde. */
    static int[] date(Level level) {
        if (!lookedUp) {
            lookedUp = true;
            try {
                today = Class.forName("fr.lapapeterie.temps.WorldCalendar").getMethod("today", Level.class);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                today = null;
            }
        }
        if (today != null) {
            try {
                Record d = (Record) today.invoke(null, level);
                Class<?> c = d.getClass();
                return new int[]{(int) c.getMethod("year").invoke(d), (int) c.getMethod("month").invoke(d),
                        (int) c.getMethod("day").invoke(d)};
            } catch (ReflectiveOperationException | ClassCastException ignored) {
                // Temps a changé d'API : repli sur le calendrier simple
            }
        }
        long day = level.getDayTime() / 24000;
        return new int[]{(int) (day / 360), (int) (day / 30 % 12) + 1, (int) (day % 30) + 1};
    }

    /** Appelé régulièrement côté serveur : verse le RSA une fois par mois, à partir du 5. */
    public static void tick(MinecraftServer server) {
        BankData data = BankData.get(server);
        if (data.rsaCents <= 0) return;
        int[] d = date(server.overworld());
        int month = d[0] * 100 + d[1];
        if (d[2] < PAY_DAY || month == data.rsaLastMonth) return;
        data.rsaLastMonth = month;
        data.setDirty();
        for (UUID id : new ArrayList<>(data.all().keySet())) {
            EconomyAPI.deposit(id, data.rsaCents, "RSA");
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("Le RSA de "
                + EconomyAPI.format(data.rsaCents) + " a été versé.").withStyle(ChatFormatting.GREEN), false);
    }
}
