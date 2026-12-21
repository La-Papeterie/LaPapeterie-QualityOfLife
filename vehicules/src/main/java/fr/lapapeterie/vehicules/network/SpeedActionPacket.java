package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.mts.SpeedControl;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : touche du régulateur / limiteur (voir {@link SpeedControl}). */
public class SpeedActionPacket {
    public final int action;
    public final int value;

    public SpeedActionPacket(int action, int value) {
        this.action = action;
        this.value = value;
    }

    public SpeedActionPacket(FriendlyByteBuf buf) {
        this(buf.readByte(), buf.readByte());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(action);
        buf.writeByte(value);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            SpeedControl.handleAction(player, action, value);
        }
    }
}
