package com.cinematv.network;

import com.cinematv.block.CineSignBlockEntity;
import com.cinematv.forge.NetworkEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Affiche ou panneau de cinéma : le serveur ouvre l'écran de réglage, le joueur renvoie ses réglages. */
public record CineSignPacket(BlockPos pos, CompoundTag config) {
    public static void encode(CineSignPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeNbt(p.config);
    }

    public static CineSignPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        CompoundTag t = buf.readNbt();
        return new CineSignPacket(pos, t == null ? new CompoundTag() : t);
    }

    public static void handle(CineSignPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) {
            com.cinematv.Plat.client(() -> () -> com.cinematv.client.ClientHooks.openCineSign(p.pos, p.config));
            return;
        }
        if (!p.config.contains("W") || !player.level().isLoaded(p.pos) || player.distanceToSqr(p.pos.getCenter()) > 64 * 64) return;
        if (player.level().getBlockEntity(p.pos) instanceof CineSignBlockEntity e && e.allows(player)) e.configure(p.config);
    }
}
