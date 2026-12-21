package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Serveur → client : ouvre l'écran de personnalisation d'un totem (clé d'Immersive Vehicles). */
public class TotemStylePacket {
    public final BlockPos pos;
    public final int width;
    public final int height;
    public final boolean doubleSided;
    public final int accent;
    public final String stationName;

    public TotemStylePacket(BlockPos pos, int width, int height, boolean doubleSided, int accent, String stationName) {
        this.pos = pos;
        this.width = width;
        this.height = height;
        this.doubleSided = doubleSided;
        this.accent = accent;
        this.stationName = stationName;
    }

    public static TotemStylePacket of(PriceBoardBlockEntity totem) {
        return new TotemStylePacket(totem.getBlockPos(), totem.getWidth(), totem.getHeight(), totem.isDoubleSided(),
                totem.getAccentIndex(), totem.getStationName());
    }

    public TotemStylePacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readUtf(64));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(width);
        buf.writeVarInt(height);
        buf.writeBoolean(doubleSided);
        buf.writeVarInt(accent);
        buf.writeUtf(stationName, 64);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.ClientPacketHandler.handleTotemStyle(this))).run();
    }
}
