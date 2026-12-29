package fr.lapapeterie.vehicules.livraison;

import fr.lapapeterie.vehicules.livraison.Places.Gabarit;
import fr.lapapeterie.vehicules.livraison.Places.Place;
import fr.lapapeterie.vehicules.livraison.Places.Voie;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlacesTest {
    private static final Gabarit G = new Gabarit(2.5, 1, 1.5, .5);
    /** Rue vers le sud (z croissant), large de 8. */
    private static final double[][] SUD = {{0, 64, 0}, {0, 64, 100}};

    @Test
    void bordDroitDansLeSensDeLaRue() {
        Place p = Places.rues(List.of(new Voie(SUD, 8, 1)), 10, 64, 50, G, 64).get(0);
        assertEquals(50, p.z(), 1e-6);
        assertEquals(-2.7, p.x(), 1e-6); // 4 - 1 - 0.3, à l'ouest
        assertEquals(0, p.lacet(), 1e-6);
    }

    @Test
    void sensInverseEtDoubleSens() {
        for (Place p : Places.rues(List.of(new Voie(SUD, 8, -1)), 0, 64, 50, G, 64)) {
            assertEquals(2.7, p.x(), 1e-6);
            assertEquals(180, Math.abs(p.lacet()), 1e-6);
        }
        Place p = Places.rues(List.of(new Voie(SUD, 8, 0)), 10, 64, 50, G, 64).get(0);
        assertEquals(2.7, p.x(), 1e-6, "le bord du côté du joueur d'abord");
    }

    @Test
    void trieesDansLeRayonEtHorsDesCarrefours() {
        List<Place> l = Places.rues(List.of(new Voie(SUD, 8, 0)), 3, 64, 2, G, 40);
        assertFalse(l.isEmpty());
        double avant = 0;
        for (Place p : l) {
            double d = Math.hypot(p.x() - 3, p.z() - 2);
            assertTrue(d >= avant - 1e-9);
            assertTrue(p.z() >= 6 && p.z() <= 94);
            assertTrue(p.z() <= 42.1);
            avant = d;
        }
        assertTrue(Places.rues(List.of(new Voie(SUD, 8, 0)), 500, 64, 50, G, 64).isEmpty());
        assertTrue(Places.rues(List.of(new Voie(SUD, 8, 0)), 0, 120, 50, G, 64).isEmpty(), "rue bien plus bas");
    }

    @Test
    void rueCoudee() {
        double[][] coude = {{0, 64, 0}, {0, 64, 20}, {0, 64, 20}, {40, 64, 20}};
        Place p = Places.rues(List.of(new Voie(coude, 3, 1)), 25, 64, 22, G, 64).get(0);
        assertEquals(90, p.lacet(), 1e-6); // vers l'est
        assertEquals(20.2, p.z(), 1e-6);   // la droite est au sud
    }

    @Test
    void blocsDeRouteDansLaLongueur() {
        Places.Route r = (x, z) -> x >= 0 && x < 4 && Math.abs(z) < 60;
        List<Place> l = Places.blocs(r, 10, 64, 0, G, 24);
        assertEquals(3.5, l.get(0).x(), 1e-6);
        assertEquals(0, l.get(0).lacet() % 180, 1e-6);
        assertTrue(Places.blocs((x, z) -> x == 0 && z == 0, 0, 64, 0, G, 24).isEmpty(), "un bloc isolé n'est pas une route");
    }

    @Test
    void rectangles() {
        assertTrue(Places.touche(0, 0, 0, 2.5, 1, 1.5, 0, 0, 2.5, 1));
        assertFalse(Places.touche(0, 0, 0, 2.5, 1, 2.1, 0, 0, 2.5, 1));
        assertTrue(Places.touche(0, 0, 0, 2.5, 1, 3.4, 0, 90, 2.5, 1), "l'autre est en travers");
        assertFalse(Places.touche(0, 0, 45, 2.5, 1, 2.6, -2.6, 45, 2.5, 1), "côte à côte en biais");
        assertTrue(Places.touche(0, 0, 45, 2.5, 1, 2.6, 2.6, 45, 2.5, 1), "l'un derrière l'autre en biais");
    }

    @Test
    void chaussee() {
        assertTrue(Places.chaussee("flenixroads:road_block_fine"));
        assertFalse(Places.chaussee("flenixroads:sidewalk"));
        assertFalse(Places.chaussee("minecraft:road_block"));
    }
}
