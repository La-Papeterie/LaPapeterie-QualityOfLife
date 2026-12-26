package com.electricity.maison;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MaisonTest {
    private static final List<String> G = List.of("salon", "chambre", "chambre de lea", "salle de bain"), A = List.of("lampe de chevet", "sapin");

    private static Ordre lit(String s) { return Ordre.lit(s, G, A); }

    @Test
    void lumieres() {
        Ordre o = lit("allume la lumiere du salon");
        assertEquals("lamp", o.genre);
        assertEquals("salon", o.groupe);
        assertTrue(o.on);
        assertFalse(lit("eteins la chambre").on);
        assertEquals("chambre de lea", lit("eteins la chambre de lea").groupe);
        assertTrue(lit("eteins tout").partout);
        assertEquals(30, lit("mets la lumiere du salon a trente pour cent").bri);
        assertEquals(75, lit("mets la lumiere a soixante quinze pour cent").bri);
        assertEquals(0x2A5BFF, lit("mets le salon en bleu").rgb);
        assertEquals(-25, lit("baisse la lumiere").delta);
        assertEquals("lampe de chevet", lit("allume la lampe de chevet").appareil);
    }

    @Test
    void volets() {
        assertEquals(0, lit("ferme les volets de la chambre").open);
        assertEquals(100, lit("ouvre le volet").open);
        assertEquals(50, lit("ouvre les volets a moitie").open);
        assertEquals(70, lit("ferme les volets a trente pour cent").open);
        assertTrue(lit("arrete les volets").stop);
        assertEquals(false, lit("coupe la prise du salon").on);
    }

    @Test
    void horaires() {
        Ordre o = lit("ferme les volets de la chambre a vingt deux heures trente tous les soirs");
        assertEquals(22 * 60 + 30, o.heure);
        assertFalse(o.once);
        assertEquals(0, o.open);
        assertEquals(20 * 60, lit("ferme les volets a huit heures du soir").heure);
        assertEquals(22 * 60, lit("ferme les volets tous les soirs a dix heures").heure);
        assertEquals(8 * 60, lit("ouvre les volets a huit heures du matin").heure);
        o = lit("allume la lumiere du salon a 7 heures");
        assertEquals(420, o.heure);
        assertTrue(o.once);
        assertNull(o.bri);
        assertEquals(Programme.COUCHER, lit("ferme les volets au coucher du soleil").heure);
        assertEquals(Programme.LEVER, lit("ouvre tous les volets au lever du soleil").heure);
        o = lit("allume le salon a trente pour cent a vingt heures");
        assertEquals(30, o.bri);
        assertEquals(1200, o.heure);
        assertTrue(Programme.passe(1319, 1320, 1320));
        assertFalse(Programme.passe(1320, 1321, 1320));
        assertTrue(Programme.passe(1430, 5, 0)); // minuit
        assertTrue(Programme.passe(1320, 420, 360)); // nuit dormie
        assertFalse(Programme.passe(600, 599, 598)); // heure reculée d'une minute
    }

    /** Le reste n'est pas pour la maison. */
    @Test
    void autresPhrases() {
        for (String s : List.of("allume la lampe torche", "allume la lampe", "allume la tele", "eteins la tele du salon", "ouvre minegram", "mets la musique", "appelle paul", "monte le son", "ferme la porte", "emmene moi au salon de coiffure", "ouvre le salon", "quelle heure est il", "envoie un message a lea"))
            assertNull(lit(s), s);
    }

    /** Une méthode de Minecraft est renommée dans le jar final : notre interface ne doit pas compter dessus (plantage du 26/12/2026). */
    @Test
    void aucunNomDeMinecraft() {
        for (var m : Connecte.class.getDeclaredMethods()) for (var v : net.minecraft.world.level.block.entity.BlockEntity.class.getMethods())
            assertFalse(m.getName().equals(v.getName()) && java.util.Arrays.equals(m.getParameterTypes(), v.getParameterTypes()), m.getName());
    }

    @Test
    void course() {
        assertEquals(1, Course.position(1, 0, 0), 1e-4);
        assertEquals(0, Course.position(1, 0, 1), 1e-4);
        float avant = 1;
        for (int i = 1; i <= 50; i++) {
            float p = Course.position(1, 0, i / 50F);
            assertTrue(p <= avant);
            avant = p;
        }
        for (int i = 0; i < 3; i++) {
            assertTrue(Course.couverte(0, 3, i));
            assertFalse(Course.couverte(1, 3, i));
        }
        assertTrue(Course.couverte(0.3F, 3, 0));
        assertFalse(Course.couverte(0.3F, 3, 2)); // le jour passe encore en bas
    }
}
