package com.electricity.bord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class CoqueTest {
    private static final int NX = 12, NY = 8, NZ = 8;
    private final byte[] faces = new byte[NX * NY * NZ], plein = new byte[NX * NY * NZ];

    private static int i(int x, int y, int z) { return (y * NZ + z) * NX + x; }

    private void bloc(int x, int y, int z, boolean on) {
        faces[i(x, y, z)] = on ? Coque.ETANCHE : 0;
        plein[i(x, y, z)] = (byte) (on ? 16 : 0);
    }

    /** Caisse de 10 x 6, haute de 4, au fond d'un bloc : 8 x 4 x 3 = 96 m³ d'air, 144 blocs. */
    private void caisse() { for (int x = 1; x < 11; x++) for (int z = 1; z < 7; z++) for (int y = 1; y < 5; y++) if (y == 1 || x == 1 || x == 10 || z == 1 || z == 6) bloc(x, y, z, true); }

    private Coque coque() { return new Coque(NX, NY, NZ, faces, plein); }

    @Test
    void caleOuverte() {
        caisse();
        Coque c = coque();
        assertEquals(96, c.air(), 1e-9);
        assertEquals(1, c.quille);
        assertEquals(4, c.bord, 1e-9);
        assertEquals(60, c.deplace(1), 1e-9);
        assertEquals(240, c.deplace(4), 1e-9);
        assertEquals(240, c.deplace(9), 1e-9);
        assertEquals(2.5, c.enfoncement(150), 1e-9);
    }

    @Test
    void trouAMiHauteur() {
        caisse();
        bloc(1, 3, 3, false); // l'eau entre par là : seul le bas reste au sec
        assertEquals(32, coque().air(), 1e-9);
    }

    @Test
    void compartimentFerme() {
        for (int x = 1; x < 6; x++) for (int y = 1; y < 6; y++) for (int z = 1; z < 6; z++) bloc(x, y, z, x == 1 || x == 5 || y == 1 || y == 5 || z == 1 || z == 5);
        Coque c = coque();
        assertEquals(27, c.air(), 1e-9);
        Coque.Cuve v = c.cuve(List.of(i(3, 3, 3), i(0, 0, 0)), new BitSet());
        assertEquals(27, v.capacite(), 1e-9);
        assertEquals(2.5, v.niveau(4.5), 1e-9);
        assertEquals(5, v.niveau(27), 1e-9);
    }

    @Test
    void avancee() {
        // Une dalle portée par un pilier ne garde pas d'air dessous.
        for (int x = 2; x < 9; x++) for (int z = 2; z < 6; z++) bloc(x, 5, z, true);
        for (int y = 1; y < 5; y++) bloc(5, y, 4, true);
        assertEquals(0, coque().air(), 1e-9);
    }

    @Test
    void dalleQuiArreteParUneFace() {
        caisse();
        for (int x = 2; x < 10; x++) for (int z = 2; z < 6; z++) { // fond en dalles basses : étanche par le dessous
            faces[i(x, 1, z)] = 1;
            plein[i(x, 1, z)] = 8;
        }
        assertEquals(96 + 16, coque().air(), 1e-9);
    }

    /** Montée et descente d'une coque sur l'eau, comme dans NavireVs : poussée du jeu multipliée par le facteur, et amortissement. */
    private static double flotte(Coque c, double tonnes, double lest, double force, boolean auto, double ligne) {
        double w = 0.5, v = 0, porte = 0, dt = 1 / 60.0;
        for (int k = 0; k < 60 * 240; k++) {
            if (k % 3 == 0 && auto) porte = Flottaison.portance(porte, w, ligne, tonnes, force);
            double a = 10 - c.facteur(w, lest, porte, ligne) * c.blocs(w) * 10 / tonnes - 3 * v;
            v += a * dt;
            w += v * dt;
            assertTrue(Math.abs(v) < 20, "la coque s'emballe");
        }
        assertTrue(w > 100 || Math.abs(v) < 1e-3, "la coque danse encore");
        return w;
    }

    /** Coque lâchée noyée, ou flotteur à force constante allumé d'un coup : elle ne doit pas sortir de l'eau. */
    @Test
    void neSautePas() {
        caisse();
        Coque c = coque();
        for (double tonnes : new double[]{100, 300}) for (boolean auto : new boolean[]{true, false}) {
            double w = auto ? 10 : c.enfoncement(tonnes), v = 0, porte = 0, bas = 99;
            for (int k = 0; k < 60 * 240; k++) {
                if (k % 3 == 0) porte = auto ? Flottaison.portance(porte, w, 2.2, tonnes, 50_000) : Flottaison.constante(porte, tonnes, 50_000);
                v += (10 - c.facteur(w, 0, porte, 2.2) * c.blocs(w) * 10 / tonnes - 3 * v) / 60;
                w += v / 60;
                bas = Math.min(bas, w);
            }
            assertTrue(bas > 0.2, tonnes + " t, auto " + auto + " : sort de l'eau, " + bas);
            assertTrue(Math.abs(v) < 1e-3 && w < 4, tonnes + " t, auto " + auto + " : " + w);
        }
    }

    @Test
    void bordSansLaCabine() {
        caisse();
        for (int x = 4; x < 7; x++) for (int z = 3; z < 6; z++) for (int y = 5; y < 7; y++) bloc(x, y, z, x != 5 || z != 4 || y == 6);
        assertEquals(4, coque().bord, 1e-9);
    }

    @Test
    void equilibre() {
        caisse();
        Coque c = coque();
        assertEquals(c.enfoncement(100), flotte(c, 100, 0, 0, false, 2), 0.01);
        // Vide puis ballasté comme s'il était chargé : même flottaison.
        assertEquals(flotte(c, 180, 0, 0, false, 2), flotte(c, 100, 80, 0, false, 2), 0.01);
        assertTrue(flotte(c, 300, 0, 0, false, 2) > 100, "trop lourd : il coule");
    }

    @Test
    void flotteurTientLaLigne() {
        caisse();
        Coque c = coque();
        assertEquals(2, flotte(c, 300, 0, 500, true, 2), 0.02);
        assertEquals(3, flotte(c, 230, 0, 500, true, 3), 0.02);
        // Coque qui se porte seule : le flotteur ne sert pas.
        assertEquals(c.enfoncement(80), flotte(c, 80, 0, 500, true, 3), 0.01);
        assertTrue(flotte(c, 900, 0, 200, true, 2) > 100, "flotteur trop faible");
    }

    @Test
    void ballastAutomatique() {
        // Trop léger : on remplit jusqu'au retour entre les seuils, puis plus rien.
        int s = Flottaison.sens(0, 1.0, 1.5, 3, 0, 0);
        assertEquals(1, s);
        assertEquals(1, Flottaison.sens(1, 1.6, 1.5, 3, 5, 0));
        assertEquals(0, Flottaison.sens(1, 2.3, 1.5, 3, 5, 0));
        // Trop lourd : on vide s'il y a de l'eau à bord.
        assertEquals(-1, Flottaison.sens(0, 3.1, 1.5, 3, 5, 0));
        assertEquals(0, Flottaison.sens(0, 3.1, 1.5, 3, 0, 0));
        // Inutile de porter du ballast avec un flotteur.
        assertEquals(-1, Flottaison.sens(0, 2.25, 1.5, 3, 5, 4));
    }
}
