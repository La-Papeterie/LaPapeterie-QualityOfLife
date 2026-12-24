package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.chantier.Engins;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : touches d'engin enfoncées (voir {@link Engins}). Le serveur vérifie qui conduit. */
public record EnginPacket(int touches) {
    public EnginPacket(FriendlyByteBuf buf) {
        this(buf.readUnsignedByte());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(touches);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer j = context.get().getSender();
        if (j != null) Engins.touches(j, touches);
    }
}
