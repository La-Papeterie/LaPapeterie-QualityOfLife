package com.electricity.bord;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Commande de bord. Cotes en pixels, modèle face au nord : le pilote est au nord et regarde vers le sud, sa droite est à l'ouest (x petit).
 * {@code o, u, v} : surface que l'on touche (origine, axe vers la droite du pilote, axe vers le haut). Les mêmes nombres sont dans tools/blender/bord.py.
 */
public enum Element {
    VOLANT("boat_wheel", Block.box(2, 0, 2, 14, 15, 14), new Vec3(8, 9, 5.5), 25),
    GAZ("boat_throttle", Shapes.or(Block.box(4.5, 0, 3, 11.5, 4.5, 14), Block.box(5.5, 4, 5, 10.5, 12, 12)), new Vec3(8, 9.5, 8.5), 90),
    ECRAN("boat_display", Shapes.or(Block.box(0.2, 1, 5, 15.8, 13.5, 11.5), Block.box(4, 0, 5, 12, 1.5, 13)), new Vec3(8, 7.6, 6.2), 18),
    CONSOLE("boat_console", Shapes.or(Block.box(0.6, 0, 2.5, 15.4, 3, 14.5), Block.box(0.6, 3, 6, 15.4, 7, 14.5)), new Vec3(8, 4.6, 7.6), 55),
    PUPITRE("boat_desk", Shapes.block(), new Vec3(8, 8, 0.4), 0);

    /** Boutons de la console, dans l'ordre des cases : trois en haut puis trois en bas, de gauche à droite. */
    public enum Bouton {
        CONTACT("Contact"), FEUX("Feux"), CORNE("Corne"), ANCRE("Ancre"), CAP("Tenir le cap"), QUILLE("Mise à l'eau");

        public final String nom;

        Bouton(String nom) { this.nom = nom; }

        /** Centre sur le panneau, en pixels depuis son milieu. */
        public double x() { return (ordinal() % 3 - 1) * 4.3; }
        public double y() { return ordinal() < 3 ? 1.75 : -1.75; }
    }

    /** Touches de l'écran, sous la dalle, de gauche à droite. */
    public static final String[] TOUCHES = {"Radar", "Carte", "Moteurs", "Flottaison", "Portée"};
    /** Demi-largeur et demi-hauteur de la dalle, hauteur des touches, écart entre deux touches (pixels). */
    public static final double DALLE_X = 6.9, DALLE_Y = 4.3, TOUCHE_Y = -5.35, TOUCHE_PAS = 2.7;

    public final String id;
    public final VoxelShape forme;
    public final Vec3 o, u = new Vec3(-1, 0, 0), v, n;

    /** @param couche inclinaison de la surface vers l'arrière, en degrés (0 : verticale, 90 : à plat) */
    Element(String id, VoxelShape forme, Vec3 o, double couche) {
        this.id = id;
        this.forme = forme;
        this.o = o;
        double a = Math.toRadians(couche);
        v = new Vec3(0, Math.cos(a), Math.sin(a));
        n = new Vec3(0, Math.sin(a), -Math.cos(a));
    }

    /** Point touché par le regard (pixels, repère du modèle) : droite et haut depuis l'origine ; null si l'on regarde ailleurs. */
    public double[] touche(Vec3 oeil, Vec3 regard) {
        double d = regard.dot(n);
        if (Math.abs(d) < 1e-4) return null;
        double t = o.subtract(oeil).dot(n) / d;
        if (t < 0) return null;
        Vec3 p = oeil.add(regard.scale(t)).subtract(o);
        return new double[]{p.dot(u), p.dot(v)};
    }

    public static Bouton bouton(double[] p) {
        if (p != null) for (Bouton b : Bouton.values()) if (Math.abs(p[0] - b.x()) < 1.9 && Math.abs(p[1] - b.y()) < 1.6) return b;
        return null;
    }

    /** Touche de l'écran visée, ou -1. */
    public static int touche(double[] p) {
        if (p != null && Math.abs(p[1] - TOUCHE_Y) < 0.75) for (int i = 0; i < TOUCHES.length; i++) if (Math.abs(p[0] - (i - 2) * TOUCHE_PAS) < 1.25) return i;
        return -1;
    }
}
