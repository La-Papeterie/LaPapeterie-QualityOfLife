package com.minephone;

import com.minephone.server.Tournee;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TourneeTest {
    @Test
    void deProcheEnProche() {
        assertEquals(List.of(1, 2, 0), Tournee.ordre(0, 0, List.of(new double[]{200, 0}, new double[]{20, 0}, new double[]{100, 0})));
    }

    @Test
    void uneRangeeNeCompteQuUneFois() {
        List<double[]> l = new ArrayList<>();
        for (int i = 0; i < 10; i++) l.add(new double[]{i, 0});
        assertEquals(1, Tournee.ordre(0, 0, l).size());
    }

    @Test
    void tailleEtPaiePlafonnees() {
        List<double[]> l = new ArrayList<>();
        for (int i = 0; i < 30; i++) l.add(new double[]{i * 5000, 0});
        assertEquals(Tournee.MAX, Tournee.ordre(0, 0, l).size());
        assertEquals(6000, Tournee.gain(l));
        assertEquals(3 * 300 + 400, Tournee.gain(List.of(new double[]{0, 0}, new double[]{100, 0}, new double[]{200, 0})));
        assertTrue(Tournee.gain(List.of()) == 0);
    }
}
