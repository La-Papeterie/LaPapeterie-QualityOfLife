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
    /** Rapport entre la haute tension (48 kV) et le 230 V. */
    public static final double HT = 48_000 / 230.0;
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
        /** Un compteur vient d'atteindre sa limite de consommation. */
        default void quota(Node panel) {}
    }

    // ---------------------------------------------------------------- forme du réseau

    /** Réseau qui contient ce nœud ; range chaque élément trouvé et attribue un tableau aux appareils. */
    public static Net build(Node start) {
        Net net = new Net();
        int mark = ++marks;
        ArrayDeque<Node> queue = new ArrayDeque<>();
        // Un appareil ne conduit pas : partir d'un voisin qui conduit, sinon il resterait seul.
        Node root = start;
        if (!start.conducts()) for (Node n : start.near) if (n != null && n.conducts() && (!start.kind.distributes() || enters(n, start))) { root = n; break; }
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
                case POSTE, TGBT -> net.posts.add(n);
                default -> {}
            }
            if (!n.conducts()) continue;
            for (Node o : n.near) {
                if (o == null || o.mark == mark) continue;
                // Un poste coupé appartient au réseau de son arrivée, pas à celui qu'il alimentait.
                if (o.kind.distributes() && !o.conducts() && !enters(n, o)) continue;
                // Un appareil entre deux réseaux reste dans le premier ; s'il était seul (réseau dont il est l'origine), il rejoint celui-ci.
                if (o.net != null && o.net != net) {
                    if (o.conducts() || o.net.order.get(0) == o) net.absorbed.add(o.net);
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
     * Chemins appareil → tableau. Un tableau à deux bornes ne dessert que ce qui est sur ses départs, jusqu'au prochain poste, tableau
     * général ou tableau : chaque compteur a son logement. Un appareil que son tableau n'atteint plus prend le plus proche.
     * Si aucun ne l'atteint (câble coupé), il garde le sien et son circuit : il les retrouve une fois le câble réparé.
     */
    public static void assign(Net net) {
        net.links = null;
        for (Node l : net.loads) {
            l.path = List.of();
            l.reached = false;
        }
        java.util.Map<Node, List<Node>> best = new java.util.HashMap<>();
        java.util.Map<Node, Node> owner = new java.util.HashMap<>();
        for (Node p : net.panels) for (var e : reach(p, true).entrySet()) {
            Node l = e.getKey();
            if (!l.kind.load()) continue;
            List<Node> path = e.getValue();
            boolean mine = l.panel == p.pos, taken = owner.get(l) != null && owner.get(l).pos == l.panel;
            if (mine || !taken && (!best.containsKey(l) || path.size() < best.get(l).size())) {
                best.put(l, path);
                owner.put(l, p);
            }
        }
        for (Node l : net.loads) {
            Node p = owner.get(l);
            if (p == null) continue;
            l.reached = true;
            l.path = best.get(l);
            if (l.panel != p.pos) {
                l.panel = p.pos;
                l.circuit = Panel.circuitFor(l.kind);
            }
        }
        // Sens unique : des sources vers les logements, par l'entrée puis par la sortie de chaque équipement
        for (Node n : net.nodes) n.fed = false;
        ArrayDeque<Node> flow = new ArrayDeque<>();
        for (Node n : net.nodes) if (producer(n)) {
            n.fed = true;
            flow.add(n);
        }
        while (!flow.isEmpty()) {
            Node n = flow.poll();
            for (int i = 0; i < n.near.length; i++) {
                Node o = n.near[i];
                if (o == null || o.fed || n.splits() && !n.departs(i) || !enters(n, o)) continue;
                o.fed = true;
                if (o.conducts()) flow.add(o);
            }
        }
        // Haute tension : tout ce qui est relié à l'arrivée d'un poste
        for (Node n : net.nodes) n.high = false;
        ArrayDeque<Node> line = new ArrayDeque<>();
        for (Node d : net.posts) if (d.kind == Node.Kind.POSTE) for (int i = 0; i < d.near.length; i++) if (d.near[i] != null && !d.departs(i)) line.add(d.near[i]);
        while (!line.isEmpty()) {
            Node n = line.poll();
            if (n.high || n.board != null || !n.conducts()) continue;
            n.high = true;
            for (Node o : n.near) if (o != null) line.add(o);
        }
        // Qui alimente qui : du poste au tableau général, puis aux compteurs
        for (Node n : net.nodes) if (n.board != null) n.up = null;
        java.util.Map<Node, Integer> far = new java.util.HashMap<>();
        java.util.Set<Node> posts = new java.util.LinkedHashSet<>(net.posts);
        for (Node n : net.nodes) for (Node o : n.near) if (o != null && o.kind.distributes()) posts.add(o); // coupé : il est resté dans le réseau d'avant lui
        for (Node d : posts) for (var e : reach(d, false).entrySet()) {
            Node n = e.getKey();
            if (n.net != net || n == d || loops(d, n)) continue;
            int len = e.getValue().size();
            if (n.up == null || len < far.getOrDefault(n, Integer.MAX_VALUE)) {
                n.up = d;
                far.put(n, len);
            }
        }
    }

    /** Résistance vue en 230 V : en haute tension, le courant est HT fois plus faible. */
    private static double line(Node n) { return n.high ? n.ohms() / (HT * HT) : n.ohms(); }

    /** Puissance que cet équipement peut encore distribuer, la sienne comprise : ce que le réseau produit et n'est pas pris ailleurs, dans la limite de son disjoncteur (W). */
    public static double available(Node n) {
        if (n.net == null || !n.fed) return 0;
        return Math.min(n.board.main.amps * VOLTS, Math.max(n.board.load, n.net.supply - n.net.demand + n.board.load));
    }

    /** n alimente-t-il déjà d ? */
    private static boolean loops(Node d, Node n) {
        int k = 0;
        for (Node u = d; u != null && k++ < 32; u = u.up) if (u == n) return true;
        return false;
    }

    /**
     * Éléments atteints depuis les départs de cet équipement, avec les câbles traversés (du plus proche de l'élément au plus proche de l'équipement).
     * S'arrête aux autres équipements à deux bornes, qui ne comptent que si on y entre par leur arrivée.
     */
    private static java.util.Map<Node, List<Node>> reach(Node from, boolean loads) {
        int mark = ++marks;
        java.util.Map<Node, Node> prev = new java.util.HashMap<>();
        java.util.Map<Node, List<Node>> out = new java.util.HashMap<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();
        from.mark = mark;
        queue.add(from);
        while (!queue.isEmpty()) {
            Node n = queue.poll();
            for (int i = 0; i < n.near.length; i++) {
                Node o = n.near[i];
                if (o == null || o.mark == mark || n == from && !n.departs(i)) continue;
                boolean stop = o.splits() || o.kind.distributes();
                if (stop && !enters(n, o)) continue;
                o.mark = mark;
                prev.put(o, n);
                if (loads ? o.kind.load() : o.board != null) {
                    List<Node> path = new ArrayList<>();
                    for (Node c = n; c != null && c != from; c = prev.get(c)) path.add(c);
                    out.put(o, path);
                }
                if (o.kind.conducts && !stop) queue.add(o);
            }
        }
        return out;
    }

    /**
     * Ce que relient les câbles ordinaires entre les supports de ligne, les sources et les équipements sans rien au-dessus d'eux.
     * Chaque câble prend l'étiquette du plus proche ; deux étiquettes qui se touchent font une liaison.
     */
    static List<Node[]> links(Net net) {
        if (net.links != null) return net.links;
        java.util.Map<Node, Node> label = new java.util.HashMap<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();
        for (Node n : net.nodes) if (n.kind == Node.Kind.PYLON || n.kind.source() || n.kind == Node.Kind.BATTERY || n.board != null && n.up == null) {
            label.put(n, n);
            queue.add(n);
        }
        java.util.Set<Long> seen = new java.util.HashSet<>();
        List<Node[]> out = new ArrayList<>();
        while (!queue.isEmpty()) {
            Node n = queue.poll(), a = label.get(n);
            for (int i = 0; i < n.near.length; i++) {
                Node o = n.near[i];
                if (o == null || n.kind == Node.Kind.PYLON && o.kind == Node.Kind.PYLON || n.splits() && n.departs(i) || o.splits() && !enters(n, o)) continue;
                Node b = label.get(o);
                if (b == null) {
                    if (o.kind != Node.Kind.CABLE) continue;
                    label.put(o, a);
                    queue.add(o);
                } else if (a != b && !(producer(a) && producer(b)) && seen.add(Math.min(a.pos, b.pos) * 31 + Math.max(a.pos, b.pos))) out.add(new Node[]{a, b});
            }
        }
        return net.links = out;
    }

    private static boolean producer(Node n) { return n.kind.source() || n.kind == Node.Kind.BATTERY; }

    /** Vient-on de n par l'arrivée de o ? */
    private static boolean enters(Node n, Node o) {
        if (!o.splits()) return true;
        for (int i = 0; i < o.near.length; i++) if (o.near[i] == n && !o.departs(i)) return true;
        return false;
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

        protect(net, boards, events);

        // Demande
        double demand = 0;
        List<Node> served = new ArrayList<>();
        for (Node l : net.loads) {
            Node p = boards.get(l.panel);
            if (p == null || !p.fed || !l.reached || !p.board.cut(p.energy).isEmpty() || !p.board.circuits[l.circuit].closed()) {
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
            } else if (surplus - charging > 1 && b.energy < b.capacity - 0.5) {
                double w = Math.min(BATTERY_WATTS, Math.min(surplus - charging, (b.capacity - b.energy) / Math.max(hours, 1e-9)));
                b.output = -w;
                b.energy = Math.min(b.capacity, b.energy + w * BATTERY_YIELD * hours);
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
            if (n.leaf()) continue;
            n.parent.flow += n.flow;
        }
        double top = 0;
        for (Node n : net.order) {
            if (n.leaf()) continue;
            // Le courant monte vers le parent (flow > 0) : le parent est plus bas en tension.
            n.drop = n.parent == null ? 0 : n.parent.drop + n.flow * (line(n) + line(n.parent)) / 2;
            if ((n.kind.source() || n.kind == Node.Kind.BATTERY) && n.output > 0) top = Math.max(top, n.drop);
        }
        for (Node n : net.nodes) {
            if (n.leaf() || n.kind.load()) {
                if (n.kind.distributes()) n.volts = n.fed ? net.volts : 0;
                continue;
            }
            n.volts = net.volts <= 0 || !n.fed ? 0 : Math.max(0, net.volts - (top - n.drop));
            if (n.kind == Node.Kind.CABLE) {
                double a = Math.abs(n.flow);
                for (Node c : n.near) if (c != null && c.parent == n && c.conducts()) a = Math.max(a, Math.abs(c.flow));
                if (a > 0.005) {
                    n.amps = n.high ? a / HT : a;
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
            b.load = sum * p.volts;
            boolean under = b.quota > 0 && b.used(p.energy) < b.quota;
            p.energy += b.load * hours;
            if (under && b.used(p.energy) >= b.quota) events.quota(p);
            for (int i = 0; i < Panel.CIRCUITS; i++) b.circuits[i].load = amps[i];
            b.main.load = sum;
        }
        // Postes et tableaux généraux : ce que consomment tous les compteurs qui en dépendent
        for (Node d : net.posts) d.out = 0;
        for (Node p : net.panels) {
            int k = 0;
            for (Node u = p.up; u != null && k++ < 32; u = u.up) u.out += p.board.load;
        }
        for (Node d : net.posts) {
            d.board.volts = d.volts;
            d.board.load = d.out;
            d.energy += d.out * hours;
            // Il protège aussi les câbles branchés sur lui : trop chargés, il saute avant qu'ils fondent.
            double amps = d.out / Math.max(1, d.volts);
            for (Node c : d.near) if (c != null && c.kind == Node.Kind.CABLE) amps = Math.max(amps, c.amps / c.cable.maxAmps * d.board.main.amps);
            if (d.board.main.heatUp(amps, seconds)) events.tripped(d, -1);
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

    /** Compteurs : le circuit en faute saute d'abord ; le général seulement si le reste dépasse encore la puissance souscrite. Avant toute distribution : la limite n'est jamais franchie. */
    private static void protect(Net net, java.util.Map<Long, Node> boards, Events events) {
        if (net.sources.stream().allMatch(s -> s.watts < 1) && net.batteries.stream().allMatch(b -> b.energy <= 1)) return;
        java.util.Map<Node, double[]> wanted = new java.util.HashMap<>();
        for (Node l : net.loads) {
            Node p = boards.get(l.panel);
            if (p == null || !p.fed || !l.reached || !p.board.cut(p.energy).isEmpty() || !p.board.circuits[l.circuit].closed()) continue;
            wanted.computeIfAbsent(p, k -> new double[Panel.CIRCUITS])[l.circuit] += l.watts / VOLTS;
        }
        for (var e : wanted.entrySet()) {
            Panel b = e.getKey().board;
            double sum = 0;
            for (int i = 0; i < Panel.CIRCUITS; i++) {
                if (b.circuits[i].over(e.getValue()[i])) events.tripped(e.getKey(), i);
                else sum += e.getValue()[i];
            }
            if (b.main.over(sum)) events.tripped(e.getKey(), -1);
        }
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
