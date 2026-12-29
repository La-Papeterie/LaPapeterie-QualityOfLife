package fr.lapapeterie.vehicules.bord;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrajetTest {
    /** Roule à cette vitesse (m/s) avec ce débit (mB/s), par pas d'un tick. */
    private static void roule(Trajet t, double secondes, double ms, double debit) {
        for (int i = 0; i < Math.round(secondes * 20); i++) t.avance(ms / 20, .05, debit / 20);
    }

    @Test
    void moyenneEtInstantanee() {
        Trajet t = new Trajet();
        assertTrue(t.moyenne(1000) < 0 && t.autonomie(50_000) < 0);
        roule(t, 400, 25, 1.75); // 90 km/h, 7 L/100 km
        assertEquals(10_000, t.metres, .1);
        assertEquals(400, t.secondes, .01);
        assertEquals(7, t.moyenne(1000), .01);
        assertEquals(7, t.instantanee(1000), .01);
        assertEquals(50 / 7.0 * 100, t.autonomie(50_000), .5);
        assertTrue(!t.aLHeure());
    }

    @Test
    void lAutonomieSuitLaConduiteRecente() {
        Trajet t = new Trajet();
        roule(t, 400, 25, 1.75);
        roule(t, 400, 25, 3.5);
        assertEquals(10.5, t.moyenne(1000), .01);
        assertEquals(50 / 14.0 * 100, t.autonomie(50_000), 5);
    }

    @Test
    void leRalentiCompteDansLaMoyenneMaisPasDansLAutonomie() {
        Trajet t = new Trajet();
        roule(t, 400, 25, 1.75);
        double avant = t.autonomie(50_000);
        roule(t, 3600, 0, .25);
        assertTrue(t.aLHeure());
        assertEquals(.9, t.instantanee(1000), .001);
        assertEquals(avant, t.autonomie(50_000), 1e-9);
        assertEquals(16, t.moyenne(1000), .01);
    }

    @Test
    void remiseAZero() {
        Trajet t = new Trajet();
        roule(t, 400, 25, 1.75);
        t.zero();
        assertEquals(0, t.metres);
        assertTrue(t.moyenne(1000) < 0 && t.autonomie(50_000) > 0);
    }

    @Test
    void textes() {
        assertEquals("--", Trajet.nombre(-1));
        assertEquals("6,4", Trajet.nombre(6.42));
        assertEquals("100", Trajet.nombre(99.97));
        assertEquals("850 m", Trajet.distance(850));
        assertEquals("12,4 km", Trajet.distance(12_430));
        assertEquals("14 min", Trajet.duree(899));
        assertEquals("1 h 05", Trajet.duree(3900));
        assertEquals("kWh/100 km", Trajet.unite(true, false));
    }
}
