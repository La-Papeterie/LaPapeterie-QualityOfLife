package com.minephone;

import com.minephone.services.Rappels;
import org.junit.jupiter.api.Test;

import static com.minephone.services.Rappels.*;
import static org.junit.jupiter.api.Assertions.*;

class RappelsTest {
    @Test
    void echeances() {
        assertEquals(RIEN, echeance(21, 20, 5));
        assertEquals(BIENTOT, echeance(20, 20, 5));
        assertEquals(URGENT, echeance(5, 20, 5));
        assertEquals(URGENT, echeance(0, 20, 5));
        assertEquals(DEPASSE, echeance(-1, 20, 5));
    }

    @Test
    void entretiens() {
        assertEquals(RIEN, entretien(79));
        assertEquals(BIENTOT, entretien(80));
        assertEquals(URGENT, entretien(95));
        assertEquals(DEPASSE, entretien(100));
    }

    /** De neuf à expiré, jour après jour : trois messages, pas un de plus ; renouvelé, ça recommence. */
    @Test
    void unMessageParPalier() {
        for (int tour = 0; tour < 2; tour++) {
            int dit = 0, messages = 0;
            for (int reste = 140; reste > -30; reste--) {
                int n = echeance(reste, 20, 5);
                if (dire(n, dit)) messages++;
                dit = n;
            }
            assertEquals(3, messages);
        }
        assertFalse(dire(RIEN, DEPASSE));
        assertTrue(Rappels.texte("Assurance", -1).endsWith("expirée"));
    }
}
