package fr.lapapeterie.vehicules.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Serveur → client : véhicules visibles depuis la borne de préfecture. */
public class PrefectureStatePacket {
    public record Entry(UUID vehicle, String model, String plate, String holder, boolean canRegister, boolean isHolder) {}

    public final BlockPos pos;
    public final List<Entry> entries;
    public final long registrationPrice;
    public final long duplicatePrice;
    public final long transferPrice;
    public final boolean hasCard;
    /** Joueurs à proximité de la borne (nom RP), pour choisir l'acheteur. */
    public final List<String> nearby;
    public final String message;
    public final boolean error;

    public PrefectureStatePacket(BlockPos pos, List<Entry> entries, long registrationPrice, long duplicatePrice,
                                 long transferPrice, boolean hasCard, List<String> nearby, String message, boolean error) {
        this.nearby = nearby;
        this.pos = pos;
        this.entries = entries;
        this.registrationPrice = registrationPrice;
        this.duplicatePrice = duplicatePrice;
        this.transferPrice = transferPrice;
        this.hasCard = hasCard;
        this.message = message;
        this.error = error;
    }

    public PrefectureStatePacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos();
        int size = buf.readVarInt();
        entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readBoolean()));
        }
        registrationPrice = buf.readLong();
        duplicatePrice = buf.readLong();
        transferPrice = buf.readLong();
        hasCard = buf.readBoolean();
        int n = buf.readVarInt();
        nearby = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            nearby.add(buf.readUtf());
        }
        message = buf.readUtf();
        error = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeUUID(e.vehicle());
            buf.writeUtf(e.model());
            buf.writeUtf(e.plate());
            buf.writeUtf(e.holder());
            buf.writeBoolean(e.canRegister());
            buf.writeBoolean(e.isHolder());
        }
        buf.writeLong(registrationPrice);
        buf.writeLong(duplicatePrice);
        buf.writeLong(transferPrice);
        buf.writeBoolean(hasCard);
        buf.writeVarInt(nearby.size());
        nearby.forEach(buf::writeUtf);
        buf.writeUtf(message);
        buf.writeBoolean(error);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.ClientPacketHandler.handlePrefecture(this))).run();
    }
}
