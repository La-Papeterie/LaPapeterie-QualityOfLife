package fr.lapapeterie.vehicules.mts;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import minecrafttransportsimulator.entities.instances.EntityRadio;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packets.instances.PacketRadioStateChange;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Autoradio Bluetooth : les téléphones de MinePhone se connectent à la radio des véhicules MTS
 * (Réglages → Bluetooth du téléphone). La musique du téléphone sort alors de la voiture :
 * elle suit le véhicule, et son volume est celui de la radio MTS. Se connecter coupe la radio ;
 * rallumer la radio MTS reprend la main et déconnecte le téléphone.
 * <p>
 * Branché par réflexion sur {@code com.minephone.api.BluetoothDevices} : aucune dépendance à MinePhone.
 */
public final class PhoneBluetooth {
    private static final String PREFIX = "mts:";
    /** Distance max entre le joueur et le véhicule pour le voir dans la liste Bluetooth. */
    private static final double SCAN_RANGE = 10;
    /** Portée d'écoute de l'autoradio (blocs). */
    private static final double HEAR = 14;

    /** Autoradios connectés à un téléphone. */
    private static final java.util.Set<String> LINKED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private PhoneBluetooth() {}

    public static void init() {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone")) {
            return;
        }
        try {
            BiFunction<ServerPlayer, Integer, List<CompoundTag>> scan = PhoneBluetooth::scan;
            Function<String, CompoundTag> locate = PhoneBluetooth::locate;
            BiConsumer<String, Boolean> link = PhoneBluetooth::link;
            Class.forName("com.minephone.api.BluetoothDevices")
                    .getMethod("register", BiFunction.class, Function.class, BiConsumer.class)
                    .invoke(null, scan, locate, link);
            LaPapeterieVehicules.LOGGER.info("Autoradio Bluetooth branché sur MinePhone");
        } catch (ReflectiveOperationException | LinkageError e) {
            LaPapeterieVehicules.LOGGER.warn("MinePhone présent mais sans API Bluetooth (version trop ancienne ?)", e);
        }
    }

    private static List<CompoundTag> scan(ServerPlayer player, Integer range) {
        List<CompoundTag> result = new ArrayList<>();
        if (!(player.level() instanceof ServerLevel level)) return result;
        for (EntityVehicleF_Physics vehicle : MtsBridge.vehiclesNear(level, player.position(), Math.min(range, SCAN_RANGE))) {
            CompoundTag t = describe(level, vehicle);
            if (t != null) result.add(t);
        }
        return result;
    }

    private static CompoundTag describe(ServerLevel level, EntityVehicleF_Physics vehicle) {
        EntityRadio radio = vehicle.radio;
        if (radio == null) return null;
        CompoundTag t = new CompoundTag();
        t.putString("id", PREFIX + vehicle.uniqueUUID);
        t.putString("name", "Autoradio · " + MtsBridge.modelName(vehicle));
        t.putString("dim", level.dimension().location().toString());
        t.putInt("x", (int) Math.floor(vehicle.position.x));
        t.putInt("y", (int) Math.floor(vehicle.position.y));
        t.putInt("z", (int) Math.floor(vehicle.position.z));
        t.putDouble("hear", HEAR);
        t.putFloat("gain", Math.max(0.1f, Math.min(1f, radio.volume / 10f)));
        return t;
    }

    private static EntityVehicleF_Physics find(String id, ServerLevel[] where) {
        if (!id.startsWith(PREFIX)) return null;
        UUID uuid;
        try {
            uuid = UUID.fromString(id.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
        MinecraftServer server = fr.lapapeterie.vehicules.LaPapeterieVehicules.server();
        if (server == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            EntityVehicleF_Physics vehicle = MtsBridge.find(level, uuid);
            if (vehicle != null) {
                where[0] = level;
                return vehicle;
            }
        }
        return null;
    }

    /** Position actuelle ; null si le véhicule a disparu ou si sa radio MTS a été rallumée. */
    private static CompoundTag locate(String id) {
        ServerLevel[] where = new ServerLevel[1];
        EntityVehicleF_Physics vehicle = find(id, where);
        if (vehicle == null || vehicle.radio == null || (LINKED.contains(id) && vehicle.radio.preset > 0)) return null;
        return describe(where[0], vehicle);
    }

    /** Connexion : la radio MTS se tait, le téléphone prend le relais. */
    private static void link(String id, Boolean connected) {
        if (!connected) {
            LINKED.remove(id);
            return;
        }
        LINKED.add(id);
        EntityVehicleF_Physics vehicle = find(id, new ServerLevel[1]);
        if (vehicle == null || vehicle.radio == null || vehicle.radio.preset <= 0) return;
        EntityRadio radio = vehicle.radio;
        radio.stop();
        InterfaceManager.packetInterface.sendToAllClients(new PacketRadioStateChange(radio));
    }
}
