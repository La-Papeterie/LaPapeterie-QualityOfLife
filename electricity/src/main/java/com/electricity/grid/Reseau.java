package com.electricity.grid;

import com.electricity.ElectricityMod;
import com.minephone.api.BusinessApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerPlayer;

/** Gestion du réseau électrique depuis l'ordinateur : état de tout l'équipement d'un monde, coupures et compteurs. */
public final class Reseau {
    /** Type d'entreprise qui gère le réseau, avec les administrateurs. */
    public static final String ENERGIE = "energie";

    private Reseau() {}

    public static boolean manages(ServerPlayer p) {
        return p.hasPermissions(2) || p.server.isSingleplayerOwner(p.getGameProfile()) || BusinessApi.businessesOf(p.server, p.getUUID()).stream().anyMatch(b -> b.type().equals(ENERGIE));
    }

    public static String clean(String s) {
        s = s.replace("§", "").strip();
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    /** Nom donné, sinon le genre d'équipement et sa position. */
    public static String name(Node n) {
        if (!n.name.isEmpty()) return n.name;
        BlockPos p = BlockPos.of(n.pos);
        return (n.kind == Node.Kind.POSTE ? "Poste" : n.kind == Node.Kind.TGBT ? "TGBT" : "Compteur") + " " + p.getX() + ", " + p.getZ();
    }

    /** Équipements alimentés directement par celui-ci. */
    public static List<Node> children(Grid g, Node up) {
        List<Node> out = new ArrayList<>();
        for (Node n : g.equipment()) if (n.up == up) out.add(n);
        out.sort(java.util.Comparator.comparing(Reseau::name));
        return out;
    }

    /** Réglage d'un compteur ou d'un disjoncteur général. */
    public static void meter(Node n, CompoundTag t) {
        Panel b = n.board;
        double v = t.getDouble("v");
        switch (t.getString("op")) {
            case "limit" -> { // abonnement en kVA pour un compteur, calibre en ampères sinon
                if (n.kind == Node.Kind.PANEL) {
                    for (int k : Panel.ABONNEMENTS) if (k == (int) v) b.main.amps = (int) Math.round(k * 1000 / Solver.VOLTS);
                } else for (int a : n.kind == Node.Kind.TGBT ? Panel.TGBT_RATINGS : Panel.POSTE_RATINGS) if (a == (int) v) b.main.amps = a;
            }
            case "price" -> b.price = (int) Math.max(0, Math.min(10_000, v));
            case "quota" -> b.quota = Math.max(0, Math.min(1e6, v)) * 1000;
            case "index" -> b.index = n.energy;
            case "remote" -> b.remote = v > 0;
            default -> {}
        }
    }

    /** Demande de l'application du PC : « sync » (état), ou un réglage sur l'équipement {@code p}. */
    public static void handle(ServerPlayer p, CompoundTag t) {
        if (!manages(p)) {
            CompoundTag no = new CompoundTag();
            no.putBoolean("refused", true);
            com.electricity.net.Net.toPlayer(p, "reseau", no);
            return;
        }
        Grid g = Grid.of(p.serverLevel());
        Node n = g.get(t.getLong("p"));
        if (n != null && n.board != null) {
            switch (t.getString("op")) {
                case "cut" -> {
                    boolean on = t.getDouble("v") > 0;
                    if (n.kind.distributes()) g.cut(n, on);
                    else {
                        n.board.remote = !on;
                        if (on) n.board.main.set(true);
                    }
                    if (!on) g.signal(Incidents.parMain(n, -1, p.getGameProfile().getName(), true));
                    ElectricityMod.LOGGER.info("Réseau : {} {} par {}", name(n), on ? "remis" : "coupé", p.getGameProfile().getName());
                }
                case "arme" -> { // un seul circuit
                    int c = t.getInt("v");
                    if (n.kind == Node.Kind.PANEL && c >= 0 && c < Panel.CIRCUITS) n.board.circuits[c].set(true);
                }
                case "title" -> n.name = clean(t.getString("n"));
                default -> meter(n, t);
            }
            g.changed();
        }
        send(p, g, t.getBoolean("lines"));
    }

    private static void send(ServerPlayer p, Grid g, boolean lines) {
        CompoundTag out = new CompoundTag();
        ListTag list = new ListTag(), wires = new ListTag();
        List<Node> all = g.equipment();
        all.sort(java.util.Comparator.comparingInt(n -> n.kind.distributes() ? 0 : n.board != null ? 1 : 2)); // l'essentiel d'abord, si la liste est coupée
        java.util.Set<Net> nets = new java.util.HashSet<>();
        for (Node n : all) {
            if (lines && n.net != null && nets.add(n.net)) for (Node[] l : Solver.links(n.net)) wires.add(new LongArrayTag(new long[]{l[0].pos, l[1].pos, n.net.volts > 100 ? 1 : 0, 1}));
            if (n.kind == Node.Kind.PYLON) {
                if (lines) for (long o : n.lines) if (n.pos < o) wires.add(new LongArrayTag(new long[]{n.pos, o, n.volts > 100 ? 1 : 0, 0}));
                continue;
            }
            // shortcut: 1500 appareils au plus par monde dans l'application, à découper en pages au-delà
            if (list.size() >= 1500) continue;
            CompoundTag e = new CompoundTag();
            BlockPos b = BlockPos.of(n.pos);
            e.putLong("p", n.pos);
            e.putString("k", n.kind.name());
            e.putInt("x", b.getX());
            e.putInt("y", b.getY());
            e.putInt("z", b.getZ());
            e.putInt("g", System.identityHashCode(n.net)); // même réseau, même numéro
            if (n.board != null) {
                e.putString("n", name(n));
                if (n.up != null) e.putLong("up", n.up.pos);
                e.putDouble("w", n.board.load);
                e.putDouble("v", n.board.volts);
                e.putDouble("av", Solver.available(n));
                e.putInt("a", n.board.main.amps);
                e.putDouble("wh", n.energy);
                e.putDouble("used", n.board.used(n.energy));
                e.putInt("price", n.board.price);
                e.putDouble("quota", n.board.quota);
                e.putString("cut", n.board.cut(n.energy));
                e.putBoolean("tr", n.board.main.tripped);
                ListTag sautes = new ListTag();
                for (int c = 0; c < Panel.CIRCUITS; c++) if (n.board.circuits[c].tripped) {
                    CompoundTag s = new CompoundTag();
                    s.putInt("c", c);
                    s.putString("n", Incidents.circuit(n.board, c));
                    s.putInt("a", n.board.circuits[c].amps);
                    s.putDouble("pk", n.board.circuits[c].peak);
                    sautes.add(s);
                }
                if (!sautes.isEmpty()) e.put("cs", sautes);
            } else {
                e.putDouble("w", n.output);
                e.putDouble("max", n.kind == Node.Kind.BATTERY ? Solver.BATTERY_WATTS : n.watts);
                if (n.kind == Node.Kind.BATTERY) e.putDouble("soc", n.energy / n.capacity);
            }
            list.add(e);
        }
        out.put("list", list);
        ListTag log = new ListTag();
        log.addAll(g.incidents);
        out.put("log", log);
        if (lines) out.put("wires", wires);
        com.electricity.net.Net.toPlayer(p, "reseau", out);
    }
}
