package com.persomanager.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Tuple;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;

/**
 * Emotes d'Emotecraft : bendy-lib plie les membres (coudes, genoux, buste). Le même pliage est appliqué au corps formé,
 * avec le calcul de bendy-lib. Par réflexion : la bibliothèque est facultative.
 */
final class Bend {
    private Bend() {}

    private static boolean off;
    private static Method active, bend, axis, apply, pos;
    private static Class<?> bendable, iterable;
    private static Constructor<?> point;

    static {
        try {
            String p = "io.github.kosmx.bendylib.";
            Class<?> cuboid = Class.forName(p + "MutableCuboid");
            bendable = Class.forName(p + "impl.BendableCuboid");
            iterable = Class.forName(p + "impl.IterableRePos");
            Class<?> remembering = Class.forName(p + "impl.RememberingPos");
            active = cuboid.getMethod("getActiveMutator");
            bend = bendable.getMethod("getBend");
            axis = bendable.getMethod("getBendAxis");
            apply = Class.forName(p + "impl.IBendable").getMethod("applyBend", float.class, float.class, iterable);
            point = remembering.getConstructor(float.class, float.class, float.class);
            pos = remembering.getMethod("getPos");
        } catch (Throwable t) {
            off = true; // pas d'Emotecraft
        }
    }

    /** Position et normale pliées de chaque sommet (6 nombres), ou null si la boîte n'est pas pliée. */
    @SuppressWarnings("unchecked")
    static float[] apply(ModelPart.Cube cube, BodyMesh mesh) {
        if (off) return null;
        try {
            Tuple<String, ?> t = (Tuple<String, ?>) active.invoke(cube);
            if (t == null || !bendable.isInstance(t.getB())) return null;
            Object b = t.getB();
            float angle = (float) bend.invoke(b);
            if (Math.abs(angle) < 1e-4f) return null;
            int n = mesh.vertices;
            Object[] pts = new Object[n];
            for (int i = 0; i < n; i++) pts[i] = point.newInstance(mesh.v[i * 8], mesh.v[i * 8 + 1], mesh.v[i * 8 + 2]);
            Object it = Proxy.newProxyInstance(iterable.getClassLoader(), new Class<?>[]{iterable}, (self, m, args) -> {
                if (args != null && args.length == 1 && args[0] instanceof Consumer<?> c) for (Object o : pts) ((Consumer<Object>) c).accept(o);
                return null;
            });
            apply.invoke(b, (float) axis.invoke(b), angle, it);
            float[] out = new float[n * 6];
            for (int i = 0; i < n; i++) {
                org.joml.Vector3f v = (org.joml.Vector3f) pos.invoke(pts[i]);
                out[i * 6] = v.x; out[i * 6 + 1] = v.y; out[i * 6 + 2] = v.z;
            }
            for (int q = 0; q < n; q += 4) normal(mesh.v, out, q);
            return out;
        } catch (Throwable e) {
            off = true;
            com.mojang.logging.LogUtils.getLogger().warn("Emotes : corps non plié ({})", e.toString());
            return null;
        }
    }

    /** Normale de la face pliée, orientée comme avant le pliage. */
    private static void normal(float[] rest, float[] out, int q) {
        float[] a = cross(rest, 8, q), b = cross(out, 6, q);
        float side = a[0] * rest[q * 8 + 5] + a[1] * rest[q * 8 + 6] + a[2] * rest[q * 8 + 7] < 0 ? -1 : 1;
        float l = (float) Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
        for (int i = q; i < q + 4; i++) for (int k = 0; k < 3; k++) out[i * 6 + 3 + k] = l < 1e-6f ? rest[i * 8 + 5 + k] : side * b[k] / l;
    }

    private static float[] cross(float[] v, int size, int q) {
        int a = q * size, b = (q + 1) * size, c = (q + 2) * size, d = (q + 3) * size;
        float ux = v[c] - v[a], uy = v[c + 1] - v[a + 1], uz = v[c + 2] - v[a + 2], wx = v[d] - v[b], wy = v[d + 1] - v[b + 1], wz = v[d + 2] - v[b + 2];
        return new float[]{uy * wz - uz * wy, uz * wx - ux * wz, ux * wy - uy * wx};
    }
}
