package com.electricity.grid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Fiche d'une coupure pour l'application du PC : où, quel disjoncteur, pourquoi. */
public final class Incidents {
    private Incidents() {}

    /** @param c circuit, ou -1 pour le général. {@code cause} : circuit, court, abonnement, general, quota, main, distance ou cable. */
    static CompoundTag of(Node n, int c, String cause, String titre, String detail) {
        CompoundTag t = new CompoundTag();
        t.putLong("ts", System.currentTimeMillis());
        t.putLong("p", n.pos);
        t.putInt("c", c);
        t.putString("k", cause);
        if (c >= 0) t.putString("cn", circuit(n.board, c));
        t.putString("n", n.board == null ? "Câble" : Reseau.name(n));
        t.putString("t", titre);
        t.putString("d", detail);
        return t;
    }

    private static String amps(double a) { return String.format(java.util.Locale.FRENCH, a >= 100 ? "%.0f A" : "%.1f A", a); }

    private static String watts(double w) { return w >= 1000 ? String.format(java.util.Locale.FRENCH, "%.1f kW", w / 1000) : Math.round(w) + " W"; }

    static String circuit(Panel b, int c) { return b.circuits[c].name.isEmpty() ? "Circuit " + (c + 1) : b.circuits[c].name; }

    static CompoundTag trip(Node n, int c) {
        Panel b = n.board;
        if (c >= 0) {
            Panel.Breaker d = b.circuits[c];
            boolean court = d.peak > 7 * d.amps;
            return of(n, c, court ? "court" : "circuit", (court ? "Court-circuit : " : "Trop d'appareils : ") + amps(d.peak) + " sur " + d.amps + " A", appareils(n, c));
        }
        if (n.kind == Node.Kind.PANEL) return of(n, -1, "abonnement", "Puissance souscrite dépassée : " + watts(b.main.peak * Solver.VOLTS) + " pour " + watts(b.main.amps * Solver.VOLTS), circuits(n));
        return of(n, -1, "general", "Trop de puissance : " + watts(b.main.peak * Solver.VOLTS) + " pour " + watts(b.main.amps * Solver.VOLTS), logements(n));
    }

    /** Coupé par quelqu'un, sur place ou depuis le PC. */
    public static CompoundTag parMain(Node n, int c, String qui, boolean loin) {
        return of(n, c, loin ? "distance" : "main", (loin ? "Coupé à distance par " : "Coupé à la main par ") + qui, c < 0 ? "" : circuit(n.board, c));
    }

    static CompoundTag burned(Node c) {
        BlockPos p = BlockPos.of(c.pos);
        return of(c, -1, "cable", "Un câble a fondu : " + amps(c.amps) + " sur " + Math.round(c.cable.maxAmps) + " A", "En " + p.getX() + ", " + p.getY() + ", " + p.getZ() + ". Il faut une section plus grosse.");
    }

    /** « 3 fours (7,5 kW), 1 lampe (9 W) ». */
    private static String appareils(Node n, int c) {
        Map<String, double[]> l = new TreeMap<>();
        if (n.net != null) for (Node o : n.net.loads) if (o.panel == n.pos && o.circuit == c && o.reached && o.watts > 0) {
            double[] v = l.computeIfAbsent(o.name.isEmpty() ? genre(o.kind) : o.name, k -> new double[2]);
            v[0]++;
            v[1] += o.watts;
        }
        return liste(l, true);
    }

    private static String genre(Node.Kind k) {
        return switch (k) {
            case LAMP -> "lampe";
            case STRIP -> "ruban LED";
            case FURNACE -> "four";
            case OUTLET -> "prise";
            default -> "appareil";
        };
    }

    private static String circuits(Node n) {
        Map<String, double[]> l = new TreeMap<>();
        if (n.net != null) for (Node o : n.net.loads) if (o.panel == n.pos && o.reached && o.watts > 0 && n.board.circuits[o.circuit].closed()) l.computeIfAbsent(circuit(n.board, o.circuit), k -> new double[]{1, 0})[1] += o.watts;
        return liste(l, false);
    }

    private static String logements(Node n) {
        Map<String, double[]> l = new TreeMap<>();
        if (n.net != null) for (Node p : n.net.panels) for (Node u = p.up; u != null; u = u.up) if (u == n && p.board.load > 0) l.put(Reseau.name(p), new double[]{1, p.board.load});
        return liste(l, false);
    }

    /** Les quatre plus gros, du plus fort au plus faible. */
    private static String liste(Map<String, double[]> l, boolean compte) {
        List<Map.Entry<String, double[]>> t = new ArrayList<>(l.entrySet());
        t.sort((a, b) -> Double.compare(b.getValue()[1], a.getValue()[1]));
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(4, t.size()); i++) {
            int nb = (int) t.get(i).getValue()[0];
            s.append(i == 0 ? "" : ", ").append(compte ? nb + " " : "").append(t.get(i).getKey()).append(compte && nb > 1 ? "s" : "").append(" (").append(watts(t.get(i).getValue()[1])).append(")");
        }
        return s.append(t.size() > 4 ? "…" : "").toString().replace("ruban LEDs", "rubans LED");
    }
}
