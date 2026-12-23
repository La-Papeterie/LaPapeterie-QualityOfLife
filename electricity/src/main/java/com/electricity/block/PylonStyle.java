package com.electricity.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Supports de ligne aérienne. Mêmes cotes que tools/pylones.py : les fils partent des points d'accroche, en blocs depuis le centre du pied,
 * support face au nord (la ligne va du nord au sud, les bras vont d'ouest en est).
 */
public enum PylonStyle {
    /** Grand pylône treillis à trois étages, six conducteurs. */
    GIANT("pylon_giant", 25, 2, new double[][]{{-4.5, 13.2}, {-5.5, 17.2}, {-3.8, 21.2}, {3.8, 21.2}, {5.5, 17.2}, {4.5, 13.2}}),
    /** Pylône treillis à nappe horizontale. */
    LATTICE("pylon_lattice", 16, 1, new double[][]{{-4.2, 11.7}, {0, 11.7}, {4.2, 11.7}}),
    /** Mât d'acier tubulaire, bras alternés. */
    TUBE("pylon_tube", 17, 0, new double[][]{{-2.6, 11.7}, {2.6, 13.4}, {-2.6, 15.1}}),
    CONCRETE("pole_concrete", 10, 0, new double[][]{{-1.3, 9.45}, {0, 10.4}, {1.3, 9.45}}),
    WOOD("pole_wood", 8, 0, new double[][]{{-1.1, 7.75}, {0.45, 7.75}, {1.1, 7.75}}),
    /** Ferrure posée sur un mur : la ligne y entre dans la maison. */
    WALL("line_anchor", 1, 0, new double[][]{{-0.36, 0.62}, {0, 0.62}, {0.36, 0.62}});

    /** Un bloc de haut du modèle, dessiné par la case du mât à cette hauteur. */
    public record Slice(PylonStyle style, Direction facing, int y) {}

    /** Profondeur des accroches de la ferrure, vers l'avant. */
    private static final double WALL_Z = -0.12;

    public final String id;
    /** Hauteur en blocs, et écart des quatre pieds par rapport au centre (0 : un seul pied). */
    public final int height, legs;
    private final double[][] hooks;

    PylonStyle(String id, int height, int legs, double[][] hooks) {
        this.id = id;
        this.height = height;
        this.legs = legs;
        this.hooks = hooks;
    }

    public int wires() { return hooks.length; }

    /** Point d'accroche i, depuis le coin du bloc du pied. */
    public Vec3 hook(int i, Direction facing) {
        double x = hooks[i][0], z = this == WALL ? WALL_Z : 0;
        return switch (facing) {
            case SOUTH -> new Vec3(0.5 - x, hooks[i][1], 0.5 - z);
            case EAST -> new Vec3(0.5 - z, hooks[i][1], 0.5 + x);
            case WEST -> new Vec3(0.5 + z, hooks[i][1], 0.5 - x);
            default -> new Vec3(0.5 + x, hooks[i][1], 0.5 + z);
        };
    }

    /** Cases occupées en plus du pied : le mât, ou le bas des quatre pieds et le milieu du treillis. */
    public List<BlockPos> parts() {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int y = 1; y < height; y++) out.add(new BlockPos(0, y, 0));
        if (legs > 0) for (int x = -legs; x <= legs; x += 2 * legs) for (int z = -legs; z <= legs; z += 2 * legs) for (int y = 0; y < 3; y++) out.add(new BlockPos(x, y, z));
        return out;
    }
}
