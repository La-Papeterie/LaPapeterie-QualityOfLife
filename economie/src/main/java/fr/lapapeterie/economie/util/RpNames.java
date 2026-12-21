package fr.lapapeterie.economie.util;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Nom affiché d'un joueur : « Prénom Nom » de PersoManager si le personnage est créé,
 * sinon le pseudo. PersoManager est facultatif (lu par réflexion).
 */
public final class RpNames {
    private static boolean resolved;
    private static Method get;
    private static Method rpName;

    private RpNames() {}

    private static void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("persomanager")) {
            return;
        }
        try {
            Class<?> store = Class.forName("com.persomanager.CharacterStore");
            get = store.getMethod("get", Player.class);
            rpName = Class.forName("com.persomanager.CharacterData").getMethod("rpName");
        } catch (ReflectiveOperationException e) {
            get = null;
        }
    }

    public static String of(Player player) {
        resolve();
        if (get != null) {
            try {
                Object data = get.invoke(null, player);
                if (data != null) {
                    String name = String.valueOf(rpName.invoke(data)).trim();
                    if (!name.isEmpty()) {
                        return name;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // repli sur le pseudo
            }
        }
        return player.getGameProfile().getName();
    }

    /** Joueur connecté dont le nom RP correspond (insensible à la casse). */
    @Nullable
    public static ServerPlayer find(MinecraftServer server, String text) {
        String wanted = text.trim().toLowerCase(Locale.ROOT);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (of(player).toLowerCase(Locale.ROOT).equals(wanted)) {
                return player;
            }
        }
        return null;
    }
}
