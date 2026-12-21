package fr.lapapeterie.vehicules.network;

import net.minecraft.network.FriendlyByteBuf;

/** Vue d'un avis de contravention envoyée au client (appli Amendes / écran /amendes). */
public record FineView(long id, long time, String plate, String model, int measured, int retained, int limit,
                       long amount, long baseAmount, String status, String statusLabel, long dueAt, boolean hasPhoto,
                       String holderName, String driverName, String place, boolean designated,
                       boolean canPay, boolean canDesignate, boolean canAssign) {

    public boolean isOpen() {
        return status.equals("A_IDENTIFIER") || status.equals("EN_ATTENTE") || status.equals("MAJOREE");
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(id);
        buf.writeLong(time);
        buf.writeUtf(plate);
        buf.writeUtf(model);
        buf.writeVarInt(measured);
        buf.writeVarInt(retained);
        buf.writeVarInt(limit);
        buf.writeLong(amount);
        buf.writeLong(baseAmount);
        buf.writeUtf(status);
        buf.writeUtf(statusLabel);
        buf.writeLong(dueAt);
        buf.writeBoolean(hasPhoto);
        buf.writeUtf(holderName);
        buf.writeUtf(driverName);
        buf.writeUtf(place);
        buf.writeBoolean(designated);
        buf.writeBoolean(canPay);
        buf.writeBoolean(canDesignate);
        buf.writeBoolean(canAssign);
    }

    public static FineView decode(FriendlyByteBuf buf) {
        return new FineView(buf.readLong(), buf.readLong(), buf.readUtf(), buf.readUtf(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readLong(), buf.readLong(), buf.readUtf(), buf.readUtf(),
                buf.readLong(), buf.readBoolean(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
    }
}
