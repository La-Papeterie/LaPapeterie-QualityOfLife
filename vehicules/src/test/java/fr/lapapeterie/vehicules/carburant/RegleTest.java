package fr.lapapeterie.vehicules.carburant;

import com.google.gson.JsonParser;
import fr.lapapeterie.vehicules.carburant.Regle.Famille;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;

import static org.junit.jupiter.api.Assertions.*;

class RegleTest {
    private static final String[] FLUIDES = {"diesel", "biodiesel", "gasoline", "ethanol", "electricity", "lava", "oil", "creosote"};

    private static String acceptes(Regle r) {
        StringBuilder s = new StringBuilder();
        for (String f : FLUIDES) if (r.accepte(f)) s.append(f).append(' ');
        return s.toString().trim();
    }

    @Test
    void famillesDesPacks() {
        assertEquals(Famille.GAZOLE, Regle.famille(false, "diesel"));
        assertEquals(Famille.GAZOLE, Regle.famille(false, "Diesel"));
        assertEquals(Famille.ESSENCE, Regle.famille(false, "gasoline"));
        assertEquals(Famille.ELECTRIQUE, Regle.famille(true, null));
        assertEquals(Famille.AUTRE, Regle.famille(false, null));
    }

    @Test
    void chaqueMoteurSonCarburant() {
        assertEquals("diesel biodiesel", acceptes(new Regle(Famille.GAZOLE, false, false)));
        assertEquals("gasoline", acceptes(new Regle(Famille.ESSENCE, false, false)));
        assertEquals("ethanol", acceptes(new Regle(Famille.ESSENCE, true, false)));
        assertEquals("electricity", acceptes(new Regle(Famille.ELECTRIQUE, false, false)));
        assertFalse(new Regle(Famille.AUTRE, false, false).accepte("lava"));
    }

    @Test
    void uneConversionNeSertQuALEssence() {
        assertEquals("diesel biodiesel", acceptes(new Regle(Famille.GAZOLE, true, true)));
        assertEquals("electricity", acceptes(new Regle(Famille.ELECTRIQUE, true, true)));
    }

    @Test
    void lesSportivesRefusentLeSp95() {
        Regle r = new Regle(Famille.ESSENCE, false, true);
        assertFalse(r.accepte("gasoline", "SP95-E10", true));
        assertTrue(r.accepte("gasoline", "SP98", true));
        assertTrue(r.accepte("gasoline", "Essence", false), "sans SP98 en vente, elle doit pouvoir faire le plein");
        assertTrue(new Regle(Famille.ESSENCE, false, false).accepte("gasoline", "SP95-E10", true));
        Regle e85 = new Regle(Famille.ESSENCE, true, true);
        assertTrue(e85.accepte("ethanol", "E85 (Superéthanol)", true));
        assertFalse(e85.accepte("gasoline", "SP98", true));
    }

    @Test
    void laListeDesSportivesSeLit() throws Exception {
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/lapapeterie_vehicules/carburants.json"))) {
            var l = JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("sp98");
            assertTrue(l.size() > 50);
            for (var n : l) assertTrue(n.getAsString().matches("[a-z_]+:[a-z0-9_-]+"), n.getAsString());
        }
    }
}
