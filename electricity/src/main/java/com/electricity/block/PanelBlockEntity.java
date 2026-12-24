package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.Panel;
import com.electricity.net.Net;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Écran du tableau : envoie l'état aux joueurs qui le regardent et applique leurs commandes. Les réglages sont dans la grille. */
public class PanelBlockEntity extends BlockEntity {
    private static final double REACH = 8;
    private final Set<ServerPlayer> viewers = new HashSet<>();
    private int ticks;

    public PanelBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.PANEL_ENTITY, pos, state); }

    private Node node() { return level instanceof ServerLevel sl ? Grid.of(sl).get(worldPosition) : null; }

    void open(ServerPlayer p) {
        viewers.add(p);
        send(p, true);
    }

    void tick() {
        if (viewers.isEmpty() || ++ticks % 5 != 0) return;
        viewers.removeIf(p -> p.isRemoved() || p.level() != level || p.distanceToSqr(worldPosition.getCenter()) > REACH * REACH);
        for (ServerPlayer p : viewers) send(p, false);
    }

    /** Un disjoncteur vient de sauter : -1 pour le général. */
    public void tripped(int circuit) {
        Node n = node();
        if (n == null) return;
        String name = circuit < 0 ? n.board.main.name : label(n.board, circuit);
        for (var p : level.players()) if (p.distanceToSqr(worldPosition.getCenter()) < 32 * 32) p.displayClientMessage(Component.translatable("msg.electricity.tripped", name).withStyle(ChatFormatting.RED), true);
    }

    public static String label(Panel b, int i) { return b.circuits[i].name.isEmpty() ? "C" + (i + 1) : b.circuits[i].name; }

    private void send(ServerPlayer p, boolean open) {
        Node n = node();
        if (n == null) return;
        CompoundTag t = new CompoundTag();
        t.putLong("pos", n.pos);
        t.putBoolean("open", open);
        t.putDouble("volts", n.board.volts);
        t.putDouble("wh", n.energy);
        t.put("main", breaker(n.board.main));
        ListTag l = new ListTag();
        for (Panel.Breaker b : n.board.circuits) l.add(breaker(b));
        t.put("circuits", l);
        ListTag devices = new ListTag(), sources = new ListTag();
        if (n.net != null) {
            t.putDouble("demand", n.net.demand);
            t.putDouble("supply", n.net.supply);
            t.putDouble("netVolts", n.net.volts);
            java.util.Set<Node> done = new java.util.HashSet<>();
            for (Node o : n.net.loads) if (o.panel == n.pos && done.add(o)) {
                CompoundTag d = base(o);
                d.putInt("c", o.circuit);
                d.putBoolean("live", o.live);
                // Une ligne de rubans compte pour un appareil.
                double w = 0;
                for (Node r : Grid.run(o)) if (r == o || r.panel == n.pos && done.add(r)) w += r.live ? r.watts * r.volts / 230 * r.volts / 230 : 0;
                d.putDouble("w", w);
                d.putDouble("v", o.volts);
                devices.add(d);
            }
            for (Node o : n.net.sources) sources.add(source(o, o.watts));
            for (Node o : n.net.batteries) sources.add(source(o, o.energy * com.electricity.grid.Solver.BATTERY_WH / o.capacity));
        }
        t.put("devices", devices);
        t.put("sources", sources);
        Net.toPlayer(p, "panel", t);
    }

    private static CompoundTag source(Node o, double max) {
        CompoundTag d = new CompoundTag();
        d.putString("kind", o.kind.name());
        d.putDouble("w", o.output);
        d.putDouble("max", max);
        return d;
    }

    private CompoundTag base(Node o) {
        CompoundTag d = new CompoundTag();
        BlockPos p = BlockPos.of(o.pos);
        d.putLong("p", o.pos);
        d.putString("kind", o.kind.name());
        String name = o.name;
        if (level.isLoaded(p)) {
            if (name.isEmpty() && level.getBlockEntity(p) instanceof LampBlockEntity lamp) name = lamp.name;
            d.putString("id", level.getBlockState(p).getBlock().getDescriptionId());
        }
        d.putString("name", name);
        d.putInt("dist", (int) Math.round(Math.sqrt(p.distSqr(worldPosition))));
        return d;
    }

    private static CompoundTag breaker(Panel.Breaker b) {
        CompoundTag t = new CompoundTag();
        t.putString("n", b.name);
        t.putInt("a", b.amps);
        t.putBoolean("on", b.on);
        t.putBoolean("tr", b.tripped);
        t.putDouble("i", b.load);
        t.putDouble("h", b.heat);
        return t;
    }

    /** Commande d'un joueur. */
    public void command(ServerPlayer p, CompoundTag t) {
        Node n = node();
        if (n == null || !viewers.contains(p) || p.distanceToSqr(worldPosition.getCenter()) > REACH * REACH) return;
        Grid grid = Grid.of((ServerLevel) level);
        int c = t.getInt("c");
        if (c < -1 || c >= Panel.CIRCUITS) return;
        Panel.Breaker b = c < 0 ? n.board.main : n.board.circuits[c];
        switch (t.getString("op")) {
            case "close" -> {
                viewers.remove(p);
                return;
            }
            case "toggle" -> {
                b.set(!b.on);
                level.playSound(null, worldPosition, ElectricityMod.BREAKER, SoundSource.BLOCKS, 0.6F, b.on ? 1.1F : 0.95F);
            }
            case "amps" -> {
                for (int a : Panel.RATINGS) if (c >= 0 && a == t.getInt("v")) b.amps = a;
            }
            case "name" -> {
                String s = t.getString("v").strip();
                if (c >= 0) b.name = s.length() > 18 ? s.substring(0, 18) : s;
            }
            case "assign" -> {
                Node o = grid.get(t.getLong("p"));
                if (c >= 0 && o != null && o.net == n.net && o.net != null && o.panel == n.pos) for (Node r : Grid.run(o)) grid.assign(r, n, c);
            }
            case "rename" -> {
                Node o = grid.get(t.getLong("p"));
                String s = t.getString("v").strip();
                if (o != null && o.panel == n.pos) o.name = s.length() > 24 ? s.substring(0, 24) : s;
            }
            default -> { return; }
        }
        grid.changed();
        send(p, false);
    }
}
