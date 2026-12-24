package com.minephone;

import com.minephone.services.Tarifs;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TarifsTest {
    @Test
    void prix() {
        assertEquals(300, Tarifs.taxi(0));
        assertEquals(1_300, Tarifs.taxi(1_000));
        assertEquals(50_000, Tarifs.taxi(1e9));
        assertEquals(300, Tarifs.taxi(-5));
    }

    @Test
    void voiture() {
        assertEquals(50, Tarifs.usure(10_000));
        assertEquals(100, Tarifs.usure(1e9));
        assertEquals("", Tarifs.refus(70, 79, 0));
        assertEquals("pneu à plat", Tarifs.refus(100, 0, 1));
        assertEquals("carrosserie sous 70 %", Tarifs.refus(69, 0, 0));
        assertEquals("entretien à faire", Tarifs.refus(100, 80, 0));
        assertEquals(128, Tarifs.assure(100, 0));
        assertEquals(156, Tarifs.assure(100, 128));
        assertEquals(-1, Tarifs.assure(100, 156));
    }

    @Test
    void metiers() {
        assertEquals(Set.of("taxi"), Secours.prestations("Chauffeur de taxi"));
        assertEquals(Set.of("taxi"), Secours.prestations("VTC"));
        assertEquals(Set.of("depannage"), Secours.prestations("Mécanicien"));
        assertEquals(Set.of("depannage"), Secours.prestations("Garagiste"));
        assertEquals(Set.of(), Secours.prestations("Chauffeur routier"));
        assertEquals("", Secours.service("taxi")); // ne se compose pas au clavier
    }
}
