package fr.lapapeterie.vehicules.util;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import net.minecraft.server.MinecraftServer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Accès facultatif aux entreprises de MineBusiness (MinePhone), par réflexion. */
public final class BusinessBridge {
    public record Business(String id, String name) {}

    private BusinessBridge() {}

    private static Class<?> api() throws ClassNotFoundException {
        return Class.forName("com.minephone.api.BusinessApi");
    }

    public static boolean present() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone");
    }

    /** Entreprises dont le joueur fait partie. */
    public static List<Business> of(MinecraftServer server, UUID player) {
        List<Business> list = new ArrayList<>();
        if (!present()) {
            return list;
        }
        try {
            Object result = api().getMethod("businessesOf", MinecraftServer.class, UUID.class).invoke(null, server, player);
            for (Object b : (List<?>) result) {
                Method id = b.getClass().getMethod("id");
                Method name = b.getClass().getMethod("name");
                list.add(new Business(String.valueOf(id.invoke(b)), String.valueOf(name.invoke(b))));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LaPapeterieVehicules.LOGGER.debug("MineBusiness indisponible", e);
        }
        return list;
    }

    public static String name(MinecraftServer server, String id) {
        try {
            Object r = api().getMethod("name", MinecraftServer.class, String.class).invoke(null, server, id);
            return r == null ? "" : String.valueOf(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "";
        }
    }

    /** Enregistre une vente sur le compte de l'entreprise. false si impossible (crédit à faire ailleurs). */
    public static boolean recordSale(MinecraftServer server, String id, String source, long cents, String label) {
        if (!present() || id == null || id.isEmpty()) {
            return false;
        }
        try {
            Object r = api().getMethod("recordSale", MinecraftServer.class, String.class, String.class, long.class, String.class)
                    .invoke(null, server, id, source, cents, label);
            return Boolean.TRUE.equals(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LaPapeterieVehicules.LOGGER.warn("Vente MineBusiness impossible", e);
            return false;
        }
    }
}
