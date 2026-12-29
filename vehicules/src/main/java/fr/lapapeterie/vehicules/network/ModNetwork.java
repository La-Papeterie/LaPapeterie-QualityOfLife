package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.fabric.PacketContext;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Réseau Fabric : un canal par paquet, mêmes paquets (et mêmes handle()) que la version Forge. */
public final class ModNetwork {
    private record Entry<T>(ResourceLocation id, boolean toClient, BiConsumer<T, FriendlyByteBuf> encoder,
                            Function<FriendlyByteBuf, T> decoder, BiConsumer<T, Supplier<PacketContext>> handler) {}

    private static final Map<Class<?>, Entry<?>> ENTRIES = new HashMap<>();

    private ModNetwork() {}

    private static <T> void add(Class<T> type, String name, boolean toClient, BiConsumer<T, FriendlyByteBuf> encoder,
                                Function<FriendlyByteBuf, T> decoder, BiConsumer<T, Supplier<PacketContext>> handler) {
        ENTRIES.put(type, new Entry<>(new ResourceLocation(LaPapeterieVehicules.MODID, name), toClient, encoder, decoder, handler));
    }

    static {
        add(PumpStatePacket.class, "pump_state", true, PumpStatePacket::encode, PumpStatePacket::new, PumpStatePacket::handle);
        add(PumpActionPacket.class, "pump_action", false, PumpActionPacket::encode, PumpActionPacket::new, PumpActionPacket::handle);
        add(PrefectureStatePacket.class, "prefecture_state", true, PrefectureStatePacket::encode, PrefectureStatePacket::new, PrefectureStatePacket::handle);
        add(PrefectureActionPacket.class, "prefecture_action", false, PrefectureActionPacket::encode, PrefectureActionPacket::new, PrefectureActionPacket::handle);
        add(RadarStatePacket.class, "radar_state", true, RadarStatePacket::encode, RadarStatePacket::new, RadarStatePacket::handle);
        add(RadarConfigPacket.class, "radar_config", false, RadarConfigPacket::encode, RadarConfigPacket::new, RadarConfigPacket::handle);
        add(FlashPacket.class, "flash", true, FlashPacket::encode, FlashPacket::new, FlashPacket::handle);

        // Avis de contravention et photos radar
        add(FinePackets.FinesList.class, "fines_list", true, FinePackets.FinesList::encode, FinePackets.FinesList::decode, FinePackets.FinesList::handle);
        add(FinePackets.FineNotice.class, "fine_notice", true, FinePackets.FineNotice::encode, FinePackets.FineNotice::decode, FinePackets.FineNotice::handle);
        add(FinePackets.TakePhoto.class, "take_photo", true, FinePackets.TakePhoto::encode, FinePackets.TakePhoto::decode, FinePackets.TakePhoto::handle);
        add(FinePackets.PhotoData.class, "photo_data", true, FinePackets.PhotoData::encode, FinePackets.PhotoData::decode, FinePackets.PhotoData::handle);
        add(FinePackets.RequestList.class, "request_list", false, FinePackets.RequestList::encode, FinePackets.RequestList::decode, FinePackets.RequestList::handle);
        add(FinePackets.Action.class, "fine_action", false, FinePackets.Action::encode, FinePackets.Action::decode, FinePackets.Action::handle);
        add(FinePackets.RequestPhoto.class, "request_photo", false, FinePackets.RequestPhoto::encode, FinePackets.RequestPhoto::decode, FinePackets.RequestPhoto::handle);
        add(FinePackets.PhotoChunk.class, "photo_chunk", false, FinePackets.PhotoChunk::encode, FinePackets.PhotoChunk::decode, FinePackets.PhotoChunk::handle);

        // Personnalisation du totem (clé d'Immersive Vehicles)
        add(TotemStylePacket.class, "totem_style", true, TotemStylePacket::encode, TotemStylePacket::new, TotemStylePacket::handle);
        add(TotemStyleSavePacket.class, "totem_style_save", false, TotemStyleSavePacket::encode, TotemStyleSavePacket::new, TotemStyleSavePacket::handle);

        // Régulateur / limiteur de vitesse
        add(SpeedActionPacket.class, "speed_action", false, SpeedActionPacket::encode, SpeedActionPacket::new, SpeedActionPacket::handle);
        add(SpeedStatePacket.class, "speed_state", true, SpeedStatePacket::encode, SpeedStatePacket::new, SpeedStatePacket::handle);
        // Ordinateur de bord
        add(BordPacket.class, "bord", true, BordPacket::encode, BordPacket::new, BordPacket::handle);

        // Compteur choisi avec la clé
        add(CompteurPacket.class, "compteur", false, CompteurPacket::encode, CompteurPacket::new, CompteurPacket::handle);

        // Engins de chantier
        add(EnginPacket.class, "engin", false, EnginPacket::encode, EnginPacket::new, EnginPacket::handle);

        // Pompiers
        add(TuyauxPacket.class, "tuyaux", true, TuyauxPacket::encode, TuyauxPacket::new, TuyauxPacket::handle);
        add(EauVuePacket.class, "eau_vue", false, EauVuePacket::encode, EauVuePacket::new, EauVuePacket::handle);
    }

    /** Récepteurs serveur (client → serveur). */
    public static void register() {
        for (Entry<?> entry : ENTRIES.values()) {
            if (!entry.toClient()) {
                registerServer(entry);
            }
        }
    }

    private static <T> void registerServer(Entry<T> entry) {
        ServerPlayNetworking.registerGlobalReceiver(entry.id(), (server, player, handler, buf, sender) -> {
            T packet = entry.decoder().apply(buf);
            PacketContext context = new PacketContext(player);
            server.execute(() -> entry.handler().accept(packet, () -> context));
        });
    }

    /** Récepteurs client (serveur → client) : appelé depuis le point d'entrée client uniquement. */
    public static void registerClient() {
        for (Entry<?> entry : ENTRIES.values()) {
            if (entry.toClient()) {
                registerClientEntry(entry);
            }
        }
    }

    private static <T> void registerClientEntry(Entry<T> entry) {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(entry.id(), (client, handler, buf, sender) -> {
            T packet = entry.decoder().apply(buf);
            PacketContext context = new PacketContext(null);
            client.execute(() -> entry.handler().accept(packet, () -> context));
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> FriendlyByteBuf encode(Entry<T> entry, Object message) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        entry.encoder().accept((T) message, buf);
        return buf;
    }

    private static Entry<?> entry(Object message) {
        Entry<?> entry = ENTRIES.get(message.getClass());
        if (entry == null) {
            throw new IllegalArgumentException("Paquet inconnu : " + message);
        }
        return entry;
    }

    public static void sendTo(ServerPlayer player, Object message) {
        Entry<?> entry = entry(message);
        ServerPlayNetworking.send(player, entry.id(), encode(entry, message));
    }

    public static void sendToServer(Object message) {
        Entry<?> entry = entry(message);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(entry.id(), encode(entry, message));
    }
}
