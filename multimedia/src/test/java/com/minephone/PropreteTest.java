package com.minephone;

import com.minephone.skills.Proprete;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PropreteTest {
    @Test
    void uneDoucheParJourSuffit() {
        assertEquals(100, Proprete.hygiene(0));
        assertEquals(100, Proprete.hygiene(1));
        assertEquals(50, Proprete.hygiene(2));
        assertEquals(0, Proprete.hygiene(Proprete.MAX));
        assertEquals(0, Proprete.hygiene(9));
    }

    @Test
    void paliers() {
        assertEquals(Proprete.PROPRE, Proprete.de(60));
        assertEquals(Proprete.NEGLIGE, Proprete.de(59));
        assertEquals(Proprete.SALE, Proprete.de(29));
        assertEquals(Proprete.CRASSEUX, Proprete.de(0));
        assertFalse(Proprete.NEGLIGE.sale());
        assertTrue(Proprete.SALE.sale());
        assertTrue(Proprete.CRASSEUX.sale());
    }

    @Test
    void menuAdmin() {
        for (int v = 0; v <= 100; v++) assertEquals(v, Proprete.hygiene(Proprete.jours(v)), .01);
    }
}
