package com.electricity.block;

import com.electricity.compat.Furniture;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Port;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tracé d'un câble dans son bloc, en pixels : posé sur une surface, il part de son point de repos vers chaque voisin raccordé.
 * Deux câbles voisins calculent le même point sur leur face commune ; vers un appareil, le câble continue jusqu'à la borne.
 */
public final class CablePath {
    private CablePath() {}

    /** Bras vers un voisin : points du repos jusqu'au bout. face : rang du point situé sur la face du bloc. joined : un autre câble prend la suite. */
    public record Arm(Direction dir, List<float[]> points, int face, boolean joined) {}

    /** Point de repos : contre sa surface, ou au centre s'il est caché dans un bloc. */
    public static float[] rest(BlockState s) {
        float[] p = {8, 8, 8};
        if (s.getValue(CableBlock.COVERED)) return p;
        Direction d = s.getValue(CableBlock.REST);
        float r = (float) ((CableBlock) s.getBlock()).cable().radius;
        p[d.getAxis().ordinal()] = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 - r : r;
        return p;
    }

    public static List<Arm> arms(BlockGetter level, BlockPos pos, BlockState s) {
        List<Arm> out = new ArrayList<>();
        float[] home = rest(s);
        for (Direction d : Direction.values()) if (s.getValue(CableBlock.prop(d))) out.add(arm(level, pos, s, home, d));
        return out;
    }

    private static Arm arm(BlockGetter level, BlockPos pos, BlockState s, float[] home, Direction d) {
        int axis = d.getAxis().ordinal();
        boolean plus = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        float edge = plus ? 16 : 0, sign = plus ? 1 : -1, depth = 0;
        float[] at = home.clone();
        BlockPos next = pos == null ? null : pos.relative(d);
        BlockState n = level == null || next == null ? null : level.getBlockState(next);
        boolean joined = true;
        if (n != null && n.getBlock() instanceof CableBlock) {
            float[] other = rest(n);
            for (int i = 0; i < 3; i++) if (i != axis) at[i] = shared(home[i], other[i]);
        } else if (n != null) {
            Port p = n.getBlock() instanceof GridBlock g ? g.port(n, d.getOpposite()) : Furniture.is(level, next) ? Port.ANY : null;
            if (p != null) {
                float[] lo = {p.x0(), p.y0(), p.z0()}, hi = {p.x1(), p.y1(), p.z1()};
                for (int i = 0; i < 3; i++) if (i != axis) at[i] = Math.max(lo[i], Math.min(hi[i], home[i]));
                depth = p.depth();
                joined = false;
            }
        }
        at[axis] = edge;
        List<float[]> pts = new ArrayList<>();
        pts.add(home.clone());
        boolean shift = false;
        for (int i = 0; i < 3; i++) shift |= i != axis && Math.abs(at[i] - home[i]) > 0.25F;
        if (shift) {
            Direction rest = s.getValue(CableBlock.REST);
            if (!s.getValue(CableBlock.COVERED) && rest.getAxis() == d.getAxis()) {
                // Il quitte sa surface : il la suit d'abord jusqu'au mur, puis monte.
                float[] foot = at.clone();
                foot[axis] = home[axis];
                pts.add(foot);
            } else {
                // Il reste dans son plan : il se décale en douceur juste avant la face.
                float[] a = home.clone(), b = at.clone();
                a[axis] = edge - sign * 5;
                b[axis] = edge - sign * 1.5F;
                pts.add(a);
                pts.add(b);
            }
        }
        pts.add(at);
        int face = pts.size() - 1;
        if (depth > 0) {
            float[] end = at.clone();
            end[axis] += sign * depth;
            pts.add(end);
        }
        return new Arm(d, pts, face, joined);
    }

    /** Coordonnée commune à deux câbles : la plus proche d'une surface, donc la même vue des deux côtés. */
    private static float shared(float a, float b) {
        float x = Math.abs(a - 8), y = Math.abs(b - 8);
        if (Math.abs(x - y) < 0.01F) return Math.abs(a - b) < 0.01F ? a : 8;
        return x > y ? a : b;
    }

    /** Axe d'un câble isolé, pour le dessiner couché sur sa surface. */
    public static Axis lying(BlockState s) { return s.getValue(CableBlock.REST).getAxis() == Axis.X ? Axis.Z : Axis.X; }
}
