package com.minephone;

import com.minephone.quetes.Mission;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionTest {
    private static final String ICI = "minecraft:overworld", NETHER = "minecraft:the_nether";

    private static Mission m(boolean active, int regle, boolean lieu, int nombre) {
        return new Mission("m", active, "", "", regle, lieu, ICI, 100, 64, 100, nombre, false);
    }

    @Test
    void lesMissionsSeSuivent() {
        assertEquals("banque", Mission.courante(Mission.DEPART, List.of()).id());
        assertEquals("mairie", Mission.courante(Mission.DEPART, List.of("banque")).id());
        assertNull(Mission.courante(Mission.DEPART, List.of("banque", "mairie", "explorer", "choix")));
        assertNull(Mission.courante(List.of(m(false, Mission.LIEU, true, 10)), List.of()));
    }

    @Test
    void ilFautArriverAuLieu() {
        Mission m = m(true, Mission.LIEU, true, 10);
        assertTrue(m.atteinte(ICI, 105, 64, 105, ICI, 0, 0));
        assertFalse(m.atteinte(ICI, 115, 64, 100, ICI, 0, 0));
        assertFalse(m.atteinte(ICI, 100, 80, 100, ICI, 0, 0));
        assertFalse(m.atteinte(NETHER, 100, 64, 100, ICI, 0, 0));
    }

    @Test
    void sansCoordonneesRienNeSeValide() {
        Mission m = new Mission("m", true, "", "", Mission.LIEU, false, "", 0, 0, 0, 64, true);
        assertFalse(m.atteinte("", 0, 0, 0, "", 0, 0));
        assertFalse(m.atteinte(ICI, 0, 0, 0, ICI, 0, 0));
        assertTrue(m.perdue());
        assertFalse(m(true, Mission.LIEU, true, 10).perdue());
        assertFalse(m(true, Mission.DISTANCE, false, 300).perdue());
    }

    @Test
    void explorerSeCompteDepuisLeDebutDeLaMission() {
        Mission m = m(true, Mission.DISTANCE, false, 300);
        assertFalse(m.atteinte(ICI, 1200, 64, 1000, ICI, 1000, 1000));
        assertTrue(m.atteinte(ICI, 1300, 64, 1000, ICI, 1000, 1000));
        assertFalse(m.atteinte(NETHER, 9999, 64, 0, ICI, 0, 0));
        assertFalse(m(true, Mission.JOUEUR, true, 64).atteinte(ICI, 100, 64, 100, ICI, 0, 0));
    }
}
