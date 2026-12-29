package fr.lapapeterie.qualityoflife.noir;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class NoirTest {
    @Test
    void leReglageDuJoueurEstGarde() {
        var m = ReglagesShaders.noir(Map.of("CAVE_LIGHTING", "50", "SHADOW_QUALITY", "1"));
        assertEquals("50", m.get("CAVE_LIGHTING"));
        assertEquals("1", m.get("SHADOW_QUALITY"));
        assertEquals("false", m.get("CAVE_FOG"));
        assertEquals("-1", m.get("BLOOM_ENABLED"));
    }

    @Test
    void lesPortesAjoureesLaissentPasserLeJour() {
        assertTrue(Portes.ajouree("saloon_door"));
        assertTrue(Portes.ajouree("jail_door"));
        assertFalse(Portes.ajouree("oak_door"));
        assertFalse(Portes.ajouree("interior_door"));
        assertTrue(Portes.garage("malisisdoors:garage_door_roller"));
        assertFalse(Portes.garage("malisisdoors:doorbell"));
        assertTrue(Portes.ajouree("garage_door_glass"));
        assertFalse(Portes.ajouree("garage_door_windows"));
    }
}
