package fr.lapapeterie.vehicules.util;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Messages aux joueurs : avec MinePhone, rien dans le chat (barre d'action seulement). */
public final class Chat {
    private Chat() {}

    public static boolean phone() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone");
    }

    /** Message lié aux amendes : avec MinePhone, aucun (seule la notification du téléphone). */
    public static void fine(ServerPlayer player, Component message) {
        if (!phone()) {
            player.sendSystemMessage(message);
        }
    }

    public static void send(ServerPlayer player, Component message) {
        if (phone()) {
            player.displayClientMessage(message, true);
        } else {
            player.sendSystemMessage(message);
        }
    }
}
