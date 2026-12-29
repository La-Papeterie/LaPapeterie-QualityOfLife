package fr.lapapeterie.vehicules.client;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Dessin du compteur des voitures, sans aucune classe de Minecraft : il se vérifie hors du jeu.
 * Trois images : les cadrans (refaits seulement si leur graduation change), l'aiguille (tournée par {@link Compteur})
 * et la partie numérique (refaite quand une valeur affichée change). Mesures en unités de {@link #L} sur {@link #H}.
 */
final class CompteurArt {
    static final int L = 288, H = 80;
    /** Rayon et centres des cadrans du compteur par défaut : compte-tours à gauche, vitesse à droite. */
    private static final float R = 38, CY = 40, TOURS_X = 40, VITESSE_X = L - 40;
    /** Place de la partie numérique du compteur par défaut, entre les cadrans. */
    private static final int NX = 78, NL = L - 2 * NX;
    /** Aiguille : longueur, largeur de l'image, et place de l'axe dans l'image. */
    static final int AL = 48, AH = 8, AXE = 9;
    /** Angle du zéro et course de l'aiguille, en degrés, dans le sens des aiguilles d'une montre à partir de la droite. */
    static final float DEBUT = 140, COURSE = 260;

    static final int ARRET = 0, REGULATEUR = 1, LIMITEUR = 2;
    /** Bornes du thermomètre et seuil d'alerte d'Immersive Vehicles, en °C. */
    static final int FROID = 40, CHAUD = 135, SURCHAUFFE = 115;
    /** En dessous de cette part du réservoir, la réserve s'allume. */
    static final float RESERVE = .15f;

    static final Color BLANC = new Color(0xF2F5F8), GRIS = new Color(0x8E99A6), SOMBRE = new Color(0x39424D),
            VERT = new Color(0x3DDC84), ORANGE = new Color(0xFFB020), ROUGE = new Color(0xFF4438), BLEU = new Color(0x4AA3FF);

    /** @param carburant de 0 à 1, négatif sans réservoir ; @param consigne en km/h, 0 si jamais réglée */
    record Etat(int kmh, String rapport, float carburant, boolean electrique, int temp, int mode, int consigne, boolean moteur,
                boolean gauche, boolean droite, boolean frein, boolean feux, boolean reserve, boolean surchauffe) {}

    /** Graduations : fin du compte-tours, début de sa zone rouge, fin du compteur de vitesse. */
    record Grad(int toursMax, int rouge, int kmhMax) {}

    enum Valeur { TOURS, VITESSE, CARBURANT, TEMP }

    /** Aiguille tournée autour de (x, y), ou partie de la couche allumée découverte vers la droite ou vers le haut. */
    enum Genre { AIGUILLE, DROITE, HAUT }

    /** @param l pour une aiguille : sa taille ; sinon la largeur de la zone découverte ; @param h sa hauteur */
    record Jauge(Genre genre, Valeur valeur, float x, float y, float l, float h) {}

    /** Un compteur : ce qui ne bouge pas, ce qui s'allume, ce qui s'écrit, et ses jauges. */
    abstract static class Modele {
        final int couleur;
        final Jauge[] jauges;

        /** @param couleur celle de l'aiguille */
        Modele(int couleur, Jauge... jauges) {
            this.couleur = couleur;
            this.jauges = jauges;
        }

        abstract void fond(Graphics2D g, Grad d);

        /** Couche allumée, montrée par les jauges DROITE et HAUT. */
        void allume(Graphics2D g, Grad d) {}

        abstract void numerique(Graphics2D g, Etat e);

        void aiguille(Graphics2D g) {
            CompteurArt.aiguille(g, couleur);
        }
    }

    static final Modele DEFAUT = new Modele(0xFF5A36, new Jauge(Genre.AIGUILLE, Valeur.TOURS, TOURS_X, CY, 1, 0), new Jauge(Genre.AIGUILLE, Valeur.VITESSE, VITESSE_X, CY, 1, 0)) {
        @Override
        void fond(Graphics2D g, Grad d) {
            cadrans(g, d);
        }

        @Override
        void numerique(Graphics2D g, Etat e) {
            g.translate(NX, 0);
            CompteurArt.numerique(g, e);
        }
    };

    /** Dessine une couche entière. */
    static BufferedImage image(float px, java.util.function.Consumer<Graphics2D> dessin) {
        BufferedImage b = image(L, H, px);
        Graphics2D g = pinceau(b, px);
        dessin.accept(g);
        g.dispose();
        return b;
    }

    /** Hauteur du bandeau de l'ordinateur de bord. */
    static final int BH = 13;

    /** Bandeau de l'ordinateur de bord, au-dessus de tous les compteurs : lignes « libellé, valeur, unité ». */
    static BufferedImage bandeau(float px, java.util.List<java.util.List<String>> lignes) {
        BufferedImage b = image(L, BH, px);
        Graphics2D g = pinceau(b, px);
        Font petit = police(400, 4.8f), gros = police(600, 6.2f);
        float ecart = 9, total = -ecart;
        for (var c : lignes) total += ecart + ligne(g, c, petit, gros, Float.NaN);
        float k = Math.min(1, (L - 12) / total), l = total * k + 12;
        g.setColor(new Color(0xE614181E, true));
        g.fill(new RoundRectangle2D.Float((L - l) / 2, 0, l, BH, BH, BH));
        g.translate((L - total * k) / 2, BH / 2f + 2.1f * k);
        g.scale(k, k);
        float x = 0;
        for (var c : lignes) x += ligne(g, c, petit, gros, x) + ecart;
        g.dispose();
        return b;
    }

    /** Écrit une ligne du bandeau en x (rien si x n'est pas un nombre) et rend sa largeur. */
    private static float ligne(Graphics2D g, java.util.List<String> c, Font petit, Font gros, float x) {
        float l = 0;
        for (int i = 0; i < 3; i++) {
            if (c.get(i).isEmpty()) continue;
            if (l > 0) l += 2;
            g.setFont(i == 1 ? gros : petit);
            g.setColor(i == 1 ? BLANC : GRIS);
            if (!Float.isNaN(x)) g.drawString(c.get(i), x + l, 0);
            l += largeur(g, c.get(i));
        }
        return l;
    }

    static BufferedImage aiguille(float px, Modele m) {
        BufferedImage b = image(AL, AH, px);
        Graphics2D g = pinceau(b, px);
        m.aiguille(g);
        g.dispose();
        return b;
    }

    private static final Font[] POLICES = new Font[3];

    private CompteurArt() {}

    static synchronized Font police(int graisse, float taille) {
        int i = graisse >= 700 ? 2 : graisse >= 600 ? 1 : 0;
        if (POLICES[i] == null) {
            try (InputStream in = CompteurArt.class.getResourceAsStream("/assets/lapapeterie_qualityoflife/menu/outfit_" + new int[]{400, 600, 700}[i] + ".ttf")) {
                POLICES[i] = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                POLICES[i] = new Font(Font.SANS_SERIF, i > 0 ? Font.BOLD : Font.PLAIN, 12);
            }
        }
        return POLICES[i].deriveFont(taille);
    }

    private static BufferedImage image(int l, int h, float px) {
        return new BufferedImage(Math.max(1, Math.round(l * px)), Math.max(1, Math.round(h * px)), BufferedImage.TYPE_INT_ARGB);
    }

    private static Graphics2D pinceau(BufferedImage b, float px) {
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(px, px);
        return g;
    }

    // ---------------------------------------------------------------- cadrans

    private static void cadrans(Graphics2D g, Grad d) {
        int toursMax = d.toursMax, rouge = d.rouge, kmhMax = d.kmhMax;
        // le bandeau qui relie les deux cadrans
        g.setPaint(new GradientPaint(0, 14, new Color(0xF0151A21, true), 0, H - 2, new Color(0xF00A0D11, true)));
        g.fill(new RoundRectangle2D.Float(TOURS_X, 16, VITESSE_X - TOURS_X, 60, 8, 8));
        g.setColor(new Color(0x30FFFFFF, true));
        g.setStroke(new BasicStroke(.5f));
        g.draw(new RoundRectangle2D.Float(TOURS_X, 16, VITESSE_X - TOURS_X, 60, 8, 8));

        int milliers = toursMax / 1000;
        cadran(g, TOURS_X, milliers, milliers > 10 ? 2 : 1, 2, 1, rouge / 1000f, "x1000 tr/min");
        cadran(g, VITESSE_X, kmhMax / 20, 2, 2, 20, Float.MAX_VALUE, "km/h");
    }

    /** @param pas nombre de grands traits ; @param saut un nombre tous les « saut » traits ; @param unite valeur d'un grand trait ; @param rouge début du rouge, en grands traits */
    private static void cadran(Graphics2D g, float cx, int pas, int saut, int petits, int unite, float rouge, String nom) {
        g.setPaint(new RadialGradientPaint(cx, CY - 6, R + 6, new float[]{0, .75f, 1}, new Color[]{new Color(0x252C36), new Color(0x12161C), new Color(0x0A0D11)}));
        g.fill(rond(cx, CY, R));
        g.setPaint(new GradientPaint(0, CY - R, new Color(0xC9D2DC), 0, CY + R, new Color(0x3A424C)));
        g.setStroke(new BasicStroke(1.3f));
        g.draw(rond(cx, CY, R - .4f));
        g.setColor(new Color(0x000000));
        g.setStroke(new BasicStroke(.5f));
        g.draw(rond(cx, CY, R - 1.3f));

        if (rouge < pas) {
            g.setColor(ROUGE);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            float r = R - 3.4f, a = DEBUT + COURSE * rouge / pas;
            g.draw(new Arc2D.Float(cx - r, CY - r, 2 * r, 2 * r, -a, -(DEBUT + COURSE - a), Arc2D.OPEN));
        }
        for (int i = 0; i <= pas * petits; i++) {
            boolean grand = i % petits == 0;
            float a = DEBUT + COURSE * i / (pas * petits);
            g.setColor(i >= rouge * petits ? ROUGE : grand ? BLANC : GRIS);
            g.setStroke(new BasicStroke(grand ? 1.1f : .6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            trait(g, cx, a, grand ? R - 7 : R - 5.2f, R - 2.6f);
            if (grand && i / petits % saut == 0) {
                double t = Math.toRadians(a);
                g.setColor(i >= rouge * petits ? ROUGE : BLANC);
                g.setFont(police(600, unite > 1 ? 5.6f : 7.2f));
                float r = R - (unite > 1 ? 12.2f : 11.6f);
                milieu(g, String.valueOf(i / petits * unite), cx + (float) Math.cos(t) * r, CY + (float) Math.sin(t) * r);
            }
        }
        g.setColor(GRIS);
        g.setFont(police(400, 4.6f));
        milieu(g, nom, cx, CY + 27);
    }

    private static void trait(Graphics2D g, float cx, float angle, float r1, float r2) {
        double t = Math.toRadians(angle);
        g.draw(new Line2D.Double(cx + Math.cos(t) * r1, CY + Math.sin(t) * r1, cx + Math.cos(t) * r2, CY + Math.sin(t) * r2));
    }

    static Ellipse2D rond(float x, float y, float r) {
        return new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r);
    }

    /** L'aiguille, couchée vers la droite, l'axe à {@link #AXE} du bord gauche. */
    private static void aiguille(Graphics2D g, int couleur) {
        float y = AH / 2f;
        Path2D p = new Path2D.Float();
        p.moveTo(AXE - 7, y - 1.2f);
        p.lineTo(AXE + 29, y - .45f);
        p.lineTo(AXE + 30, y);
        p.lineTo(AXE + 29, y + .45f);
        p.lineTo(AXE - 7, y + 1.2f);
        p.closePath();
        g.setColor(new Color(couleur));
        g.fill(p);
        g.setPaint(new GradientPaint(0, 0, new Color(0x4A535E), 0, AH, new Color(0x14181D)));
        g.fill(rond(AXE, y, 3.8f));
        g.setColor(new Color(0x7D8894));
        g.setStroke(new BasicStroke(.4f));
        g.draw(rond(AXE, y, 3.6f));
    }

    static float angle(float part) {
        return DEBUT + COURSE * Math.max(0, Math.min(1, part));
    }

    // ---------------------------------------------------------------- partie numérique

    private static void numerique(Graphics2D g, Etat e) {
        float m = NL / 2f;
        alerte(g, m, 2, e);

        temoins(g, 14, 27, NL - 28, NL - 14, 24, e);

        // vitesse
        boolean trop = e.mode == LIMITEUR && e.kmh > e.consigne + 2;
        g.setFont(police(700, 27));
        g.setColor(trop ? ROUGE : e.moteur || e.kmh > 0 ? BLANC : GRIS);
        milieu(g, String.valueOf(e.kmh), m, 33);
        g.setColor(GRIS);
        g.setFont(police(400, 5.5f));
        milieu(g, "km/h", m, 47);
        g.setFont(police(700, 11));
        g.setColor(e.moteur ? BLANC : GRIS);
        milieu(g, e.rapport, 20, 39);

        pastille(g, m, 52, e);

        carburant(g, 9, 69, 24, e);
        temperature(g, NL / 2f + 9, 69, 24, e);
    }

    /** Icône, barre et pourcentage. @param l longueur de la barre */
    static void carburant(Graphics2D g, float x, float y, float l, Etat e) {
        Color c = e.carburant < 0 ? SOMBRE : e.reserve ? ORANGE : e.electrique ? VERT : BLANC;
        if (e.electrique) pile(g, x, y, c); else pompe(g, x, y, c);
        barre(g, x + 7, y - 2, l, e.carburant, 0, RESERVE, c);
        texte(g, plein(e), x + l + 10, y + 2, c);
    }

    static String plein(Etat e) {
        return e.carburant < 0 ? "--" : Math.round(e.carburant * 100) + " %";
    }

    static void temperature(Graphics2D g, float x, float y, float l, Etat e) {
        Color c = e.surchauffe ? ROUGE : e.temp < 60 ? BLEU : BLANC;
        thermometre(g, x, y, c);
        barre(g, x + 6, y - 2, l, chaleur(e.temp), chaleur(SURCHAUFFE), 1, c);
        texte(g, e.temp + " °C", x + l + 9, y + 2, c);
    }

    /** Place de cette température entre les bornes du thermomètre. */
    static float chaleur(float temp) {
        return Math.max(0, Math.min(1, (temp - FROID) / (CHAUD - FROID)));
    }

    /** Clignotants, frein à main et phares. */
    static void temoins(Graphics2D g, float gauche, float frein, float phare, float droite, float y, Etat e) {
        fleche(g, gauche, y, -1, e.gauche ? VERT : SOMBRE);
        fleche(g, droite, y, 1, e.droite ? VERT : SOMBRE);
        frein(g, frein, y, e.frein ? ROUGE : SOMBRE);
        phare(g, phare, y, e.feux ? VERT : SOMBRE);
    }

    /** Régulateur ou limiteur, avec sa consigne. */
    static void pastille(Graphics2D g, float m, float y, Etat e) {
        Color c = e.mode == REGULATEUR ? VERT : e.mode == LIMITEUR ? ORANGE : SOMBRE;
        String nom = e.mode == REGULATEUR ? "RÉGULATEUR" : e.mode == LIMITEUR ? "LIMITEUR" : "RÉG / LIM";
        g.setFont(police(600, 5.6f));
        String val = e.mode == ARRET && e.consigne == 0 ? "arrêt" : e.consigne + " km/h";
        float l = largeur(g, nom) + largeur(g, val) + 13;
        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), e.mode == ARRET ? 40 : 46));
        g.fill(new RoundRectangle2D.Float(m - l / 2, y, l, 9, 9, 9));
        g.setColor(e.mode == ARRET ? GRIS : c);
        g.drawString(nom, m - l / 2 + 4.5f, y + 6.5f);
        g.setColor(e.mode == ARRET ? GRIS : BLANC);
        g.drawString(val, m + l / 2 - 4.5f - largeur(g, val), y + 6.5f);
    }

    static void alerte(Graphics2D g, float m, float y, Etat e) {
        String t = e.surchauffe ? "SURCHAUFFE MOTEUR" : e.reserve ? e.electrique ? "BATTERIE FAIBLE" : "RÉSERVE DE CARBURANT" : null;
        if (t == null) return;
        g.setFont(police(700, 6.2f));
        float l = largeur(g, t) + 18;
        g.setColor(e.surchauffe ? ROUGE : ORANGE);
        g.fill(new RoundRectangle2D.Float(m - l / 2, y, l, 11, 5, 5));
        g.setColor(e.surchauffe ? Color.WHITE : new Color(0x1A1205));
        Path2D p = new Path2D.Float();
        float x = m - l / 2 + 7;
        p.moveTo(x, y + 2);
        p.lineTo(x + 4, y + 9);
        p.lineTo(x - 4, y + 9);
        p.closePath();
        g.setStroke(new BasicStroke(.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
        g.draw(new Line2D.Float(x, y + 4.6f, x, y + 6.4f));
        g.fill(rond(x, y + 7.8f, .5f));
        g.drawString(t, x + 7, y + 7.7f);
    }

    static void barre(Graphics2D g, float x, float y, float l, float part, float rougeDe, float rougeA, Color c) {
        g.setColor(SOMBRE);
        g.fill(new RoundRectangle2D.Float(x, y, l, 4, 2, 2));
        g.setColor(new Color(rougeDe == 0 ? 0x80FFB020 : 0x80FF4438, true));
        g.fill(new Rectangle2D.Float(x + l * rougeDe, y + 3, l * (rougeA - rougeDe), 1));
        if (part <= 0) return;
        g.setColor(c);
        g.fill(new RoundRectangle2D.Float(x, y, Math.max(2, l * Math.min(1, part)), 4, 2, 2));
    }

    static void fleche(Graphics2D g, float x, float y, int sens, Color c) {
        Path2D p = new Path2D.Float();
        p.moveTo(x + sens * 5, y);
        p.lineTo(x, y - 4.2f);
        p.lineTo(x, y - 1.8f);
        p.lineTo(x - sens * 4.5f, y - 1.8f);
        p.lineTo(x - sens * 4.5f, y + 1.8f);
        p.lineTo(x, y + 1.8f);
        p.lineTo(x, y + 4.2f);
        p.closePath();
        g.setColor(c);
        g.fill(p);
    }

    static void frein(Graphics2D g, float x, float y, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(rond(x, y, 3.1f));
        for (int s = 0; s < 2; s++) g.draw(new Arc2D.Float(x - 5, y - 5, 10, 10, s * 180 - 38, 76, Arc2D.OPEN));
        g.setFont(police(700, 4.6f));
        milieu(g, "P", x, y);
    }

    static void phare(Graphics2D g, float x, float y, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D p = new Path2D.Float();
        p.moveTo(x, y - 3.4f);
        p.curveTo(x + 6, y - 3.4f, x + 6, y + 3.4f, x, y + 3.4f);
        p.curveTo(x + 1.4f, y + 1.2f, x + 1.4f, y - 1.2f, x, y - 3.4f);
        g.fill(p);
        for (int i = -1; i <= 1; i++) g.draw(new Line2D.Float(x - 1.6f, y + i * 2.3f, x - 5, y + i * 2.3f + .8f));
    }

    static void pompe(Graphics2D g, float x, float y, Color c) {
        g.setColor(c);
        g.fill(new RoundRectangle2D.Float(x - 3.4f, y - 3.6f, 4.6f, 7.2f, 1, 1));
        g.setColor(new Color(0x0E1217));
        g.fill(new Rectangle2D.Float(x - 2.5f, y - 2.7f, 2.8f, 2.1f));
        g.setColor(c);
        g.setStroke(new BasicStroke(.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D p = new Path2D.Float();
        p.moveTo(x + 1.6f, y - 2.8f);
        p.lineTo(x + 3.2f, y - 1.2f);
        p.lineTo(x + 3.2f, y + 2.4f);
        p.lineTo(x + 2.2f, y + 2.4f);
        p.lineTo(x + 2.2f, y);
        p.lineTo(x + 1.3f, y);
        g.draw(p);
    }

    static void pile(Graphics2D g, float x, float y, Color c) {
        g.setColor(c);
        Path2D p = new Path2D.Float();
        p.moveTo(x + .9f, y - 4);
        p.lineTo(x - 2.6f, y + .6f);
        p.lineTo(x - .3f, y + .6f);
        p.lineTo(x - .9f, y + 4);
        p.lineTo(x + 2.6f, y - .8f);
        p.lineTo(x + .3f, y - .8f);
        p.closePath();
        g.fill(p);
    }

    static void thermometre(Graphics2D g, float x, float y, Color c) {
        g.setColor(c);
        g.fill(rond(x, y + 2.2f, 1.7f));
        g.fill(new RoundRectangle2D.Float(x - .8f, y - 4, 1.6f, 6, 1.6f, 1.6f));
        g.setStroke(new BasicStroke(.6f));
        for (int i = 0; i < 3; i++) g.draw(new Line2D.Float(x + 1.6f, y - 3 + i * 1.5f, x + 2.8f, y - 3 + i * 1.5f));
    }

    static void texte(Graphics2D g, String s, float x, float y, Color c) {
        g.setFont(police(600, 5.8f));
        g.setColor(c);
        g.drawString(s, x, y);
    }

    static float largeur(Graphics2D g, String s) {
        return (float) g.getFont().getStringBounds(s, g.getFontRenderContext()).getWidth();
    }

    /** Texte centré sur ce point, d'après la forme réelle des lettres. */
    static void milieu(Graphics2D g, String s, float x, float y) {
        GlyphVector v = g.getFont().createGlyphVector(g.getFontRenderContext(), s);
        Rectangle2D r = v.getVisualBounds();
        g.drawGlyphVector(v, (float) (x - r.getCenterX()), (float) (y - r.getCenterY()));
    }
}
