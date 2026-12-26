package com.cinematv.cinema;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Un film avance avec l'heure, qu'il y ait quelqu'un ou non. */
class CinemaRoomTest {
    private static final long T = 1_800_000_000_000L, W = 1000 * CineTime.DAY + 20 * CineTime.HOUR, FILM = 3_600_000, PUB = 60_000;

    private static long duree(String f) { return f.equals("pub.mp4") ? PUB : FILM; }

    private static long monde(long ms) { return W + CineTime.world(ms); }

    /** Tout le monde s'en va : la salle est enregistrée, puis rechargée plus tard. */
    private static CinemaRoom recharge(CinemaRoom r) {
        CinemaRoom n = new CinemaRoom();
        n.load(r.save());
        return n;
    }

    private static CinemaRoom ouverte() {
        CinemaRoom r = new CinemaRoom();
        r.enabled = true;
        r.ads.add("pub.mp4");
        return r;
    }

    @Test
    void leFilmContinueSansPersonne() {
        CinemaRoom r = ouverte();
        r.begin("film.mp4", false, 0, T, CinemaRoomTest::duree);
        r.update(T, monde(0), 0, 0, CinemaRoomTest::duree);
        long parti = T + 83_000, retour = parti + 600_000; // part à 1 min 23, revient 10 min après
        r.update(parti, monde(83_000), 0, 0, CinemaRoomTest::duree);
        assertEquals(83_000, r.position(parti));
        r = recharge(r);
        r.update(retour, monde(683_000), 1, 1, CinemaRoomTest::duree);
        assertEquals(683_000, r.position(retour)); // 11 min 23
        assertEquals(CinemaRoom.Phase.FILM, r.phase);
    }

    @Test
    void lancePuisQuitteAvantLeDepart() {
        CinemaRoom r = ouverte();
        r.begin("film.mp4", false, 0, T, CinemaRoomTest::duree);
        r.update(T, monde(0), 1, 0, CinemaRoomTest::duree); // il attend sa vidéo
        assertEquals(0, r.start);
        r = recharge(r);
        r.update(T + 600_000, monde(600_000), 1, 1, CinemaRoomTest::duree);
        assertEquals(598_500, r.position(T + 600_000));
    }

    @Test
    void uneSeanceProgrammeePartSansPersonne() {
        CinemaRoom r = ouverte();
        assertEquals("", r.addShow("film.mp4", true, 1000, 20 * 60 + 30, 0, false, 0, W));
        r = recharge(r);
        long depart = CineTime.real(30 * CineTime.MINUTE), now = T + depart + 300_000;
        r.update(now, monde(depart + 300_000), 1, 1, CinemaRoomTest::duree);
        assertTrue(r.running());
        assertEquals(300_000, r.position(now), 1000);
        long fin = 1000 * CineTime.DAY + 20 * CineTime.HOUR + 30 * CineTime.MINUTE + CineTime.world(PUB + CinemaRoom.GAP + FILM);
        assertEquals(fin, r.end, CineTime.MINUTE); // pub et film, en heure du monde
    }

    @Test
    void lHeureDeFinNeBougePlus() {
        CinemaRoom r = ouverte();
        r.begin("film.mp4", true, 0, T, CinemaRoomTest::duree);
        r.update(T, monde(0), 0, 0, CinemaRoomTest::duree);
        long fin = r.end;
        assertEquals(monde(PUB + CinemaRoom.GAP + FILM), fin, CineTime.MINUTE);
        for (long t = 250; t < 600_000; t += 9_750) {
            r.update(T + t, monde(t) + t % 700, 0, 0, CinemaRoomTest::duree);
            assertEquals(fin, r.end);
        }
        r.pause(T + 600_000);
        r.resume(T + 900_000); // cinq minutes de pause
        r.update(T + 900_000, monde(900_000), 0, 0, CinemaRoomTest::duree);
        assertEquals(fin + CineTime.world(300_000), r.end, CineTime.MINUTE);
    }

    @Test
    void leTitreDUneProjectionInternetResteJusquaSaFermeture() {
        CinemaRoom r = ouverte();
        r.web = "https://exemple.fr/film";
        r.webBy = new java.util.UUID(1, 2);
        r.webName = "Le Film";
        r.webImage = "https://exemple.fr/affiche.jpg";
        r = recharge(r);
        assertEquals("Le Film", r.webName);
        assertEquals("https://exemple.fr/affiche.jpg", r.webImage);
        r.closeWeb();
        assertEquals("", r.webName + r.webImage);
    }
}
