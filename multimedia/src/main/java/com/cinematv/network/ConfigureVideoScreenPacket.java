package com.cinematv.network;

import com.cinematv.block.VideoScreenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.cinematv.forge.NetworkEvent;

import java.util.function.Supplier;

/** Client -> serveur : taille d'un "Screen", table DJ source (absente = la plus proche) et image (courbure, noirs, couleurs, netteté, lueur, fluidité). */
public record ConfigureVideoScreenPacket(BlockPos pos, int width, int height, BlockPos booth, int[] picture) {

    public static void encode(ConfigureVideoScreenPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.width);
        buf.writeVarInt(p.height);
        buf.writeBoolean(p.booth != null);
        if (p.booth != null) buf.writeBlockPos(p.booth);
        for (int i = 0; i < 6; i++) buf.writeByte(p.picture[i]);
    }

    public static ConfigureVideoScreenPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int w = buf.readVarInt(), h = buf.readVarInt();
        BlockPos booth = buf.readBoolean() ? buf.readBlockPos() : null;
        int[] pic = new int[6];
        for (int i = 0; i < 6; i++) pic[i] = buf.readByte();
        return new ConfigureVideoScreenPacket(pos, w, h, booth, pic);
    }

    public static void handle(ConfigureVideoScreenPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) return;
        var level = player.level();
        if (!level.isLoaded(p.pos) || player.distanceToSqr(p.pos.getCenter()) > 64 * 64) return;
        if (level.getBlockEntity(p.pos) instanceof VideoScreenBlockEntity be) {
            be.configure(p.width, p.height, p.booth);
            be.setPicture(p.picture[0], p.picture[1], p.picture[2], p.picture[3], p.picture[4], p.picture[5] != 0);
        }
    }
}
