package com.minephone.lumi;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LumiTest {
    private static List<Reveil.Mot> mots(String s) {
        List<Reveil.Mot> l = new ArrayList<>();
        for (String m : s.split(";")) {
            String[] c = m.split(",");
            if (c.length == 4) l.add(new Reveil.Mot(c[0], Double.parseDouble(c[1]), Double.parseDouble(c[2]), Double.parseDouble(c[3])));
        }
        return l;
    }

    /** Ce que les deux écoutes ont entendu dans 452 phrases de synthèse, bruitées. */
    @Test
    void neSeReveilleQueSiOnLAppelle() throws Exception {
        int faux = 0, ordinaires = 0, vrais = 0, appels = 0;
        for (String s : Files.readAllLines(Path.of("multimedia/src/test/resources/lumi/ecoutes.tsv"))) {
            String[] c = s.split("\t", -1);
            boolean lumi = Reveil.cherche(mots(c[2]), mots(c[3])) >= 0;
            if (c[0].equals("1")) {
                appels++;
                if (lumi) vrais++;
            } else {
                ordinaires++;
                if (lumi) faux++;
            }
        }
        System.out.println("Réveil : " + faux + " faux sur " + ordinaires + ", " + vrais + " vrais sur " + appels);
        assertTrue(ordinaires > 300 && appels > 60);
        assertTrue(faux <= 2, faux + " réveils pour rien");
        assertTrue(vrais >= appels * .97, vrais + " appels entendus sur " + appels);
    }

    /** À 40 blocs/s, chaque virage est annoncé à temps, et plus rien n'est dit une fois arrivé. */
    @Test
    void annoncesSuiventLaVitesse() {
        for (double v : new double[]{4, 15, 40}) {
            double d = 700;
            double prevenu = -1, maintenant = -1;
            for (; d > 0; d -= v / 20) {
                int e = Annonces.etape(d, v);
                if (e == 1 && prevenu < 0) prevenu = d;
                if (e == 2 && maintenant < 0) maintenant = d;
            }
            assertTrue(maintenant / v >= 3.9, "trop tard à " + v);
            assertTrue(prevenu > maintenant * 1.5 && prevenu <= 700);
        }
        assertFalse(Annonces.arrive(25, 4));
        assertTrue(Annonces.arrive(25, 40));
        double v = 0;
        for (int i = 0; i < 16; i++) v = Annonces.lisse(v, 10, .25); // 40 blocs/s, vu tous les 5 ticks
        assertEquals(40, v, 1);
        assertEquals(0, Annonces.lisse(10, 300, .25)); // téléportation
    }

    private static Savoir livres() throws Exception {
        List<Savoir.Passage> l = new ArrayList<>();
        try (var f = Files.list(Path.of("multimedia/src/main/resources/assets/multimedia/formations"))) {
            for (Path p : f.sorted().toList()) l.addAll(Savoir.livre(Files.readString(p)));
        }
        return new Savoir(l);
    }

    @Test
    void trouveDansLesLivres() throws Exception {
        Savoir s = livres();
        for (String[] q : new String[][]{{"à quoi sert un disjoncteur", "disjoncteur"}, {"comment réparer un pneu crevé", "pneu"}, {"comment brancher la lance d'incendie", "lance"}, {"comment soigner un blessé", "bless|patient|soin"}}) {
            var l = s.cherche(q[0], 1);
            String r = Savoir.extrait(q[0], l.get(0).passage().texte(), 230);
            System.out.printf("%s (%.2f, %s) : %s%n", q[0], l.get(0).score(), l.get(0).passage().titre(), r);
            assertTrue(java.util.regex.Pattern.compile(q[1]).matcher(r.toLowerCase()).find(), r);
            assertTrue(r.length() < 360);
        }
        var l = s.cherche("qui a gagné la coupe du monde de football", 1);
        assertTrue(l.isEmpty() || l.get(0).score() < .6);
    }

    @Test
    void neVolePasLesTrajets() {
        for (String q : List.of("quel est le garage le plus proche", "comment aller a la mairie", "comment je vais a la banque", "quelle heure est il")) assertFalse(Savoir.explication(q), q);
        assertTrue(Savoir.explication("comment reparer un pneu creve"));
    }

    @Test
    void neLitPasUneReponseACote() {
        var w = List.of(new Recherche.Page("Wikipédia", "Président de la République française", "Le président de la République française est le chef de l'État en France."));
        assertEquals(Recherche.FLOU, Recherche.reponse("qui est le président de la France", w));
        assertEquals(Recherche.FLOU, Recherche.reponse("combien de pattes a un cloporte", w));
        assertTrue(Recherche.reponse("qui est Gustave Eiffel", List.of(new Recherche.Page("Wikipédia", "Gustave Eiffel", "Gustave Eiffel est un ingénieur."))).contains("ingénieur"));
    }

    @Test
    void litLesResultatsDInternet() {
        var w = Recherche.wikipedia("{\"query\":{\"pages\":{\"1\":{\"index\":2,\"title\":\"Histoire\",\"extract\":\"L'histoire de la tour.\"},\"2\":{\"index\":1,\"title\":\"Tour Eiffel\",\"extract\":\"La tour Eiffel [tuʁɛfɛl]  est une tour de 330 m de hauteur située à Paris. Son adresse est 5, avenue Anatole-France.\"}}}}");
        assertEquals("Tour Eiffel", w.get(0).titre());
        String r = Recherche.reponse("hauteur de la tour Eiffel", w);
        assertTrue(r.startsWith("D'après Wikipédia : La tour Eiffel est une tour de 330 m"), r);
        var d = Recherche.duckduckgo("<a rel=\"nofollow\" class=\"result__a\" href=\"x\">Le <b>site</b></a> <a class=\"result__snippet\" href=\"//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.elysee.fr%2F&amp;rut=4\">L&#x27;actualité du <b>Président</b></a>");
        assertEquals(new Recherche.Page("elysee.fr", "Le site", "L'actualité du Président"), d.get(0));
        assertTrue(Recherche.wikipedia("{\"batchcomplete\":\"\"}").isEmpty());
    }

    @Test
    void decoupeLaVoix() {
        assertEquals(List.of("Bonjour. Comment vas-tu ?", "Il est midi."), Voix.phrases("Bonjour. Comment vas-tu ? Il est midi."));
        byte[] w = new byte[50];
        w[36] = 'd'; w[37] = 'a'; w[38] = 't'; w[39] = 'a'; w[40] = 6;
        w[12] = 'f'; w[13] = 'm'; w[14] = 't'; w[15] = ' '; w[16] = 16;
        assertEquals(6, Voix.echantillons(w).length);
    }
}
