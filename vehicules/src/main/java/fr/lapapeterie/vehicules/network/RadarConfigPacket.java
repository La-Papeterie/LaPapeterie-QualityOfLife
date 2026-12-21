package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.block.RadarBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** Client → serveur : nouveaux réglages d'un radar. */
public class RadarConfigPacket {
    public final BlockPos pos;
    public final int limit;
    public final int range;

    public RadarConfigPacket(BlockPos pos, int limit, int range) {
        this.pos = pos;
        this.limit = limit;
        this.range = range;
    }

    public RadarConfigPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(limit);
        buf.writeVarInt(range);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer player = context.get().getSender();
        if (player == null || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64
                || !(player.level().getBlockEntity(pos) instanceof RadarBlockEntity radar) || !radar.canManage(player)) {
            return;
        }
        radar.configure(limit, range);
        player.displayClientMessage(Component.literal("Radar réglé : " + radar.getLimit() + " km/h, portée "
                + radar.getRange() + " blocs.").withStyle(ChatFormatting.GREEN), true);
    }
}
