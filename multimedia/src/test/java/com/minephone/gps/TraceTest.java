package com.minephone.gps;

import static org.junit.jupiter.api.Assertions.*;

import com.minephone.gps.Trace.Ouvrage;
import com.minephone.gps.Trace.Point;
import java.util.List;
import org.junit.jupiter.api.Test;

class TraceTest {
    private static final int SURFACE = Integer.MIN_VALUE;

    private static int[] p(int x, int z) { return new int[]{x, SURFACE, z}; }

    /** Colline de 20 blocs entre x = 40 et x = 80. */
    private static int colline(int x, int z) { return x <= 40 || x >= 80 ? 64 : 64 + 20 - Math.abs(60 - x); }

    private static double hauteur(List<Point> l, double x) {
        for (int i = 1; i < l.size(); i++) if (x <= l.get(i).x()) {
            Point a = l.get(i - 1), b = l.get(i);
            return a.y() + (b.y() - a.y()) * (x - a.x()) / (b.x() - a.x());
        }
        return l.get(l.size() - 1).y();
    }

    @Test
    void laRouteSuitLeSol() {
        List<Point> l = Trace.pose(List.of(p(0, 0), p(120, 0)), List.of(), TraceTest::colline);
        for (int x = 0; x <= 120; x++) assertEquals(colline(x, 0), hauteur(l, x), 2.5, "x = " + x);
        assertFalse(l.get(0).auto());
        assertFalse(l.get(l.size() - 1).auto());
        assertTrue(l.size() < 12, "terrain plat : pas de points inutiles, " + l.size());
    }

    @Test
    void unTerrainPlatNAjouteRien() {
        assertEquals(2, Trace.pose(List.of(p(0, 0), p(300, 40)), List.of(), (x, z) -> 70).size());
    }

    @Test
    void leTunnelPasseSousLaColline() {
        List<Point> l = Trace.pose(List.of(p(0, 0), p(120, 0)), List.of(new Ouvrage(Trace.TUNNEL, 36, 84)), TraceTest::colline);
        assertEquals(64, hauteur(l, 60), 0.6);
    }

    @Test
    void unArbreNeFaitPasDeBosse() {
        List<Point> l = Trace.pose(List.of(p(0, 0), p(100, 0)), List.of(), (x, z) -> x == 48 ? 75 : 64);
        for (Point q : l) assertEquals(64, q.y());
    }

    @Test
    void laHauteurDonneeEstGardee() {
        List<Point> l = Trace.pose(List.of(new int[]{0, 80, 0}, p(50, 0)), List.of(), (x, z) -> 64);
        assertEquals(80, l.get(0).y());
        assertEquals(64, l.get(l.size() - 1).y());
    }

    @Test
    void lesOuvragesNeSeChevauchentPas() {
        List<Ouvrage> l = Trace.propres(List.of(new Ouvrage(Trace.PONT, 10, 60), new Ouvrage(Trace.TUNNEL, 40, 30), new Ouvrage(Trace.PONT, 90, 400), new Ouvrage("bac", 0, 9)), 100);
        assertEquals(List.of(new Ouvrage(Trace.PONT, 10, 30), new Ouvrage(Trace.TUNNEL, 30, 40), new Ouvrage(Trace.PONT, 40, 60), new Ouvrage(Trace.PONT, 90, 100)), l);
        assertEquals(Trace.TUNNEL, Trace.a(l, 35));
        assertEquals("", Trace.a(l, 70));
    }
}
