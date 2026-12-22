package com.cinematv.network;

import com.cinematv.cinema.CinemaServer;
import com.cinematv.forge.NetworkEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Logiciel de gestion du cinéma : demande d'un joueur pour la salle {@code pos} (JSON), et réponse de l'heure du serveur. */
public record CinemaPacket(BlockPos pos, String json) {
    private static final int MAX = 8192;

    public static void encode(CinemaPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeUtf(p.json, MAX);
    }

    public static CinemaPacket decode(FriendlyByteBuf buf) {
        return new CinemaPacket(buf.readBlockPos(), buf.readUtf(MAX));
    }

    public static void handle(CinemaPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender != null) CinemaServer.handle(sender, p);
        else com.cinematv.Plat.client(() -> () -> com.cinematv.client.cinema.CinemaClient.clock(p.json()));
    }
}
