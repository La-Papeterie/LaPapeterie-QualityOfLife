package com.electricity.grid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Calcul d'un réseau 230 V.
 * <ul>
 *   <li>Les appareils sont résistifs : s'il manque de la puissance, la tension baisse au lieu de couper net.</li>
 *   <li>Le courant de chaque appareil suit son chemin jusqu'au tableau : chaque bloc de câble a son propre courant, sa chute de tension et sa température.</li>
 *   <li>Entre les sources et les tableaux, le courant suit l'arbre du réseau (somme des sous-arbres).</li>
 * </ul>
 */
public final class Solver {
    public static final double VOLTS = 230, MIN_VOLTS = 160, AMBIENT = 25;
    public static final double BATTERY_WH = 10_000, BATTERY_WATTS = 5_000, BATTERY_YIELD = 0.95;
    /** L'isolant fume au-delà de SMOKE et fond à BURN (°C). */
    public static final double SMOKE = 95, BURN = 160;

    private static int marks;

    private Solver() {}

    /** Événements d'un calcul, traités par le jeu. */
    public interface Events {
        void power(Node load);
        void tripped(Node panel, int circuit);
        void burned(Node cable);
    }

    // ---------------------------------------------------------------- forme du réseau

    /** Réseau qui contient ce nœud ; range chaque élément trouvé et attribue un tableau aux appareils. */
    public static Net build(Node start) {
        Net net = new Net();
        int mark = ++marks;
        ArrayDeque<Node> queue = new ArrayDeque<>();
        // Un appareil ne conduit pas : partir d'un voisin qui conduit, sinon il resterait seul.
        Node root = start;
        if (!start.kind.conducts) for (Node n : start.near) if (n != null && n.kind.conducts) { root = n; break; }
        if (root.net != null) net.absorbed.add(root.net);
        root.mark = mark;
        root.parent = null;
        queue.add(root);
        while (!queue.isEmpty()) {
            Node n = queue.poll();
            net.order.add(n);
            net.nodes.add(n);
            n.net = net;
            switch (n.kind) {
                case PANEL -> net.panels.add(n);
                case BATTERY -> net.batteries.add(n);
                case DYNAMO, SOLAR -> net.sources.add(n);
                case LAMP, OUTLET, FURNACE, FURNITURE, STRIP -> net.loads.add(n);
                default -> {}
            }
            if (!n.kind.conducts) continue;
            for (Node o : n.near) {
                if (o == null || o.mark == mark) continue;
                // Un appareil entre deux réseaux reste dans le premier ; s'il était seul (réseau dont il est l'origine), il rejoint celui-ci.
                if (o.net != null && o.net != net) {
                    if (o.kind.conducts || o.net.order.get(0) == o) net.absorbed.add(o.net);
                    else if (!net.absorbed.contains(o.net)) continue;
                }
                o.mark = mark;
                o.parent = n;
                queue.add(o);
            }
        }
        assign(net);
        return net;
    }

    /**
     * Chemins appareil → tableau ; un appareil dont le tableau n'est pas sur ce réseau prend le plus proche.
     * Sans aucun tableau (câble coupé), il garde le sien et son circuit : il les retrouve une fois le câble réparé.
     */
    public static void assign(Net net) {
        for (Node l : net.loads) l.path = List.of();
        if (net.panels.isEmpty()) return;
        List<Node> orphans = new ArrayList<>();
        for (Node l : net.loads) if (net.panels.stream().noneMatch(p -> p.pos == l.panel)) orphans.add(l);
        java.util.Map<Node, List<Node>> best = new java.util.HashMap<>();
        for (Node p : net.panels) {
            int mark = ++marks;
            java.util.Map<Node, Node> from = new java.util.HashMap<>();
            ArrayDeque<Node> queue = new ArrayDeque<>();
            p.mark = mark;
            queue.add(p);
            while (!queue.isEmpty()) {
                Node n = queue.poll();
                for (Node o : n.near) {
                    if (o == null || o.mark == mark) continue;
                    o.mark = mark;
                    from.put(o, n);
                    if (o.kind.conducts) queue.add(o);
                    if (o.kind.load() && (o.panel == p.pos || orphans.contains(o))) {
                        List<Node> path = new ArrayList<>();
                        for (Node c = from.get(o); c != null && c != p; c = from.get(c)) path.add(c);
                        if (o.panel == p.pos) o.path = path;
                        else if (!best.containsKey(o) || path.size() < best.get(o).size()) {
                            best.put(o, path);
                            o.path = path;
                            o.toward = p; // provisoire : tableau retenu
                        }
                    }
                }
            }
        }
        for (Node o : orphans) {
            if (best.containsKey(o)) {
                o.panel = o.toward.pos;
                o.circuit = Panel.circuitFor(o.kind);
            }
            o.toward = null;
        }
    }

    // ---------------------------------------------------------------- calcul

    /**
     * @param seconds durée réelle écoulée (chauffe des câbles et des disjoncteurs)
     * @param hours durée écoulée dans le monde (énergie des batteries et compteur)
     */
    public static void solve(Net net, double seconds, double hours, Events events) {
        for (Node n : net.nodes) {
            n.flow = 0;
            n.output = 0;
            n.toward = null;
            n.busiest = -2;
            n.amps = 0;
        }
        java.util.Map<Long, Node> boards = new java.util.HashMap<>();
        for (Node p : net.panels) boards.put(p.pos, p);

        // Demande
        double demand = 0;
        List<Node> served = new ArrayList<>();
        for (Node l : net.loads) {
            Node p = boards.get(l.panel);
            if (p == null || !p.board.main.closed() || !p.board.circuits[l.circuit].closed()) {
                power(l, 0, events);
                continue;
            }
            served.add(l);
            demand += l.watts;
        }

        // Offre : solaire, puis dynamos, puis batteries. Le surplus recharge les batteries.
        double supply = 0;
        for (Node s : net.sources) supply += s.watts;
        double reserve = 0;
        for (Node b : net.batteries) if (b.energy > 1) reserve += BATTERY_WATTS;
        double lack = Math.max(0, demand - supply), fromBattery = Math.min(lack, reserve);
        double available = supply + fromBattery;
        net.demand = demand;
        net.supply = supply + reserve;
        net.volts = supply + reserve < 5 ? 0 : demand <= available ? VOLTS : VOLTS * Math.sqrt(available / demand);
        double delivered = net.volts <= 0 ? 0 : demand * Math.pow(net.volts / VOLTS, 2);
        double surplus = net.volts <= 0 ? 0 : supply - Math.min(delivered, supply), charging = 0;

        for (Node b : net.batteries) {
            if (fromBattery > 0 && b.energy > 1) {
                b.output = fromBattery * BATTERY_WATTS / reserve;
                b.energy = Math.max(0, b.energy - b.output * hours);
            } else if (surplus - charging > 1 && b.energy < BATTERY_WH - 0.5) {
                double w = Math.min(BATTERY_WATTS, Math.min(surplus - charging, (BATTERY_WH - b.energy) / Math.max(hours, 1e-9)));
                b.output = -w;
                b.energy = Math.min(BATTERY_WH, b.energy + w * BATTERY_YIELD * hours);
                charging += w;
            }
        }
        double needed = Math.min(supply, delivered + charging - fromBattery);
        for (Node.Kind k : new Node.Kind[]{Node.Kind.SOLAR, Node.Kind.DYNAMO}) {
            double sum = 0;
            for (Node s : net.sources) if (s.kind == k) sum += s.watts;
            double take = Math.max(0, Math.min(sum, needed));
            for (Node s : net.sources) if (s.kind == k && sum > 0) s.output = take * s.watts / sum;
            needed -= take;
        }

        // Arrivée : courant dans l'arbre entre sources, batteries et tableaux.
        double v0 = Math.max(net.volts, 1);
        java.util.Map<Node, double[]> perPanel = new java.util.HashMap<>();
        for (Node p : net.panels) perPanel.put(p, new double[Panel.CIRCUITS]);
        for (Node l : served) {
            double last = l.volts > 50 ? Math.min(l.volts, net.volts) : net.volts;
            l.amps = l.watts / VOLTS * (last / VOLTS);
            perPanel.get(boards.get(l.panel))[l.circuit] += l.amps;
        }
        for (Node s : net.sources) s.flow = s.output / v0;
        for (Node b : net.batteries) b.flow = b.output / v0;
        for (Node p : net.panels) for (double a : perPanel.get(p)) p.flow -= a;
        for (Node n : net.nodes) if (n.kind.source() || n.kind == Node.Kind.BATTERY) n.amps = Math.abs(n.flow);
        for (int i = net.order.size() - 1; i > 0; i--) {
            Node n = net.order.get(i);
            if (n.kind.leaf()) continue;
            n.parent.flow += n.flow;
        }
        double top = 0;
        for (Node n : net.order) {
            if (n.kind.leaf()) continue;
            // Le courant monte vers le parent (flow > 0) : le parent est plus bas en tension.
            n.drop = n.parent == null ? 0 : n.parent.drop + n.flow * (n.ohms() + n.parent.ohms()) / 2;
            if ((n.kind.source() || n.kind == Node.Kind.BATTERY) && n.output > 0) top = Math.max(top, n.drop);
        }
        for (Node n : net.nodes) {
            if (n.kind.leaf() || n.kind.load()) continue;
            n.volts = net.volts <= 0 ? 0 : Math.max(0, net.volts - (top - n.drop));
            if (n.kind == Node.Kind.CABLE) {
                double a = Math.abs(n.flow);
                for (Node c : n.near) if (c != null && c.parent == n && c.kind.conducts) a = Math.max(a, Math.abs(c.flow));
                if (a > 0.005) {
                    n.amps = a;
                    n.busiest = -1;
                    n.toward = n.flow > 0 ? n.parent : biggestChild(n);
                }
            }
        }

        // Départs : un circuit après l'autre, chaque appareil charge les câbles de son chemin.
        java.util.Map<Long, List<Node>> groups = new java.util.HashMap<>();
        for (Node l : served) groups.computeIfAbsent((long) net.panels.indexOf(boards.get(l.panel)) << 8 | l.circuit, k -> new ArrayList<>()).add(l);
        for (List<Node> group : groups.values()) {
            for (Node l : group) for (Node c : l.path) c.share = 0;
            for (Node l : group) {
                Node to = l;
                for (Node c : l.path) {
                    c.share += l.amps;
                    c.next = to;
                    to = c;
                }
            }
            for (Node l : group) {
                double v = boards.get(l.panel).volts;
                for (Node c : l.path) {
                    v -= c.ohms() * c.share;
                    if (c.kind == Node.Kind.CABLE && c.share > c.amps) {
                        c.amps = c.share;
                        c.busiest = l.circuit;
                        c.toward = c.next;
                    }
                }
                // Moyenne avec la valeur précédente : le calcul converge sans osciller.
                power(l, Math.max(0, l.volts > 50 ? (v + l.volts) / 2 : v), events);
            }
        }

        // Chauffe et protections
        for (Node p : net.panels) {
            Panel b = p.board;
            double[] amps = perPanel.get(p);
            double sum = 0;
            for (double a : amps) sum += a;
            b.volts = p.volts;
            p.energy += sum * p.volts * hours;
            for (int i = 0; i < Panel.CIRCUITS; i++) if (b.circuits[i].heatUp(amps[i], seconds)) events.tripped(p, i);
            if (b.main.heatUp(sum, seconds)) events.tripped(p, -1);
        }
        List<Node> burned = new ArrayList<>();
        for (Node c : net.nodes) {
            if (c.kind != Node.Kind.CABLE) continue;
            double r = c.amps / c.cable.maxAmps, target = AMBIENT + 45 * r * r;
            c.temp += (target - c.temp) * Math.min(1, seconds / 12);
            if (c.temp >= BURN) burned.add(c);
        }
        // Un seul câble fond à la fois : le réseau est coupé là, la suite refroidit.
        if (!burned.isEmpty()) events.burned(Collections.max(burned, java.util.Comparator.comparingDouble(c -> c.temp)));
    }

    private static Node biggestChild(Node n) {
        Node best = null;
        for (Node c : n.near) if (c != null && c.parent == n && c.flow < 0 && (best == null || c.flow < best.flow)) best = c;
        return best;
    }

    private static void power(Node l, double volts, Events events) {
        // Un peu d'hystérésis : un appareil coupé ne revient qu'à une tension franchement bonne.
        boolean live = volts >= (l.live ? MIN_VOLTS : MIN_VOLTS + 15);
        boolean changed = live != l.live || Math.abs(volts - l.volts) > 4;
        double shown = l.volts;
        l.volts = volts;
        l.live = live;
        if (!live) l.amps = 0;
        if (changed || (volts == 0 && shown != 0)) events.power(l);
    }
}
