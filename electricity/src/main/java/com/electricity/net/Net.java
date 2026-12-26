package com.electricity.net;

import com.electricity.ElectricityMod;
import com.electricity.block.LampBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.PanelBlockEntity;
import com.electricity.compat.Phone;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Paquets : actions nommées (« a ») dans les deux sens, et vue du réseau en binaire. */
public final class Net {
    public static final ResourceLocation UP = ElectricityMod.id("up"), DOWN = ElectricityMod.id("down"), VIEW = ElectricityMod.id("view");
    public static final int VIEW_RADIUS = 24;
    private static final int MAX = 4096;

    private Net() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(UP, (server, p, h, buf, rs) -> {
            CompoundTag t = buf.readNbt();
            if (t != null) server.execute(() -> handle(p, t));
        });
    }

    public static void toPlayer(ServerPlayer p, String action, CompoundTag t) {
        t.putString("a", action);
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeNbt(t);
        ServerPlayNetworking.send(p, DOWN, b);
    }

    private static void handle(ServerPlayer p, CompoundTag t) {
        if (p.isSpectator()) return;
        BlockPos pos = BlockPos.of(t.getLong("pos"));
        switch (t.getString("a")) {
            case "panel" -> {
                if (p.level().isLoaded(pos) && p.level().getBlockEntity(pos) instanceof PanelBlockEntity be) be.command(p, t);
            }
            case "lamp" -> {
                if (!p.level().isLoaded(pos) || !(p.level().getBlockEntity(pos) instanceof LampBlockEntity lamp) || !lamp.allows(p)) return;
                switch (t.getString("op")) {
                    case "out" -> {
                        LampBlock.unscrew(p.level(), pos, lamp, p);
                        lamp.refresh();
                    }
                    case "forget" -> {
                        for (LampBlockEntity l : lamp.run()) {
                            l.box = 0;
                            l.sync();
                        }
                    }
                    default -> lamp.apply(t);
                }
            }
            case "bord" -> com.electricity.bord.Flotte.handle(p, t);
            case "etabli" -> com.electricity.bord.EtabliEntity.handle(p, t);
            case "reseau" -> com.electricity.grid.Reseau.handle(p, t);
            case "eau" -> com.electricity.eau.ReseauEau.handle(p, t);
            case "hue" -> Phone.handle(p, t);
            default -> {}
        }
    }

    /** Réseau autour du joueur, envoyé seulement quand il tient le multimètre ou la mallette. */
    public static void view(ServerPlayer p) {
        List<Node> near = Grid.of(p.serverLevel()).around(p.blockPosition(), VIEW_RADIUS);
        if (near.size() > MAX) {
            near.sort(java.util.Comparator.comparingDouble(n -> BlockPos.of(n.pos).distSqr(p.blockPosition())));
            near = near.subList(0, MAX);
        }
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeVarInt(near.size());
        for (Node n : near) {
            int mask = 0, to = 6;
            for (int d = 0; d < 6; d++) if (n.near[d] != null) {
                mask |= 1 << d;
                if (n.near[d] == n.toward) to = d;
            }
            b.writeLong(n.pos);
            b.writeByte(n.kind.ordinal());
            b.writeByte(mask);
            b.writeByte(to);
            b.writeByte(n.kind == Node.Kind.CABLE ? n.busiest : n.circuit);
            b.writeByte(n.cable.ordinal());
            b.writeShort((int) (n.volts * 10));
            b.writeShort((int) Math.min(32000, n.amps * 100));
            b.writeShort((int) n.temp);
        }
        ServerPlayNetworking.send(p, VIEW, b);
    }
}
