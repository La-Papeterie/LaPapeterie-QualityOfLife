package com.minephone;

import com.minephone.immo.Bail;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BailTest {
    @Test
    void montants() {
        assertEquals(0, Bail.centimes(""));
        assertEquals(120_000, Bail.centimes("1 200"));
        assertEquals(120_050, Bail.centimes("1200,5 €"));
        assertEquals(1_000, Bail.centimes("10."));
        assertEquals(-1, Bail.centimes("-5"));
        assertEquals(-1, Bail.centimes("12abc"));
        assertEquals(-1, Bail.centimes("999999999999"));
    }

    @Test
    void echeanceEtCommission() {
        assertFalse(Bail.echeance(6));
        assertTrue(Bail.echeance(7));
        assertEquals(500, Bail.commission(10_000));
        assertEquals(0, Bail.commission(19)); // jamais plus que le prix
    }
}
