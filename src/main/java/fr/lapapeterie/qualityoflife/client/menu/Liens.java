package fr.lapapeterie.qualityoflife.client.menu;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Adresse du serveur, site et Discord. */
final class Liens {
    private Liens() {}

    static final String SERVEUR = "minecolonies.boxtoplay.com";

    static void site() { Util.getPlatform().openUri("https://la-papeterie.fr"); }

    static void discord() { Util.getPlatform().openUri("https://discord.com/invite/Vgnmur6t8X"); }

    static void rejoindre(Screen depuis) {
        Minecraft mc = Minecraft.getInstance();
        ServerData d = null;
        try { // garde le choix du joueur sur le pack du serveur, s'il l'a dans sa liste
            ServerList l = new ServerList(mc);
            l.load();
            d = l.get(SERVEUR);
        } catch (Exception ignored) {}
        if (d == null) d = new ServerData("La Papeterie", SERVEUR, false);
        ConnectScreen.startConnecting(depuis, mc, ServerAddress.parseString(SERVEUR), d, false);
    }

    // ---------- Nombre de joueurs ----------
    private static final ServerStatusPinger SONDE = new ServerStatusPinger();
    private static volatile ServerData sondee;
    private static long depart;
    private static int joueurs = -1;

    /** Joueurs en ligne ; -1 pendant la recherche, -2 si le serveur ne répond pas. Redemandé toutes les 30 secondes. */
    static int joueurs() {
        long t = System.currentTimeMillis();
        ServerData d = sondee;
        if (d != null && d.players != null) joueurs = d.players.online();
        else if (d != null && t - depart > 8000) joueurs = -2;
        if (d == null || t - depart > 30000) {
            depart = t;
            ServerData n = new ServerData("La Papeterie", SERVEUR, false);
            sondee = n;
            SONDE.removeAll();
            Util.ioPool().execute(() -> {
                try { SONDE.pingServer(n, () -> {}); } catch (Exception ignored) {} // pas de réseau : « injoignable » au bout de 8 s
            });
        }
        return joueurs;
    }

    static void tick() { SONDE.tick(); }

    static void arrete() {
        SONDE.removeAll();
        sondee = null;
    }
}
