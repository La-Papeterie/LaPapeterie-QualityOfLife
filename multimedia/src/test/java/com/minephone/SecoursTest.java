package com.minephone;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SecoursTest {
    @Test
    void metiers() {
        assertEquals(Set.of("17"), Secours.services("Policier Police"));
        assertEquals(Set.of("17"), Secours.services("GENDARME"));
        assertEquals(Set.of("18"), Secours.services("Sapeur-pompier"));
        assertEquals(Set.of("15"), Secours.services("Médecin"));
        assertEquals(Set.of("15"), Secours.services("Ambulancière #SAMU"));
        assertEquals(Set.of("15", "18"), Secours.services("Infirmier pompier"));
        assertEquals(Set.of(), Secours.services("Pompiste"));
        assertEquals(Set.of(), Secours.services("Samurai"));
        assertEquals(Set.of(), Secours.services(""));
    }

    @Test
    void numeros() {
        assertEquals("15", Secours.service("112"));
        assertEquals("17", Secours.service("17"));
        assertEquals("", Secours.service("0612345678"));
        assertEquals("", Secours.service(""));
    }
}
