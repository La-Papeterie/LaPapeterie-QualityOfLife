package com.minephone;

import com.minephone.sante.Blessure;
import com.minephone.sante.Blessure.Cause;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlessureTest {
    @Test
    void selonLeCoup() {
        assertEquals(Set.of(), Blessure.de(Cause.CHUTE, 5.9f));
        assertEquals(Set.of(Blessure.FRACTURE), Blessure.de(Cause.CHUTE, 6));
        assertEquals(Set.of(Blessure.SAIGNEMENT), Blessure.de(Cause.ARME, 19));
        assertEquals(Set.of(Blessure.SAIGNEMENT), Blessure.de(Cause.CHOC, 8));
        assertEquals(Set.of(Blessure.SAIGNEMENT, Blessure.FRACTURE), Blessure.de(Cause.CHOC, 12));
        assertEquals(Set.of(Blessure.BRULURE), Blessure.de(Cause.FEU, 6));
        assertEquals(Set.of(), Blessure.de(Cause.AUTRE, 20)); // faim, soif, poison, saignement
    }
}
