package fr.lapapeterie.vehicules.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Serveur → conducteur : mode (arrêt / régulateur / limiteur), consigne et vitesse, pour le compteur. */
public class SpeedStatePacket {
    public final int mode;
    public final int kmh;
    public final float speed;

    public SpeedStatePacket(int mode, int kmh, float speed) {
        this.mode = mode;
        this.kmh = kmh;
        this.speed = speed;
    }

    public SpeedStatePacket(FriendlyByteBuf buf) {
        this(buf.readByte(), buf.readVarInt(), buf.readFloat());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(mode);
        buf.writeVarInt(kmh);
        buf.writeFloat(speed);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.SpeedHud.update(mode, kmh, speed))).run();
    }
}
