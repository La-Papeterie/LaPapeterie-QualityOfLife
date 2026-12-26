package com.electricity.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electricity.grid.Node.Kind;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SolverTest {
    private long id;
    private final List<String> events = new ArrayList<>();
    private final Solver.Events log = new Solver.Events() {
        public void power(Node l) { events.add("power " + l.live); }
        public void tripped(Node p, int c) { events.add("trip " + c); }
        public void burned(Node c) { events.add("burn"); }
    };

    private Node node(Kind k) { return new Node(++id, k, 63); }

    private static void join(Node a, Node b) {
        for (int i = 0; i < 6; i++) if (a.near[i] == null) { a.near[i] = b; break; }
        for (int i = 0; i < 6; i++) if (b.near[i] == null) { b.near[i] = a; break; }
    }

    /** Câble de n blocs entre a et b. */
    private List<Node> wire(Node a, Node b, int n, CableType t) {
        List<Node> out = new ArrayList<>();
        Node last = a;
        for (int i = 0; i < n; i++) {
            Node c = node(Kind.CABLE);
            c.cable = t;
            out.add(c);
            join(last, c);
            last = c;
        }
        join(last, b);
        return out;
    }

    private void run(Net net, double seconds) {
        for (double t = 0; t < seconds; t += 0.2) Solver.solve(net, 0.2, 0.004, log);
    }

    @Test
    void lampGetsNearly230VoltsAndCableCarriesItsCurrent() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), lamp = node(Kind.LAMP);
        dyn.watts = 3000;
        lamp.watts = 460;
        wire(dyn, panel, 5, CableType.MM25);
        List<Node> cable = wire(panel, lamp, 50, CableType.MM1_5);
        Net net = Solver.build(lamp);
        assertEquals(panel.pos, lamp.panel);
        assertEquals(Panel.LIGHTS, lamp.circuit);
        run(net, 5);
        assertTrue(lamp.live);
        // 2 A dans 50 m de 1,5 mm² : 3 V de chute.
        assertEquals(227, lamp.volts, 0.5);
        assertEquals(2, cable.get(20).amps, 0.05);
        assertEquals(0, cable.get(20).busiest);
        assertEquals(lamp.watts, dyn.output, 15);
    }

    /** Les voisins lointains d'un support sont après les six directions : le courant doit les suivre comme les autres. */
    @Test
    void overheadLineCarriesPower() {
        Node dyn = node(Kind.DYNAMO), a = node(Kind.PYLON), b = node(Kind.PYLON), panel = node(Kind.PANEL), lamp = node(Kind.LAMP);
        dyn.watts = 3000;
        lamp.watts = 100;
        wire(dyn, a, 3, CableType.MM25);
        a.near = java.util.Arrays.copyOf(a.near, 7);
        b.near = java.util.Arrays.copyOf(b.near, 7);
        a.near[6] = b;
        b.near[6] = a;
        wire(b, panel, 3, CableType.MM25);
        wire(panel, lamp, 3, CableType.MM1_5);
        Net net = Solver.build(lamp);
        run(net, 3);
        assertTrue(lamp.live);
        assertTrue(b.volts > 220);
        a.near[6] = b.near[6] = null;
        net = Solver.build(lamp);
        run(net, 3);
        assertFalse(lamp.live);
    }

    @Test
    void lackOfPowerLowersVoltageThenCuts() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), oven = node(Kind.FURNACE);
        dyn.watts = 2000;
        oven.watts = 2500;
        wire(dyn, panel, 2, CableType.MM25);
        wire(panel, oven, 2, CableType.MM6);
        Net net = Solver.build(dyn);
        run(net, 5);
        assertEquals(230 * Math.sqrt(0.8), oven.volts, 1.5);
        assertTrue(oven.live);
        dyn.watts = 500;
        run(net, 5);
        assertFalse(oven.live);
        dyn.watts = 0;
        run(net, 2);
        assertEquals(0, oven.volts);
        int n = events.size();
        run(net, 5);
        assertEquals(n, events.size(), "un réseau mort ne doit plus rien annoncer");
    }

    @Test
    void breakerTripsBeforeRightSizedCableBurns() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL);
        dyn.watts = 20000;
        wire(dyn, panel, 2, CableType.MM25);
        List<Node> cable = wire(panel, node(Kind.OUTLET), 3, CableType.MM1_5);
        Net net = Solver.build(dyn);
        Node outlet = net.loads.get(0);
        outlet.watts = 5750; // 25 A sur un 16 A
        run(net, 60);
        assertTrue(events.contains("trip 1"));
        assertFalse(events.contains("burn"));
        assertTrue(cable.get(0).temp < Solver.SMOKE);
        assertFalse(outlet.live);
        panel.board.circuits[1].set(true);
        outlet.watts = 1000;
        run(net, 2);
        assertTrue(outlet.live);
    }

    @Test
    void oversizedBreakerLetsThinCableBurn() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), outlet = node(Kind.OUTLET);
        dyn.watts = 20000;
        wire(dyn, panel, 2, CableType.MM25);
        wire(panel, outlet, 3, CableType.MM1_5);
        Net net = Solver.build(dyn);
        panel.board.circuits[1].amps = 32;
        outlet.watts = 7300;
        run(net, 60);
        assertTrue(events.contains("burn"));
        assertFalse(events.contains("trip 1"));
    }

    @Test
    void shortCircuitTripsAtOnce() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), outlet = node(Kind.OUTLET);
        dyn.watts = 100000;
        wire(dyn, panel, 1, CableType.MM25);
        wire(panel, outlet, 1, CableType.MM2_5);
        Net net = Solver.build(dyn);
        outlet.watts = 30000;
        Solver.solve(net, 0.2, 0.004, log);
        assertTrue(events.contains("trip 1"));
    }

    @Test
    void batteryStoresSunAndFeedsTheNight() {
        Node sun = node(Kind.SOLAR), bat = node(Kind.BATTERY), panel = node(Kind.PANEL), lamp = node(Kind.LAMP);
        sun.watts = 1000;
        lamp.watts = 100;
        join(sun, bat);
        wire(bat, panel, 2, CableType.MM6);
        wire(panel, lamp, 2, CableType.MM1_5);
        Net net = Solver.build(sun);
        for (int i = 0; i < 100; i++) Solver.solve(net, 0.2, 0.01, log);
        // 900 W pendant 1 h, rendement 95 %.
        assertEquals(855, bat.energy, 10);
        assertTrue(bat.output < 0);
        sun.watts = 0;
        double before = bat.energy;
        for (int i = 0; i < 100; i++) Solver.solve(net, 0.2, 0.01, log);
        assertTrue(lamp.live);
        assertEquals(before - 100, bat.energy, 3);
        bat.energy = 0;
        run(net, 1);
        assertFalse(lamp.live);
    }

    @Test
    void circuitsDoNotShareTheirConductors() {
        // Deux circuits de 12 A dans la même gaine de 1,5 mm² : chaque fil ne porte que 12 A.
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), a = node(Kind.OUTLET), b = node(Kind.OUTLET);
        dyn.watts = 20000;
        a.watts = b.watts = 2760;
        wire(dyn, panel, 1, CableType.MM25);
        List<Node> trunk = wire(panel, a, 4, CableType.MM1_5);
        join(trunk.get(2), b);
        Net net = Solver.build(dyn);
        b.circuit = 4;
        run(net, 30);
        assertEquals(12, trunk.get(0).amps, 0.5);
        assertTrue(a.live && b.live);
        b.circuit = 1;
        panel.board.circuits[1].amps = 32;
        run(net, 1);
        assertEquals(24, trunk.get(0).amps, 1);
    }

    @Test
    void cutCableKeepsTheCircuitOfItsAppliances() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), lamp = node(Kind.LAMP);
        dyn.watts = 1000;
        lamp.watts = 50;
        join(dyn, panel);
        List<Node> cable = wire(panel, lamp, 3, CableType.MM1_5);
        Net net = Solver.build(lamp);
        lamp.circuit = 7;
        run(net, 1);
        assertTrue(lamp.live);
        // On enlève le câble du milieu, puis on le remet.
        Node a = cable.get(0), b = cable.get(1), c = cable.get(2);
        for (Node n : net.nodes) n.net = null;
        for (Node[] p : new Node[][]{{a, b}, {b, a}, {c, b}, {b, c}}) for (int i = 0; i < 6; i++) if (p[0].near[i] == p[1]) p[0].near[i] = null;
        Net cut = Solver.build(lamp);
        run(cut, 1);
        assertFalse(lamp.live);
        assertEquals(panel.pos, lamp.panel);
        join(a, b);
        join(b, c);
        run(Solver.build(a), 1);
        assertTrue(lamp.live);
        assertEquals(7, lamp.circuit);
    }

    @Test
    void applianceInstalledBeforeItsCableJoinsTheGrid() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL), lamp = node(Kind.LAMP), cable = node(Kind.CABLE);
        dyn.watts = 1000;
        lamp.watts = 50;
        Solver.build(lamp);
        join(dyn, panel);
        Solver.build(dyn);
        join(panel, cable);
        join(cable, lamp);
        run(Solver.build(cable), 1);
        assertTrue(lamp.live);
    }

    @Test
    void eachHouseUsesItsNearestPanelOnASharedGrid() {
        Node dyn = node(Kind.DYNAMO), p1 = node(Kind.PANEL), p2 = node(Kind.PANEL), l1 = node(Kind.LAMP), l2 = node(Kind.LAMP);
        dyn.watts = 1000;
        l1.watts = l2.watts = 50;
        wire(dyn, p1, 3, CableType.MM25);
        wire(p1, p2, 10, CableType.MM25);
        wire(p1, l1, 2, CableType.MM1_5);
        wire(p2, l2, 2, CableType.MM1_5);
        Net net = Solver.build(l2);
        assertEquals(p1.pos, l1.panel);
        assertEquals(p2.pos, l2.panel);
        run(net, 1);
        assertTrue(l1.live && l2.live);
        p1.board.main.set(false);
        run(net, 1);
        assertFalse(l1.live);
        assertTrue(l2.live);
    }

    @Test
    void applianceBetweenTwoGridsStaysInTheFirst() {
        Node d1 = node(Kind.DYNAMO), p1 = node(Kind.PANEL), d2 = node(Kind.DYNAMO), p2 = node(Kind.PANEL), o = node(Kind.OUTLET);
        d1.watts = d2.watts = 1000;
        o.watts = 100;
        join(d1, p1);
        join(d2, p2);
        wire(p1, o, 1, CableType.MM2_5);
        wire(p2, o, 1, CableType.MM2_5);
        Net a = Solver.build(d1), b = Solver.build(d2);
        assertTrue(a.loads.contains(o));
        assertFalse(b.loads.contains(o));
        for (int i = 0; i < 20; i++) {
            Solver.solve(a, 0.2, 0.004, log);
            Solver.solve(b, 0.2, 0.004, log);
        }
        assertTrue(o.live);
        assertEquals(1, events.stream().filter(e -> e.startsWith("power")).count());
    }

    @Test
    void stripFeedsTheNextOne() {
        Node dyn = node(Kind.DYNAMO), panel = node(Kind.PANEL);
        dyn.watts = 3000;
        wire(dyn, panel, 2, CableType.MM25);
        List<Node> strips = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Node s = node(Kind.STRIP);
            s.watts = 5;
            if (i > 0) join(strips.get(i - 1), s);
            strips.add(s);
        }
        List<Node> cable = wire(panel, strips.get(0), 4, CableType.MM1_5);
        Net net = Solver.build(strips.get(19));
        run(net, 5);
        for (Node s : strips) {
            assertTrue(s.live);
            assertEquals(panel.pos, s.panel);
            assertEquals(Panel.LIGHTS, s.circuit);
        }
        // 20 rubans de 5 W : tout le courant passe par le seul câble.
        assertEquals(100 / 230.0, cable.get(0).amps, 0.02);
        assertEquals(100, dyn.output, 2);
        assertEquals(net, strips.get(19).net);
    }

    // ---------------------------------------------------------------- centrale, poste, tableau général, compteurs

    private static final int UP = 1, DOWN = 0;

    private static void bind(Node a, int sa, Node b, int sb) {
        a.near[sa] = b;
        b.near[sb] = a;
    }

    private Node cable(Node a, int sa, Node b, int sb) {
        Node c = node(Kind.CABLE);
        c.cable = CableType.MM25;
        bind(a, sa, c, 0);
        bind(c, 1, b, sb);
        return c;
    }

    private Node split(Kind k) {
        Node n = node(k);
        n.in = 1 << UP;
        return n;
    }

    /** Centrale → poste → tableau général → deux logements. */
    private final class Ville {
        final Node dyn = node(Kind.DYNAMO), poste = split(Kind.POSTE), tgbt = split(Kind.TGBT), p1 = split(Kind.PANEL), p2 = split(Kind.PANEL), l1 = node(Kind.LAMP), l2 = node(Kind.OUTLET);

        Ville() {
            dyn.watts = 20000;
            l1.watts = 100;
            l2.watts = 2000;
            cable(dyn, 2, poste, UP);
            cable(poste, DOWN, tgbt, UP);
            Node col = cable(tgbt, DOWN, p1, UP); // la même colonne montante dessert les deux compteurs
            Node suite = node(Kind.CABLE);
            suite.cable = CableType.MM25;
            bind(col, 2, suite, 0);
            bind(suite, 1, p2, UP);
            cable(p1, DOWN, l1, 1);
            cable(p2, DOWN, l2, 1);
        }
    }

    @Test
    void eachMeterCountsOnlyItsOwnHome() {
        Ville v = new Ville();
        Net net = Solver.build(v.l1);
        run(net, 5);
        assertEquals(v.p1.pos, v.l1.panel);
        assertEquals(v.p2.pos, v.l2.panel);
        assertTrue(v.l1.live && v.l2.live);
        assertEquals(100, v.p1.board.load, 3);
        assertEquals(2000, v.p2.board.load, 30);
        assertEquals(v.p1.board.load + v.p2.board.load, v.tgbt.out, 0.1);
        assertEquals(v.tgbt.out, v.poste.out, 0.1);
        assertEquals(v.tgbt, v.p1.up);
        assertEquals(v.poste, v.tgbt.up);
        assertEquals(null, v.poste.up);
    }

    @Test
    void cuttingTheMainBoardStopsEveryHomeBehindIt() {
        Ville v = new Ville();
        Net net = Solver.build(v.dyn);
        run(net, 3);
        v.tgbt.board.main.set(false);
        for (Node n : net.nodes) n.net = null;
        Net bas = Solver.build(v.l1), haut = Solver.build(v.dyn); // l'aval d'abord : il ne doit pas garder le tableau coupé
        assertFalse(haut.nodes.contains(v.l1));
        assertTrue(haut.nodes.contains(v.tgbt) && v.tgbt.net == haut);
        assertEquals(v.poste, v.tgbt.up);
        run(haut, 1);
        run(bas, 1);
        assertFalse(v.l1.live || v.l2.live);
        assertEquals(v.tgbt, v.p1.up, "coupé, il reste celui de ces logements");
        assertEquals(0, v.p2.board.load, 0.1);
        v.tgbt.board.main.set(true);
        for (Node n : haut.nodes) n.net = null;
        for (Node n : bas.nodes) n.net = null;
        run(Solver.build(v.dyn), 3);
        assertTrue(v.l1.live && v.l2.live);
    }

    @Test
    void anApplianceBeforeTheMeterIsNotCounted() {
        Ville v = new Ville();
        Node pirate = node(Kind.OUTLET);
        pirate.watts = 500;
        bind(v.p1.near[UP], 3, pirate, 0);
        run(Solver.build(v.dyn), 3);
        assertFalse(pirate.live);
        assertEquals(100, v.p1.board.load, 3);
    }

    @Test
    void quotaAndRemoteCutStopOneHomeOnly() {
        Ville v = new Ville();
        v.p2.board.quota = 1000;
        Net net = Solver.build(v.dyn);
        for (int i = 0; i < 100; i++) Solver.solve(net, 0.2, 0.01, log); // 2 kW pendant une heure
        assertEquals("quota", v.p2.board.cut(v.p2.energy));
        assertEquals(1000, v.p2.energy, 30);
        assertFalse(v.l2.live);
        assertTrue(v.l1.live);
        v.p2.board.index = v.p2.energy; // relevé : le compte repart
        run(net, 1);
        assertTrue(v.l2.live);
        v.p1.board.remote = true;
        run(net, 1);
        assertFalse(v.l1.live);
        assertTrue(v.l2.live);
    }

    /** Dix logements de 3 kW derrière un tableau général et un câble de 25 mm². */
    private void immeuble(Node poste, int side) {
        Node tgbt = split(Kind.TGBT), last = null;
        cable(poste, side, tgbt, UP);
        for (int i = 0; i < 10; i++) {
            Node p = split(Kind.PANEL), o = node(Kind.OUTLET), c = node(Kind.CABLE);
            o.watts = 3000;
            c.cable = CableType.MM25;
            if (last == null) bind(tgbt, DOWN, c, 0);
            else bind(last, 2, c, 0);
            bind(c, 1, p, UP);
            cable(p, DOWN, o, 1);
            last = c;
        }
    }

    @Test
    void aCrowdedBuildingTripsInsteadOfMelting() {
        Node dyn = node(Kind.DYNAMO), poste = split(Kind.POSTE);
        dyn.watts = 200000;
        cable(dyn, 2, poste, UP);
        immeuble(poste, DOWN);
        run(Solver.build(dyn), 120);
        assertFalse(events.contains("burn"));
        assertTrue(events.contains("trip -1"));
    }

    @Test
    void theHighVoltageLineCarriesAWholeDistrict() {
        Node dyn = node(Kind.DYNAMO), poste = split(Kind.POSTE);
        dyn.watts = 200000;
        Node c = cable(dyn, 2, poste, UP);
        for (int side : new int[]{0, 2, 3, 4}) { // quatre départs de 20 kW : bien plus que les 23 kW d'un câble en 230 V
            Node p = split(Kind.PANEL);
            p.board.main.amps = 100;
            p.near = new Node[13]; // sept circuits, un câble chacun
            for (int i = 0; i < 7; i++) {
                Node f = node(Kind.OUTLET);
                f.watts = 2800;
                cable(p, 6 + i, f, 1);
            }
            cable(poste, side, p, UP);
        }
        Net net = Solver.build(dyn);
        for (Node l : net.loads) l.circuit = 1 + net.loads.indexOf(l) % 7;
        run(net, 120);
        assertTrue(c.high);
        assertTrue(poste.out > 60000, "" + poste.out);
        assertTrue(c.temp < Solver.SMOKE, "" + c.temp);
        assertFalse(events.contains("burn"));
        assertFalse(events.contains("trip -1"));
    }

    @Test
    void aSubstationWiredBackwardsGivesNothing() {
        // Tout sur les sorties : la centrale d'un côté, le tableau général de l'autre
        Node dyn = node(Kind.DYNAMO), poste = split(Kind.POSTE), tgbt = split(Kind.TGBT);
        dyn.watts = 6000;
        cable(dyn, 2, poste, 4);
        cable(poste, 5, tgbt, UP);
        run(Solver.build(dyn), 2);
        assertFalse(poste.fed || tgbt.fed);
        assertEquals(0, tgbt.volts, 0.1);
        assertEquals(0, Solver.available(tgbt), 0.1);
    }

    @Test
    void theBoardShowsWhatTheGridCanReallyGive() {
        Ville v = new Ville();
        v.dyn.watts = 6000;
        run(Solver.build(v.dyn), 3);
        assertEquals(6000, Solver.available(v.tgbt), 10);
        assertEquals(6000 - 2000, Solver.available(v.p1), 10);
    }

    @Test
    void theFaultyCircuitTripsFirstAndAtOnce() {
        Ville v = new Ville();
        v.p2.board.main.amps = 26; // 6 kVA
        Node four = node(Kind.FURNACE), lampe = node(Kind.LAMP);
        four.watts = 7600;
        lampe.watts = 100;
        v.p2.near = java.util.Arrays.copyOf(v.p2.near, 8);
        cable(v.p2, 6, four, 1);
        cable(v.p2, 7, lampe, 1);
        v.l2.watts = 0;
        Net net = Solver.build(v.dyn);
        Solver.solve(net, 0.2, 0.004, log);
        assertTrue(events.contains("trip 2"), "le circuit Four");
        assertFalse(events.contains("trip -1"), "le reste du logement garde son courant");
        assertEquals(7600 / 230.0, v.p2.board.circuits[2].peak, 0.1);
        run(net, 1);
        assertTrue(lampe.live);
        assertFalse(four.live);
    }

    @Test
    void theSubscribedPowerIsNeverExceeded() {
        Ville v = new Ville();
        v.p2.board.main.amps = 26;
        Node four = node(Kind.FURNACE);
        four.watts = 5000;
        v.p2.near = java.util.Arrays.copyOf(v.p2.near, 7);
        cable(v.p2, 6, four, 1); // 5 kW et 2 kW : aucun circuit en faute, mais plus que 6 kVA
        Net net = Solver.build(v.dyn);
        Solver.solve(net, 0.2, 0.004, log);
        assertTrue(events.contains("trip -1"));
        assertEquals(0, v.p2.energy, 0.001);
        assertFalse(v.l2.live);
    }

    @Test
    void theMapKnowsWhatFeedsTheSubstation() {
        Ville v = new Ville();
        Net net = Solver.build(v.dyn);
        List<Node[]> l = Solver.links(net);
        assertEquals(1, l.size(), "la centrale et le poste, rien derrière le poste");
        assertTrue(java.util.Set.of(l.get(0)).equals(java.util.Set.of(v.dyn, v.poste)));
    }

    @Test
    void anOverloadedMainBoardTrips() {
        Ville v = new Ville();
        v.tgbt.board.main.amps = 5;
        run(Solver.build(v.dyn), 60);
        assertTrue(events.contains("trip -1"));
        assertFalse(v.tgbt.conducts());
    }
}
