package com.electricity.eau;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AbonneTest {
    @Test
    void compteEtFacture() {
        Abonne a = new Abonne();
        for (int i = 0; i < 100; i++) assertFalse(a.seconde(40, 1, true)); // un robinet
        assertEquals(12, a.debit, 1e-6);
        assertEquals(1440, a.litres, 1e-6);
        assertEquals(5.76, a.montant(), 1e-6);
        a.index = a.litres;
        assertEquals(0, a.montant(), 1e-9);
        a.seconde(0, 0, true);
        a.seconde(40, 1, false); // pas d'arrivée d'eau
        assertEquals(1440, a.litres, 1e-6);
        assertEquals(0, a.coule);
    }

    @Test
    void coupures() {
        Abonne a = new Abonne();
        a.vanne = true;
        a.seconde(40, 1, true);
        assertEquals(0, a.litres);
        assertEquals("vanne", a.raison());
        a.vanne = false;
        a.coupe = true;
        assertEquals("reseau", a.raison());
        a.coupe = false;
        a.limite = 100;
        int n = 0;
        while (!a.seconde(40, 1, true)) assertTrue(++n < 20);
        assertEquals("limite", a.raison());
        double l = a.litres;
        assertFalse(a.seconde(40, 1, true)); // prévenu une seule fois, plus rien ne coule
        assertEquals(l, a.litres);
        a.index = a.litres; // nouveau relevé
        assertTrue(a.ouvert());
        for (int i = 0; i < Abonne.FUITE; i++) {
            a.limite = 0;
            a.seconde(40, 1, true);
        }
        assertTrue(a.coule >= Abonne.FUITE);
    }
}
