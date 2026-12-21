package fr.lapapeterie.vehicules.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Serveur → client : ouvre l'écran de réglage d'un radar. */
public class RadarStatePacket {
    public final BlockPos pos;
    public final int limit;
    public final int range;
    public final long flashCount;

    public RadarStatePacket(BlockPos pos, int limit, int range, long flashCount) {
        this.pos = pos;
        this.limit = limit;
        this.range = range;
        this.flashCount = flashCount;
    }

    public RadarStatePacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readLong());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(limit);
        buf.writeVarInt(range);
        buf.writeLong(flashCount);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.ClientPacketHandler.handleRadar(this))).run();
    }
}
