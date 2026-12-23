package com.electricity.grid;

import net.minecraft.core.Direction;

/**
 * Borne d'un appareil sur une de ses faces, en pixels : zone où le câble peut entrer, et longueur qu'il parcourt ensuite dans le bloc de l'appareil.
 * La coordonnée dans l'axe de la face n'est pas utilisée.
 */
public record Port(float x0, float y0, float z0, float x1, float y1, float z1, float depth) {
    /** Meuble ou appareil sans borne précise. */
    public static final Port ANY = new Port(6, 1, 6, 10, 10, 10, 2);

    public static Port at(double x, double y, double z, double depth) { return new Port((float) x, (float) y, (float) z, (float) x, (float) y, (float) z, (float) depth); }

    public static Port box(double x0, double y0, double z0, double x1, double y1, double z1, double depth) { return new Port((float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, (float) depth); }

    /** Même borne, l'appareil modélisé face au nord étant tourné vers facing. */
    public Port turned(Direction facing) {
        Port p = this;
        for (int i = turns(facing); i > 0; i--) p = new Port(16 - p.z1, p.y0, p.x0, 16 - p.z0, p.y1, p.x1, p.depth);
        return p;
    }

    /** Face du modèle (tourné vers le nord) qui correspond à une face du monde. */
    public static Direction local(Direction face, Direction facing) {
        Direction d = face;
        if (d.getAxis().isHorizontal()) for (int i = turns(facing); i > 0; i--) d = d.getCounterClockWise();
        return d;
    }

    private static int turns(Direction facing) { return (facing.get2DDataValue() + 2) % 4; }
}
