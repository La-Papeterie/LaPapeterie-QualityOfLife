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

    /** Pli d'un coude ou d'un genou par une emote, NaN si la boîte n'est pas pliée ou l'est dans un autre sens. */
    @SuppressWarnings("unchecked")
    static float hinge(ModelPart.Cube cube) {
        if (off) return Float.NaN;
        try {
            Tuple<String, ?> t = (Tuple<String, ?>) active.invoke(cube);
            if (t == null || !bendable.isInstance(t.getB()) || Math.abs((float) axis.invoke(t.getB())) > 0.02f) return Float.NaN;
            float angle = (float) bend.invoke(t.getB());
            return Math.abs(angle) < 1e-4f ? Float.NaN : angle;
        } catch (ReflectiveOperationException e) {
            return Float.NaN;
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
            for (int q = 0; q < n; q += 4) BodyMesh.refold(mesh.v, out, q);
            return out;
        } catch (Throwable e) {
            off = true;
            com.mojang.logging.LogUtils.getLogger().warn("Emotes : corps non plié ({})", e.toString());
            return null;
        }
    }
}
