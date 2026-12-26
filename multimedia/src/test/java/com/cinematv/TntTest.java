package com.cinematv;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TntTest {
    private static String url(String s) {
        Tnt.Ordre o = Tnt.ordre(s);
        return o == null ? null : o.url();
    }

    @Test
    void chaines() {
        for (int i = 1; i <= 25; i++) assertEquals(i, Tnt.numero(i).numero());
        assertEquals("tnt:6", url("mets la 6"));
        assertEquals("tnt:6", url("mets la six"));
        assertEquals("tnt:1", url("mets la une"));
        assertEquals("tnt:1", url("mets tf1 sur la tele"));
        assertEquals("tnt:12", url("mets la chaine 12"));
        assertEquals("tnt:13", url("passe sur bfm"));
        assertEquals("tnt:7", url("met arte sur la television"));
        assertEquals("tnt:18", url("mets la dix huit"));
        assertEquals("tnt:16", url("je veux voir france info"));
        assertEquals("https://www.m6.fr/", url("lance m6 plus"));
        assertEquals("https://www.tf1.fr/", url("ouvre tf1 plus sur la tele"));
        assertEquals("https://www.youtube.com/tv", url("lance youtube sur la tele"));
        assertEquals("tvos:tnt", url("mets la tnt"));
        assertEquals("allume", Tnt.ordre("allume la tele").quoi());
        assertEquals("eteins", Tnt.ordre("eteins la tele").quoi());
        assertEquals(-1, Tnt.ordre("chaine precedente").valeur());
        assertEquals(30, Tnt.ordre("mets le son de la tele a 30").valeur());
        assertEquals(-15, Tnt.ordre("baisse le son de la tele").valeur());
        assertEquals(1, Tnt.voisine(Tnt.numero(25), 1).numero());
        assertEquals("M6+", Tnt.de("tnt:9").service().nom());
        assertEquals("TF1+", Tnt.de("tnt:10").service().nom());
        assertNull(Tnt.de("tnt:26"));
        assertTrue(Tnt.commun("tnt:6") && Tnt.commun("https://www.m6.fr/connexion") && !Tnt.commun("https://www.youtube.com/tv"));
    }

    /** Musique, vidéos à diffuser et reste du téléphone. */
    @Test
    void autresPhrases() {
        for (String s : List.of("mets ciel de gims sur la tele", "mets de la musique", "lance youtube", "mets un minuteur de six minutes", "monte le son", "mets la musique", "ouvre minegram", "allume la lumiere", "lance le gps vers la mairie", "mets la lumiere a trente pour cent"))
            assertNull(Tnt.ordre(s), s);
    }
}
