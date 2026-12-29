package com.minephone;

import com.minephone.immo.Releve;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReleveTest {
    @Test
    void unCompteurInconnuOuRemplaceNeCompteRien() {
        assertEquals(0, Releve.ecart(false, 0, 50_000));
        assertEquals(0, Releve.ecart(true, 50_000, 12));
        assertEquals(250, Releve.ecart(true, 50_000, 50_250));
    }

    @Test
    void prixEnCentimes() {
        assertEquals(40, Releve.elec(2000, 20), 1e-9);
        assertEquals(200, Releve.eau(500, 400), 1e-9);
    }
}
