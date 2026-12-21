package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.block.PriceBoardBlock;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** Client → serveur : nouvelle apparence d'un totem (taille, double face, couleur). */
public class TotemStyleSavePacket {
    public final BlockPos pos;
    public final int width;
    public final int height;
    public final boolean doubleSided;
    public final int accent;

    public TotemStyleSavePacket(BlockPos pos, int width, int height, boolean doubleSided, int accent) {
        this.pos = pos;
        this.width = width;
        this.height = height;
        this.doubleSided = doubleSided;
        this.accent = accent;
    }

    public TotemStyleSavePacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(width);
        buf.writeVarInt(height);
        buf.writeBoolean(doubleSided);
        buf.writeVarInt(accent);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer player = context.get().getSender();
        if (player == null || player.distanceToSqr(Vec3.atCenterOf(pos)) > 16 * 16
                || !(player.level().getBlockEntity(pos) instanceof PriceBoardBlockEntity totem) || !totem.canEditPrices(player)) {
            return;
        }
        String error = PriceBoardBlock.applyStyle(totem, width, height, doubleSided, accent);
        if (error != null) {
            player.displayClientMessage(Component.literal(error).withStyle(ChatFormatting.RED), false);
        } else {
            player.displayClientMessage(Component.literal("Totem personnalisé : " + totem.getWidth() + " × " + totem.getHeight()
                    + (totem.isDoubleSided() ? ", prix des deux côtés." : ", prix d'un seul côté.")).withStyle(ChatFormatting.GREEN), true);
        }
    }
}
