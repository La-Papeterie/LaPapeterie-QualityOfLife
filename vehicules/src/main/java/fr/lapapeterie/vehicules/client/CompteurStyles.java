package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.client.CompteurArt.Etat;
import fr.lapapeterie.vehicules.client.CompteurArt.Genre;
import fr.lapapeterie.vehicules.client.CompteurArt.Grad;
import fr.lapapeterie.vehicules.client.CompteurArt.Jauge;
import fr.lapapeterie.vehicules.client.CompteurArt.Modele;
import fr.lapapeterie.vehicules.client.CompteurArt.Valeur;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Map;

import static fr.lapapeterie.vehicules.client.CompteurArt.*;

/**
 * Compteurs numériques inspirés des grandes marques : leur disposition, leurs couleurs et leur emblème ({@link Emblemes}).
 * Quel véhicule a lequel : {@code compteurs.json}.
 */
final class CompteurStyles {
    static final Map<String, Modele> TOUS = Map.ofEntries(Map.entry("defaut", DEFAUT), Map.entry("audi", new Audi()), Map.entry("mercedes", new Mercedes()), Map.entry("bmw", new Bmw()),
            Map.entry("porsche", new Porsche()), Map.entry("tesla", new Tesla()), Map.entry("supersport", new Supersport((g, x, y, r) -> {})), Map.entry("ferrari", new Supersport(Emblemes::ferrari)),
            Map.entry("lamborghini", new Supersport(Emblemes::lamborghini)), Map.entry("maserati", new Supersport(Emblemes::maserati)), Map.entry("mclaren", new Supersport(Emblemes::mclaren)));

    private interface Embleme {
        void dessine(Graphics2D g, float x, float y, float r);
    }

    private CompteurStyles() {}

    private static Color c(int argb) {
        return new Color(argb, true);
    }

    private static BasicStroke fin(float e) {
        return new BasicStroke(e, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);
    }

    /** Dalle d'écran arrondie. */
    private static void dalle(Graphics2D g, int haut, int bas, float rond) {
        var r = new RoundRectangle2D.Float(1, 1, L - 2, H - 2, rond, rond);
        g.setPaint(new GradientPaint(0, 0, c(haut), 0, H, c(bas)));
        g.fill(r);
        g.setColor(c(0x50AEB9C6));
        g.setStroke(fin(.7f));
        g.draw(r);
    }

    /** Point à r du centre, à cette part de la course de l'aiguille. */
    private static float[] pt(float cx, float cy, float r, float part) {
        double t = Math.toRadians(DEBUT + COURSE * part);
        return new float[]{cx + (float) Math.cos(t) * r, cy + (float) Math.sin(t) * r};
    }

    private static void trait(Graphics2D g, float cx, float cy, float r1, float r2, float part) {
        float[] a = pt(cx, cy, r1, part), b = pt(cx, cy, r2, part);
        g.draw(new Line2D.Float(a[0], a[1], b[0], b[1]));
    }

    private static void arc(Graphics2D g, float cx, float cy, float r, float de, float a) {
        g.draw(new Arc2D.Float(cx - r, cy - r, 2 * r, 2 * r, -(DEBUT + COURSE * de), -COURSE * (a - de), Arc2D.OPEN));
    }

    /**
     * Traits et nombres d'un cadran.
     * @param n grands traits ; @param unite valeur de l'un d'eux ; @param saut un nombre tous les « saut » ; @param rouge part où le rouge commence, plus de 1 sans rouge
     */
    private static void echelle(Graphics2D g, float cx, float cy, float r, int n, int unite, int saut, float rouge, float trait, float police, Color clair, Color doux) {
        for (int i = 0; i <= 2 * n; i++) {
            float part = i / (2f * n);
            boolean grand = i % 2 == 0;
            g.setColor(part >= rouge ? ROUGE : grand ? clair : doux);
            g.setStroke(fin(grand ? .9f : .5f));
            trait(g, cx, cy, grand ? r - trait : r - trait * .6f, r, part);
            if (!grand || i / 2 % saut != 0) continue;
            g.setFont(police(600, police));
            float[] p = pt(cx, cy, r - trait - police * .85f, part);
            milieu(g, String.valueOf(i / 2 * unite), p[0], p[1]);
        }
    }

    private static int saut(Grad d) {
        return d.toursMax() > 10000 ? 2 : 1;
    }

    private static float rouge(Grad d) {
        return d.rouge() / (float) d.toursMax();
    }

    private static void ecrit(Graphics2D g, String s, float x, float y, int graisse, float taille, Color c) {
        g.setFont(police(graisse, taille));
        g.setColor(c);
        milieu(g, s, x, y);
    }

    /** Vitesse en rouge quand elle dépasse le limiteur. */
    private static Color vitesse(Etat e) {
        return e.mode() == LIMITEUR && e.kmh() > e.consigne() + 2 ? ROUGE : e.moteur() || e.kmh() > 0 ? BLANC : GRIS;
    }

    private static String kmh(Etat e) {
        return String.valueOf(e.kmh());
    }

    // ---------------------------------------------------------------- Audi : deux cadrans fins, chiffres au milieu, rouge

    private static final class Audi extends Modele {
        private static final float A = 42, B = L - 42, Y = 40, R = 35;

        Audi() {
            super(0xFF2A36, new Jauge(Genre.AIGUILLE, Valeur.TOURS, A, Y, 1, 0), new Jauge(Genre.AIGUILLE, Valeur.VITESSE, B, Y, 1, 0));
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            dalle(g, 0xF41A1D22, 0xF4060709, 12);
            for (float x : new float[]{A, B}) {
                g.setPaint(new RadialGradientPaint(x, Y, R, new float[]{0, .55f, 1}, new Color[]{c(0xFF000000), c(0xFF0B0C0F), c(0xFF22262C)}));
                g.fill(rond(x, Y, R));
                g.setColor(c(0xB0DDE3EA));
                g.setStroke(fin(.6f));
                g.draw(rond(x, Y, R));
                g.setColor(c(0x60FF2A36));
                g.draw(rond(x, Y, 16));
            }
            g.setColor(ROUGE);
            g.setStroke(fin(1.6f));
            arc(g, A, Y, R - 1, rouge(d), 1);
            echelle(g, A, Y, R - 1, d.toursMax() / 1000, 1, saut(d), rouge(d), 4, 6.2f, BLANC, GRIS);
            echelle(g, B, Y, R - 1, d.kmhMax() / 20, 20, d.kmhMax() > 240 ? 4 : 2, 2, 4, 4.7f, BLANC, GRIS);
            ecrit(g, "x1000", A, Y + 29, 400, 4, GRIS);
            ecrit(g, "km/h", B, Y + 29, 400, 4, GRIS);
            g.setPaint(new LinearGradientPaint(84, 0, L - 84, 0, new float[]{0, .5f, 1}, new Color[]{c(0x00FF2A36), c(0xC0FF2A36), c(0x00FF2A36)}));
            g.fill(new Rectangle2D.Float(84, 58, L - 168, .8f));
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            float m = L / 2f;
            ecrit(g, e.rapport(), A, Y, 600, 13, e.moteur() ? BLANC : GRIS);
            ecrit(g, kmh(e), B, Y - 1, 600, e.kmh() > 99 ? 13 : 16, vitesse(e));
            temoins(g, 94, 107, L - 108, L - 94, 13, e);
            if (e.reserve() || e.surchauffe()) alerte(g, m, 24, e);
            else Emblemes.audi(g, m, 29.5f, 4.6f);
            pastille(g, m, 42, e);
            carburant(g, 88, 68, 18, e);
            temperature(g, 152, 68, 18, e);
        }

        /** Aiguille courte, qui flotte autour du chiffre. */
        @Override
        void aiguille(Graphics2D g) {
            g.setColor(new Color(couleur));
            g.fill(new RoundRectangle2D.Float(AXE + 16.5f, AH / 2f - .8f, 17, 1.6f, 1, 1));
        }
    }

    // ---------------------------------------------------------------- Mercedes : grande dalle, lumière d'ambiance, vitesse au centre

    private static final class Mercedes extends Modele {
        private static final float A = 42, B = L - 42, Y = 40, R = 34;

        Mercedes() {
            super(0xE8F4FF, new Jauge(Genre.AIGUILLE, Valeur.VITESSE, A, Y, 1, 0), new Jauge(Genre.AIGUILLE, Valeur.TOURS, B, Y, 1, 0));
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            dalle(g, 0xF40E1424, 0xF405070D, 8);
            Color[] ambiance = {c(0x0058C8FF), c(0xFF58C8FF), c(0xFF8A6BFF), c(0xFFE05BC8), c(0x00E05BC8)};
            g.setPaint(new LinearGradientPaint(6, 0, L - 6, 0, new float[]{0, .2f, .5f, .8f, 1}, ambiance));
            g.fill(new Rectangle2D.Float(6, H - 3.4f, L - 12, 1.2f));
            for (float x : new float[]{A, B}) {
                boolean v = x == A;
                Color lueur = v ? c(0xFF58C8FF) : c(0xFFB06BFF);
                g.setPaint(new RadialGradientPaint(x, Y, R + 3, new float[]{0, .7f, 1}, new Color[]{c(0xFF04060B), c(0xFF0A1020),
                        new Color(lueur.getRed(), lueur.getGreen(), lueur.getBlue(), 90)}));
                g.fill(rond(x, Y, R + 2));
                g.setPaint(new GradientPaint(0, Y - R, lueur, 0, Y + R, c(0x2058C8FF)));
                g.setStroke(fin(1.8f));
                g.draw(rond(x, Y, R + 1));
            }
            echelle(g, A, Y, R - .5f, d.kmhMax() / 20, 20, d.kmhMax() > 240 ? 4 : 2, 2, 3.4f, 5, BLANC, c(0xFF7488A8));
            g.setColor(ROUGE);
            g.setStroke(fin(1.4f));
            arc(g, B, Y, R - 1, rouge(d), 1);
            echelle(g, B, Y, R - .5f, d.toursMax() / 1000, 1, saut(d), rouge(d), 3.4f, 6.2f, BLANC, c(0xFF7488A8));
            ecrit(g, "km/h", A, Y + 25, 400, 4, GRIS);
            ecrit(g, "x1000/min", B, Y + 25, 400, 4, GRIS);
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            float m = L / 2f;
            temoins(g, 90, 103, L - 104, L - 90, 11, e);
            if (e.reserve() || e.surchauffe()) alerte(g, m, 5, e);
            else Emblemes.mercedes(g, m, 10.5f, 6);
            ecrit(g, kmh(e), m, 30, 400, 25, vitesse(e));
            ecrit(g, e.rapport(), 102, 30, 600, 9, e.moteur() ? c(0xFF9CD9FF) : GRIS);
            ecrit(g, "km/h", L - 102, 30, 400, 5.5f, GRIS);
            pastille(g, m, 46, e);
            carburant(g, 88, 66, 18, e);
            temperature(g, 152, 66, 18, e);
        }
    }

    // ---------------------------------------------------------------- BMW : deux échelles en chevron qui se font face

    private static final class Bmw extends Modele {
        /** De bas en haut : la hauteur monte toujours, la couche allumée se découvre donc ligne par ligne. */
        private static final float[][] CHEVRON = {{66, 75}, {17, 52}, {17, 29}, {66, 6}};
        private static final float BAS = 75, HAUT = 6;

        Bmw() {
            super(0, new Jauge(Genre.HAUT, Valeur.VITESSE, 0, HAUT, L / 2f, BAS - HAUT), new Jauge(Genre.HAUT, Valeur.TOURS, L / 2f, HAUT, L / 2f, BAS - HAUT));
        }

        private static float[] sur(float part, boolean droite) {
            float y = BAS - (BAS - HAUT) * part, x = 0;
            for (int i = 0; i < 3; i++) {
                float[] a = CHEVRON[i], b = CHEVRON[i + 1];
                if (y <= a[1] && y >= b[1]) x = a[0] + (b[0] - a[0]) * (a[1] - y) / (a[1] - b[1]);
            }
            return new float[]{droite ? L - x : x, y};
        }

        private static Path2D chevron(boolean droite, float de) {
            Path2D p = new Path2D.Float();
            for (int i = 0; i <= 60; i++) {
                float[] q = sur(de + (1 - de) * i / 60f, droite);
                if (i == 0) p.moveTo(q[0], q[1]); else p.lineTo(q[0], q[1]);
            }
            return p;
        }

        private static void nombres(Graphics2D g, boolean droite, int n, int unite, int saut, float rouge) {
            for (int i = 0; i <= n; i++) {
                float part = i / (float) n;
                float[] p = sur(part, droite);
                int s = droite ? -1 : 1;
                g.setColor(part >= rouge ? ROUGE : BLANC);
                if (i == 0 || i == n) continue;
                g.setStroke(fin(.9f));
                if (p[1] <= CHEVRON[1][1] && p[1] >= CHEVRON[2][1]) g.draw(new Line2D.Float(p[0] + s * 3.2f, p[1], p[0] + s * 6.4f, p[1]));
                if (i % saut == 0) {
                    g.setFont(police(600, 5.2f));
                    boolean droit = p[1] <= CHEVRON[1][1] && p[1] >= CHEVRON[2][1];
                    float y = droit ? p[1] : p[1] + (p[1] > 40 ? -4.5f : 4.5f);
                    milieu(g, String.valueOf(i * unite), p[0] + s * (droit ? 12 : 10), y);
                }
            }
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            dalle(g, 0xF4131820, 0xF407090C, 5);
            g.setStroke(new BasicStroke(5.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.setColor(c(0xFF252D38));
            g.draw(chevron(false, 0));
            g.draw(chevron(true, 0));
            g.setColor(c(0xFF6B1F1F));
            g.draw(chevron(true, rouge(d)));
            nombres(g, false, d.kmhMax() / 40, 40, d.kmhMax() > 240 ? 2 : 1, 2);
            nombres(g, true, d.toursMax() / 1000, 1, d.toursMax() > 9000 ? 2 : 1, rouge(d));
            ecrit(g, "km/h", 77, 53, 400, 4.6f, GRIS);
            ecrit(g, "x1000/min", L - 74, 66, 400, 4.6f, GRIS);
            g.setPaint(new GradientPaint(0, 10, c(0x003FA9F5), 0, 40, c(0x903FA9F5), true));
            g.fill(new Rectangle2D.Float(88, 12, .7f, 56));
            g.fill(new Rectangle2D.Float(L - 88.7f, 12, .7f, 56));
        }

        @Override
        void allume(Graphics2D g, Grad d) {
            g.setStroke(new BasicStroke(5.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.setPaint(new GradientPaint(0, BAS, c(0xFF14508C), 0, HAUT, c(0xFF7CD0FF)));
            g.draw(chevron(false, 0));
            g.setPaint(new GradientPaint(0, BAS, c(0xFF8A3208), 0, HAUT, c(0xFFFFA63D)));
            g.draw(chevron(true, 0));
            g.setColor(ROUGE);
            g.draw(chevron(true, rouge(d)));
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            float m = L / 2f;
            ecrit(g, kmh(e), 57, 41, 600, e.kmh() > 99 ? 18 : 21, vitesse(e));
            ecrit(g, e.rapport(), L - 57, 41, 600, 19, e.moteur() ? c(0xFFFFB45C) : GRIS);
            temoins(g, 98, 111, L - 112, L - 98, 13, e);
            if (e.reserve() || e.surchauffe()) alerte(g, m, 23, e);
            else Emblemes.bmw(g, m, 27, 7);
            pastille(g, m, 38, e);
            carburant(g, 96, 57, 60, e);
            temperature(g, 96, 68, 61, e);
        }
    }

    // ---------------------------------------------------------------- Porsche : cinq tubes, compte-tours au centre

    private static final class Porsche extends Modele {
        private static final float[] X = {27, 80, 144, 208, 261}, RAYON = {23, 31, 38, 31, 23};
        private static final float Y = 40;

        Porsche() {
            super(0xF2F5F8, new Jauge(Genre.AIGUILLE, Valeur.TEMP, X[0], Y, .5f, 0), new Jauge(Genre.AIGUILLE, Valeur.VITESSE, X[1], Y, .74f, 0),
                    new Jauge(Genre.AIGUILLE, Valeur.CARBURANT, X[4], Y, .5f, 0), new Jauge(Genre.AIGUILLE, Valeur.TOURS, X[2], Y, 1, 0));
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            for (int i : new int[]{0, 4, 1, 3, 2}) {
                float x = X[i], r = RAYON[i];
                g.setPaint(new RadialGradientPaint(x, Y, r, new float[]{0, .8f, 1}, new Color[]{c(0xFF1A1C1F), c(0xFF0C0D0F), c(0xFF050506)}));
                g.fill(rond(x, Y, r));
                g.setPaint(new GradientPaint(0, Y - r, c(0xFFD5DADF), 0, Y + r, c(0xFF4A4F55)));
                g.setStroke(fin(1.1f));
                g.draw(rond(x, Y, r - .3f));
            }
            Color creme = c(0xFFF4EEDC);
            echelle(g, X[1], Y, 28.5f, d.kmhMax() / 20, 20, 4, 2, 3, 5, creme, GRIS);
            ecrit(g, "km/h", X[1], Y + 21, 400, 4, GRIS);
            g.setColor(ROUGE);
            g.setStroke(fin(1.6f));
            arc(g, X[2], Y, 34.6f, rouge(d), 1);
            echelle(g, X[2], Y, 35.4f, d.toursMax() / 1000, 1, saut(d), rouge(d), 4, 7, creme, GRIS);
            petit(g, X[0], chaleur(SURCHAUFFE), 1, ROUGE, "40", "135");
            petit(g, X[4], 0, RESERVE, ORANGE, "0", "1");
        }

        private static void petit(Graphics2D g, float x, float de, float a, Color c, String mini, String maxi) {
            g.setColor(c);
            g.setStroke(fin(1.6f));
            arc(g, x, Y, 19.4f, de, a);
            for (int i = 0; i <= 4; i++) {
                g.setColor(BLANC);
                g.setStroke(fin(.8f));
                trait(g, x, Y, 16.6f, 20.4f, i / 4f);
            }
            ecrit(g, mini, x - 8.5f, Y + 8.5f, 600, 4.2f, GRIS);
            ecrit(g, maxi, x + 8.5f, Y + 8.5f, 600, 4.2f, GRIS);
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            Color chaud = e.surchauffe() ? ROUGE : e.temp() < 60 ? BLEU : BLANC, plein = e.reserve() ? ORANGE : e.electrique() ? VERT : BLANC;
            thermometre(g, X[0], Y - 9, chaud);
            ecrit(g, e.temp() + "°", X[0], Y + 14.5f, 600, 5.4f, chaud);
            if (e.electrique()) pile(g, X[4], Y - 9, plein); else pompe(g, X[4], Y - 9, plein);
            ecrit(g, plein(e), X[4], Y + 14.5f, 600, 5.4f, plein);
            ecrit(g, e.rapport(), X[2], Y - 13, 700, 9, e.moteur() ? BLANC : GRIS);
            ecrit(g, kmh(e), X[2], Y + 17, 700, 14, vitesse(e));
            ecrit(g, "km/h", X[2], Y + 27, 400, 4.2f, GRIS);
            // tube de droite : témoins, régulateur et alertes
            float x = X[3] + 2;
            fleche(g, x - 11, Y - 16, -1, e.gauche() ? VERT : SOMBRE);
            fleche(g, x + 12, Y - 16, 1, e.droite() ? VERT : SOMBRE);
            frein(g, x - 6, Y + 19, e.frein() ? ROUGE : SOMBRE);
            phare(g, x + 8, Y + 19, e.feux() ? VERT : SOMBRE);
            Emblemes.porsche(g, x + .5f, Y - 18, 7.5f);
            if (e.reserve() || e.surchauffe()) {
                Color a = e.surchauffe() ? ROUGE : ORANGE;
                g.setColor(a);
                g.fill(new RoundRectangle2D.Float(x - 22, Y - 7, 45, 9, 4, 4));
                ecrit(g, e.surchauffe() ? "SURCHAUFFE" : e.electrique() ? "BATTERIE" : "RÉSERVE", x + .5f, Y - 2.5f, 700, 5.6f, e.surchauffe() ? Color.WHITE : c(0xFF1A1205));
            } else {
                ecrit(g, e.mode() == REGULATEUR ? "RÉGULATEUR" : e.mode() == LIMITEUR ? "LIMITEUR" : "RÉG / LIM", x, Y - 3, 600, 5, e.mode() == ARRET ? GRIS : e.mode() == REGULATEUR ? VERT : ORANGE);
            }
            ecrit(g, e.mode() == ARRET && e.consigne() == 0 ? "arrêt" : e.consigne() + " km/h", x, Y + 7, 600, 6.4f, e.mode() == ARRET ? GRIS : BLANC);
        }
    }

    // ---------------------------------------------------------------- Tesla : écran nu, un grand chiffre et deux réglettes

    private static final class Tesla extends Modele {
        private static final float X = 14, LARGE = L - 28, V = 7, T = 71;

        Tesla() {
            super(0, new Jauge(Genre.DROITE, Valeur.VITESSE, X, 0, LARGE, 20), new Jauge(Genre.DROITE, Valeur.TOURS, X, 60, LARGE, 20));
        }

        private static void reglette(Graphics2D g, float y, int n, int unite, int saut, int sens) {
            for (int i = 0; i <= n; i++) {
                float x = X + LARGE * i / n;
                g.setColor(c(0xFF6B727B));
                g.fill(new Rectangle2D.Float(Math.min(X + LARGE - .6f, x), sens > 0 ? y + 3 : y - 2, .6f, 1.6f));
                if (i % saut == 0 && i > 0 && i < n) ecrit(g, String.valueOf(i * unite), x, y + (sens > 0 ? 8 : -5.4f), 400, 4.2f, GRIS);
            }
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            dalle(g, 0xF41B1D20, 0xF4141618, 14);
            g.setColor(c(0xFF34383D));
            g.fill(new RoundRectangle2D.Float(X, V, LARGE, 2.2f, 2, 2));
            g.fill(new RoundRectangle2D.Float(X, T, LARGE, 2.2f, 2, 2));
            float r = rouge(d);
            g.setColor(c(0xFF7A2A2A));
            g.fill(new Rectangle2D.Float(X + LARGE * r, T, LARGE * (1 - r), 2.2f));
            reglette(g, V, d.kmhMax() / 20, 20, 2, 1);
            reglette(g, T, d.toursMax() / 1000, 1, saut(d), -1);
            ecrit(g, "x1000 tr/min", L - 32, 59, 400, 4.2f, GRIS);
        }

        @Override
        void allume(Graphics2D g, Grad d) {
            g.setColor(BLANC);
            g.fill(new RoundRectangle2D.Float(X, V, LARGE, 2.2f, 2, 2));
            g.setColor(BLEU);
            g.fill(new RoundRectangle2D.Float(X, T, LARGE, 2.2f, 2, 2));
            g.setColor(ROUGE);
            g.fill(new Rectangle2D.Float(X + LARGE * rouge(d), T, LARGE * (1 - rouge(d)), 2.2f));
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            float m = L / 2f;
            ecrit(g, kmh(e), m, 33, 400, 29, vitesse(e));
            ecrit(g, "km/h", m, 50, 400, 5, GRIS);
            String[] boite = {"P", "R", "N", "D"};
            String la = e.frein() && e.kmh() == 0 ? "P" : e.rapport().matches("[RN]") ? e.rapport() : e.rapport().isEmpty() ? "" : "D";
            for (int i = 0; i < 4; i++) ecrit(g, boite[i], 20 + i * 9, 27, boite[i].equals(la) ? 700 : 400, 7.5f, boite[i].equals(la) ? BLANC : c(0xFF565C64));
            if (e.rapport().matches("D?\\d+")) ecrit(g, e.rapport().replace("D", ""), 58, 28, 600, 5, GRIS);
            carburant(g, 20, 42, 26, e);
            temperature(g, 20, 53, 27, e);
            temoins(g, 190, 204, 226, 239, 27, e);
            if (e.reserve() || e.surchauffe()) alerte(g, 222, 35, e);
            else pastille(g, 222, 38, e);
            Emblemes.tesla(g, 214, 57, 5.5f);
        }
    }

    // ---------------------------------------------------------------- Supersport : bande de régime, rapport géant au centre

    private static final class Supersport extends Modele {
        private static final float X = 12, LARGE = L - 24, Y = 6, HAUTE = 11, VX = 12, VL = 100, VY = 66;
        private static final Color JAUNE = c(0xFFFFD21F);

        private final Embleme embleme;

        Supersport(Embleme embleme) {
            super(0, new Jauge(Genre.DROITE, Valeur.TOURS, X, 0, LARGE, 22), new Jauge(Genre.DROITE, Valeur.VITESSE, VX, 56, VL, 24));
            this.embleme = embleme;
        }

        /** Segments penchés de la bande de régime. */
        private static void bande(Graphics2D g, java.util.function.Function<Float, Color> couleur) {
            int n = 48;
            for (int i = 0; i < n; i++) {
                float x = X + LARGE * i / n, l = LARGE / n - 1.1f, h = HAUTE * (.45f + .55f * i / n);
                Path2D p = new Path2D.Float();
                p.moveTo(x, Y + HAUTE);
                p.lineTo(x + l, Y + HAUTE);
                p.lineTo(x + l + 1, Y + HAUTE - h);
                p.lineTo(x + 1, Y + HAUTE - h);
                p.closePath();
                g.setColor(couleur.apply((i + .5f) / n));
                g.fill(p);
            }
        }

        @Override
        void fond(Graphics2D g, Grad d) {
            Path2D p = new Path2D.Float();
            p.moveTo(8, 1);
            p.lineTo(L - 8, 1);
            p.lineTo(L - 1, 9);
            p.lineTo(L - 1, 62);
            p.lineTo(L - 18, H - 1);
            p.lineTo(18, H - 1);
            p.lineTo(1, 62);
            p.lineTo(1, 9);
            p.closePath();
            g.setPaint(new GradientPaint(0, 0, c(0xF4161616), 0, H, c(0xF4050505)));
            g.fill(p);
            g.setColor(c(0x90FFD21F));
            g.setStroke(fin(.8f));
            g.draw(p);
            float r = rouge(d);
            bande(g, part -> part >= r ? c(0xFF4A1512) : c(0xFF2A2A2A));
            int n = d.toursMax() / 1000;
            for (int i = 1; i < n; i++) if (i % saut(d) == 0) ecrit(g, String.valueOf(i), X + LARGE * i / n, Y + HAUTE + 5, 600, 5, i / (float) n >= r ? ROUGE : BLANC);
            // écusson du rapport
            Path2D h = new Path2D.Float();
            for (int i = 0; i < 6; i++) {
                double t = Math.toRadians(60 * i);
                float x = L / 2f + (float) Math.cos(t) * 27, y = 50 + (float) Math.sin(t) * 27;
                if (i == 0) h.moveTo(x, y); else h.lineTo(x, y);
            }
            h.closePath();
            g.setPaint(new GradientPaint(0, 26, c(0xFF262626), 0, 74, c(0xFF0C0C0C)));
            g.fill(h);
            g.setColor(JAUNE);
            g.setStroke(fin(1.2f));
            g.draw(h);
            g.setColor(c(0xFF2A2A2A));
            g.fill(new Rectangle2D.Float(VX, VY, VL, 3));
            int v = d.kmhMax() / 40;
            for (int i = 1; i < v; i++) if (d.kmhMax() <= 240 || i % 2 == 0) ecrit(g, String.valueOf(i * 40), VX + VL * i / v, VY - 4, 400, 4.2f, GRIS);
            ecrit(g, "x1000", L - 22, Y + HAUTE + 5, 400, 4, GRIS);
        }

        @Override
        void allume(Graphics2D g, Grad d) {
            float r = rouge(d);
            bande(g, part -> part >= r ? ROUGE : part >= r * .8f ? c(0xFFFF8A1F) : part >= r * .5f ? JAUNE : c(0xFF8BE04A));
            g.setColor(JAUNE);
            g.fill(new Rectangle2D.Float(VX, VY, VL, 3));
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            ecrit(g, kmh(e), 58, 42, 700, 25, vitesse(e));
            ecrit(g, "km/h", 97, 50, 400, 5.4f, GRIS);
            embleme.dessine(g, 97, 35, 8.5f);
            ecrit(g, e.rapport().length() > 1 ? e.rapport().replace("D", "") : e.rapport(), L / 2f, 50, 700, 32, e.moteur() ? JAUNE : GRIS);
            temoins(g, 184, 197, L - 34, L - 20, 31, e);
            if (e.reserve() || e.surchauffe()) alerte(g, 228, 39, e);
            else pastille(g, 228, 40, e);
            carburant(g, 180, 59, 48, e);
            temperature(g, 181, 70, 48, e);
        }
    }
}
