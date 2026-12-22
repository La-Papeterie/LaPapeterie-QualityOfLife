package com.persomanager.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Formes des coiffures, sans classe de Minecraft : des mèches taillées en biseau, posées l'une sur l'autre autour de la tête.
 * Repère de la tête en pixels (y vers le bas, visage en z = -4). Chaque forme est calculée une seule fois puis partagée.
 */
final class HairMesh {
    private HairMesh() {}

    static final int STYLES = 24;
    /** Valeurs par coin : x, y, z, u, v, nuance, normale (3), articulation. */
    static final int STRIDE = 10;
    /** Sous une capuche : seulement les mèches de devant. */
    static final float HOOD = 1000f;

    // Articulations : 0 fixe ; 1-4 nuque ; 5-8 queue attachée ; 9-12 mèches devant les épaules. La souplesse va de 1/4 à 1.
    static final int GROUPS = 13;
    static final float[][] PIVOT = {{-1.5f, 3.6f}, {-5.6f, 5.4f}, {-1.5f, -3.6f}};

    private static final float[][][] CACHE = new float[STYLES][26][];

    /** Coins de la coiffure. {@code cut} : bas du couvre-chef (sous -8 : tête nue), ou {@link #HOOD}. */
    static float[] get(int style, float cut, boolean far) {
        int k = cut == HOOD ? 1 : cut < -8f ? 0 : 2 + Math.min(10, (int) Math.ceil(cut + 8f));
        int i = k * 2 + (far ? 1 : 0);
        float[] m = CACHE[style][i];
        if (m == null) CACHE[style][i] = m = new Builder(style, far).bake(k);
        return m;
    }

    // ------------------------------------------------------------------ Vecteurs

    private static float[] v(float x, float y, float z) { return new float[]{x, y, z}; }
    private static float[] add(float[] a, float[] b, float k) { return v(a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k); }
    private static float[] sub(float[] a, float[] b) { return add(a, b, -1); }
    private static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static float[] cross(float[] a, float[] b) { return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]); }
    private static float[] unit(float[] a) { float l = (float) Math.sqrt(dot(a, a)); return l < 1e-6f ? v(0, -1, 0) : v(a[0] / l, a[1] / l, a[2] / l); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float[] lerp(float[] a, float[] b, float t) { return v(lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)); }
    private static float clamp(float a, float lo, float hi) { return Math.max(lo, Math.min(hi, a)); }
    private static float smooth(float t) { t = clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    /** Point d'une mèche : place, dehors, largeur, épaisseur, nuance. */
    private record Pt(float[] p, float[] n, float w, float t, float k) {}

    /** Longueur d'une mèche (hauteur de la pointe) selon sa place autour de la tête. */
    private interface Len { float at(float t); }

    private static final class Builder {
        /** Une face : coins x, y, z, u, v, nuance ; normale ; articulation ; mèche de devant ; attache (hauteur, 99 : aucune). */
        private record Face(float[][] c, float[] n, int pivot, boolean front, float tie) {}

        final List<Face> out = new ArrayList<>();
        final boolean far;
        final Random r;
        int pivot;
        boolean front;
        float tie = 99;
        /** Boucles : seulement les faces visibles. */
        boolean skull;

        Builder(int style, boolean far) {
            this.far = far;
            r = new Random(style * 101L + 7);
            style(style);
        }

        float rnd(float a, float b) { return a + r.nextFloat() * (b - a); }

        // -------------------------------------------------------------- Tour de tête

        /** Contour arrondi de la tête : 0 devant, 0,25 côté gauche du personnage (+x), 0,5 derrière, 0,75 (ou -0,25) côté droit. */
        float[] ring(float t, float rad) {
            t -= (float) Math.floor(t);
            float side = t * 4, a = side - (float) Math.floor(side + 0.5f); // -0,5..0,5 le long d'une face
            int f = ((int) Math.floor(side + 0.5f)) & 3;
            float u = a * 2, c = 0.80f, x = u, z = 1; // coins coupés
            if (Math.abs(u) > c) { float e = (Math.abs(u) - c) / (1 - c); x = Math.signum(u) * lerp(c, 0.93f, e); z = lerp(1, 0.93f, e); }
            x *= rad; z *= rad;
            return switch (f) { case 0 -> v(x, 0, -z); case 1 -> v(z, 0, x); case 2 -> v(-x, 0, z); default -> v(-z, 0, -x); };
        }

        float[] out(float t) {
            float[] a = ring(t - 0.02f, 1), b = ring(t + 0.02f, 1);
            return unit(v(b[2] - a[2], 0, -(b[0] - a[0])));
        }

        // -------------------------------------------------------------- Formes

        void face(float[] n, float[][] c) { out.add(new Face(c, n, pivot, front, tie)); }

        static float[] corner(float[] p, float u, float v, float k) { return new float[]{p[0], p[1], p[2], u, v, k}; }

        /** Mèche : bande épaisse qui suit les points ; la texture finit par une pointe effilée. */
        void lock(List<Pt> l) { lock(l, true); }

        void lock(List<Pt> l, boolean sides) {
            if (far && l.size() > 5) { // de loin : un point sur deux
                List<Pt> s = new ArrayList<>();
                for (int i = 0; i < l.size(); i++) if (i == 0 || i == l.size() - 1 || i % 2 == 0) s.add(l.get(i));
                l = s;
            }
            int n = l.size(), strip = r.nextInt(8);
            float[] at = new float[n];
            for (int i = n - 2; i >= 0; i--) { float[] d = sub(l.get(i + 1).p, l.get(i).p); at[i] = at[i + 1] + (float) Math.sqrt(dot(d, d)); }
            float[][] a = new float[n][], b = new float[n][], c = new float[n][], e = new float[n][];
            for (int i = 0; i < n; i++) {
                Pt q = l.get(i);
                float[] d = unit(sub(l.get(Math.min(n - 1, i + 1)).p, l.get(Math.max(0, i - 1)).p)), w = unit(cross(d, q.n)), o = unit(cross(w, d));
                a[i] = add(q.p, w, -q.w / 2); b[i] = add(q.p, w, q.w / 2);
                c[i] = add(a[i], o, -q.t); e[i] = add(b[i], o, -q.t);
            }
            float u0 = strip / 8f + 0.004f, u1 = (strip + 1) / 8f - 0.004f;
            for (int i = 0; i + 1 < n; i++) {
                float k0 = l.get(i).k, k1 = l.get(i + 1).k, v0 = 1 - at[i] / 32f, v1 = 1 - at[i + 1] / 32f;
                quad(a[i], b[i], b[i + 1], a[i + 1], u0, u1, v0, v1, k0, k1, mid(l, i));
                if (far || !sides) continue;
                float us = u0 + 0.3f / 8; // tranche : le bord sombre de la mèche
                quad(c[i], a[i], a[i + 1], c[i + 1], us, u0, v0, v1, k0 * 0.86f, k1 * 0.86f, sub(a[i], b[i]));
                quad(b[i], e[i], e[i + 1], b[i + 1], u1, u1 - 0.3f / 8, v0, v1, k0 * 0.86f, k1 * 0.86f, sub(b[i], a[i]));
            }
        }

        private static float[] mid(List<Pt> l, int i) { return add(l.get(i).n, l.get(i + 1).n, 1); }

        void quad(float[] a, float[] b, float[] c, float[] d, float u0, float u1, float v0, float v1, float k0, float k1, float[] out) {
            float[] n = unit(cross(sub(c, a), sub(d, b)));
            if (dot(n, out) < 0) n = v(-n[0], -n[1], -n[2]);
            face(n, new float[][]{corner(a, u0, v0, k0), corner(b, u1, v0, k0), corner(c, u1, v1, k1), corner(d, u0, v1, k1)});
        }

        /** Bloc incliné : boucle, élastique, perle. */
        void block(float x, float y, float z, float w, float h, float d, float rx, float ry, float rz, float k) {
            float[][] c = new float[8][];
            for (int i = 0; i < 8; i++) {
                float px = ((i & 1) * 2 - 1) * w / 2, py = ((i >> 1 & 1) * 2 - 1) * h / 2, pz = ((i >> 2) * 2 - 1) * d / 2, t;
                t = py; py = (float) (t * Math.cos(rx) - pz * Math.sin(rx)); pz = (float) (t * Math.sin(rx) + pz * Math.cos(rx));
                t = px; px = (float) (t * Math.cos(ry) + pz * Math.sin(ry)); pz = (float) (-t * Math.sin(ry) + pz * Math.cos(ry));
                t = px; px = (float) (t * Math.cos(rz) - py * Math.sin(rz)); py = (float) (t * Math.sin(rz) + py * Math.cos(rz));
                c[i] = v(x + px, y + py, z + pz);
            }
            int strip = r.nextInt(8);
            float u0 = strip / 8f + 0.004f, u1 = (strip + 1) / 8f - 0.004f, v0 = r.nextInt(20) / 32f, v1 = v0 + Math.min(h, 6) / 32f;
            float[] o = v(x, y, z);
            for (int[] f : new int[][]{{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {4, 5, 1, 0}, {2, 3, 7, 6}}) {
                float[] m = lerp(lerp(c[f[0]], c[f[2]], 0.5f), lerp(c[f[1]], c[f[3]], 0.5f), 0.5f);
                if (skull && dot(unit(sub(m, o)), unit(v(x, y + 4.6f, z))) < -0.15f) continue; // face tournée vers le crâne
                quad(c[f[0]], c[f[1]], c[f[2]], c[f[3]], u0, u1, v0, v1, k, k * 0.94f, sub(m, o));
            }
        }

        /** Boule à facettes : chignon, pompons d'une coiffure. */
        void ball(float x, float y, float z, float rx, float ry, float rz, float k) {
            int n = far ? 6 : 8, m = far ? 3 : 5;
            for (int j = 0; j < m; j++) for (int i = 0; i < n; i++) {
                float[][] c = new float[4][];
                for (int q = 0; q < 4; q++) {
                    double a = Math.PI * 2 * (i + (q == 1 || q == 2 ? 1 : 0)) / n, b = Math.PI * (j + (q >= 2 ? 1 : 0)) / m;
                    c[q] = v(x + (float) (Math.sin(b) * Math.cos(a)) * rx, y - (float) Math.cos(b) * ry, z + (float) (Math.sin(b) * Math.sin(a)) * rz);
                }
                float u = (i % 8) / 8f, s = k * (0.94f + 0.12f * ((i + j) & 1));
                quad(c[0], c[1], c[2], c[3], u + 0.004f, u + 0.121f, 0.2f + j / 16f, 0.2f + (j + 1) / 16f, s, s, sub(lerp(c[0], c[2], 0.5f), v(x, y, z)));
            }
        }

        // -------------------------------------------------------------- Coupes

        /** Reflet : clair sur la courbe du crâne, plus sombre à la racine et sous la masse. */
        float sheen(float y, float tip) {
            float band = 1 - Math.min(1, Math.abs(y + 7.1f) / 1.7f);
            return 0.98f + 0.16f * smooth(band) - 0.10f * smooth((y + 5) / 4) + (y > tip - 1.5f ? 0.05f : 0);
        }

        /** Largeur d'une mèche selon sa hauteur. */
        float px = 0, whorl = 1.6f, high = 0.35f, body = 0.35f, wave, open = 0.12f, frontZ = -4.1f;

        /** Mèche qui part de la raie, passe la courbe du crâne et tombe jusqu'à {@code tip}. */
        void fall(float t, float rad, float tip, float w, float th, float k, boolean sides) {
            float s = t - (float) Math.floor(t + 0.5f); // -0,5..0,5
            float[] e = ring(t, rad), n = out(t);
            float up = -8.55f - high - (rad - 4.7f) * 0.8f;
            float rz = clamp(e[2] * 0.75f, frontZ + 0.5f, whorl), rx = px + Math.signum(e[0] - px) * 0.12f;
            if (Math.abs(s) > 0.36f) { rx = px * 0.4f + e[0] * 0.12f; rz = whorl; }
            List<Pt> l = new ArrayList<>();
            float[] top = v(0, -1, 0);
            l.add(new Pt(v(rx, up, rz), top, w * 0.8f, th, k * 0.80f));
            l.add(new Pt(v(lerp(rx, e[0], 0.55f), up + 0.08f, lerp(rz, e[2], 0.55f)), top, w, th, k * 0.97f));
            l.add(new Pt(v(e[0] * 0.9f, -8.35f - high * 0.6f, e[2] * 0.9f), unit(add(top, n, 0.9f)), w, th, k * 1.08f));
            l.add(new Pt(v(e[0], -7.3f, e[2]), n, w * 1.02f, th, k * sheen(-7.3f, tip)));
            hang(l, t, rad, -7.3f, tip, w, th, k);
            lock(l, sides);
        }

        /** Partie qui tombe : s'écarte un peu puis se resserre ; sous le cou, elle passe derrière ou devant l'épaule. */
        void hang(List<Pt> l, float t, float rad, float from, float tip, float w, float th, float k) {
            float[] e = ring(t, rad), n = out(t);
            float len = tip - from, phase = rnd(0, 6.28f), step = wave > 0 ? 1.15f : 2.1f;
            int c = Math.max(1, Math.round(len / step));
            boolean back = e[2] > -1.2f;
            for (int i = 1; i <= c; i++) {
                float q = i / (float) c, y = from + len * q;
                float o = body * (float) Math.sin(Math.PI * clamp((y + 7.3f) / 9f, 0, 1)) - (tip < 1 ? 0.45f * smooth((q - 0.6f) / 0.4f) : 0);
                float[] p = v(e[0] + n[0] * o, y, e[2] + n[2] * o), m = n;
                float neck = smooth((y + 3.2f) / 3.4f);
                if (tip > 0.6f && neck > 0) { // cheveux longs : autour des épaules, puis le long du dos
                    float z = back ? Math.max(p[2], 3.55f + (rad - 4.7f)) : Math.min(p[2], -3.05f - (rad - 4.7f));
                    float x = back ? p[0] * lerp(1, 0.9f, smooth(y / 6)) : clamp(p[0], -3.9f, 3.9f);
                    if (back) z = lerp(z, Math.min(z, 4.25f + (rad - 4.7f)), smooth((y - 1) / 5));
                    p = v(lerp(p[0], x, neck), y, lerp(p[2], z, neck));
                    m = unit(lerp(n, v(n[0] * 0.25f, 0, back ? 1 : -1), neck));
                }
                if (wave > 0) {
                    float s = (float) Math.sin(phase + y * 1.45f) * wave * smooth((y + 8) / 3);
                    float[] side = unit(cross(m, v(0, 1, 0)));
                    p = add(add(p, side, s), m, (float) Math.cos(phase + y * 1.45f) * wave * 0.45f);
                }
                l.add(new Pt(p, m, w * (q > 0.99f ? 0.62f : lerp(1.04f, 0.9f, q)), th * (q > 0.99f ? 0.5f : 1), k * sheen(y, tip)));
            }
        }

        /** Deux couches de mèches tout autour ; {@code open} : demi-ouverture du visage (0 à 0,25). */
        void layers(int count, float w, Len len, float jag) {
            for (int layer = 0; layer < (far ? 1 : 2); layer++) {
                int n = layer == 0 ? count : count - 3;
                float rad = layer == 0 ? 4.72f : 5.05f;
                for (int i = 0; i < n; i++) {
                    float t = open + (1 - 2 * open) * (i + (layer == 0 ? 0.5f : rnd(0.3f, 0.7f))) / n;
                    float s = Math.min(t, 1 - t), tip = len.at(s);
                    float[] e = ring(t, rad);
                    boolean shoulder = e[2] > -1.2f && e[2] < 0.6f;
                    if (tip > 0.6f && shoulder && layer == 1) tip = rnd(-1.2f, 0.2f); // au-dessus de l'épaule
                    boolean f = e[2] <= -1.2f;
                    pivot = tip <= 0.6f ? 0 : f ? 3 : 1;
                    front = e[2] < -3.2f;
                    fall(t, rad, tip + rnd(-jag, jag) - (layer == 1 ? jag * 0.8f : 0), w * (layer == 0 ? 1.12f : rnd(0.8f, 1.05f)), layer == 0 ? 0.5f : 0.6f, (layer == 0 ? 0.90f : rnd(0.98f, 1.07f)), layer == 1 || i == 0 || i == n - 1); // couche du dessous : tranches cachées
                }
            }
            pivot = 0; front = false;
        }

        /** Frange droite ou effilée sur le front, de {@code a} à {@code b} (en x). */
        void fringe(float a, float b, float tip, float jag, float slant) {
            front = true;
            int n = Math.max(2, Math.round((b - a) / 1.45f));
            for (int layer = 0; layer < (far ? 1 : 2); layer++) for (int i = 0; i < n + layer; i++) {
                float x = a + (b - a) * (i + 0.5f - layer * 0.5f) / n, w = (b - a) / n * (layer == 0 ? 1.12f : 0.8f), z = layer == 0 ? -4.72f : -4.98f;
                x = clamp(x, -4.2f, 4.2f);
                float y = tip + rnd(-jag, jag) - layer * 0.35f - 0.05f * x * x * 0.6f, dx = slant * (y + 8);
                float k = layer == 0 ? 0.93f : rnd(1.0f, 1.07f);
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(lerp(px, x, 0.55f), -8.55f - high, -0.6f), v(0, -1, 0), w * 0.8f, 0.5f, k * 0.86f));
                l.add(new Pt(v(lerp(px, x, 0.85f), -8.5f - high, -2.9f), v(0, -1, -0.15f), w, 0.5f, k));
                l.add(new Pt(v(x - dx * 0.1f, -8.05f - high * 0.6f, z * 0.94f), unit(v(0, -1, -1)), w, 0.5f, k * 1.10f));
                l.add(new Pt(v(x + dx * 0.25f, lerp(-7.6f, y, 0.25f), z - 0.22f), v(0, 0, -1), w * 1.02f, 0.5f, k * 1.06f));
                l.add(new Pt(v(x + dx * 0.6f, lerp(-7.6f, y, 0.62f), z - 0.2f), v(0, 0, -1), w, 0.5f, k * 0.99f));
                l.add(new Pt(v(x + dx, y, z + 0.05f), v(0, 0, -1), w * 0.6f, 0.3f, k * 0.97f));
                lock(l);
            }
            front = false;
        }

        /** Grande mèche couchée en travers du front, de la raie vers la tempe opposée. {@code dir} : +1 vers +x. */
        void sweep(int dir, float start, float low) {
            front = true;
            int n = far ? 3 : 6;
            for (int i = 0; i < n; i++) {
                float q = i / (float) (n - 1), x0 = start - dir * (0.6f - 1.4f * q), k = rnd(0.98f, 1.07f), y1 = lerp(low, -6.9f, q) + rnd(-0.15f, 0.15f), z = -4.78f - 0.07f * i;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x0, -8.6f - high, -1.6f), v(0, -1, 0), 1.5f, 0.5f, k * 0.86f));
                l.add(new Pt(v(x0 + dir * 0.4f, -8.5f - high, -3.7f), unit(v(0, -1, -0.4f)), 1.7f, 0.5f, k * 1.04f));
                l.add(new Pt(v(lerp(x0, dir * 4.3f, 0.35f), lerp(-7.9f, y1, 0.22f), z - 0.2f), unit(v(0, -0.25f, -1)), 1.75f, 0.5f, k * 1.10f));
                l.add(new Pt(v(lerp(x0, dir * 4.3f, 0.72f), lerp(-7.6f, y1, 0.62f), z - 0.14f), v(0, 0, -1), 1.6f, 0.5f, k * 1.02f));
                l.add(new Pt(v(dir * 4.65f, y1, z + 0.35f), unit(v(dir * 0.7f, 0, -1)), 0.95f, 0.3f, k * 0.96f));
                lock(l);
            }
            front = false;
        }

        /** Touffe courte sur le dessus. {@code yaw} : direction (0 vers l'avant), {@code lift} : relevé de la pointe. */
        void tuft(float x, float y, float z, float yaw, float len, float w, float lift, float k) {
            float dx = (float) Math.sin(yaw), dz = (float) -Math.cos(yaw);
            float[] up = unit(v(-dx * 0.3f, -1, -dz * 0.3f));
            List<Pt> l = new ArrayList<>();
            l.add(new Pt(v(x, y + 0.35f, z), up, w * 0.85f, 0.7f, k * 0.82f));
            l.add(new Pt(v(x + dx * len * 0.45f, y - lift * 0.65f, z + dz * len * 0.45f), up, w, 0.8f, k * 1.02f));
            l.add(new Pt(v(x + dx * len * 0.8f, y - lift * 0.95f, z + dz * len * 0.8f), up, w * 0.85f, 0.65f, k * 1.1f));
            l.add(new Pt(v(x + dx * len, y - lift + 0.15f, z + dz * len), up, w * 0.45f, 0.3f, k * 1.06f));
            lock(l);
        }

        /** Calotte sombre sous les touffes, pour ne jamais voir le crâne entre elles. */
        void cap(float bottomSide, float bottomBack, float rad) {
            int n = far ? 8 : 16;
            for (int i = 0; i < n; i++) {
                float t0 = i / (float) n, t1 = (i + 1) / (float) n;
                float[] a = ring(t0, rad), b = ring(t1, rad);
                float ya = low(t0, bottomSide, bottomBack), yb = low(t1, bottomSide, bottomBack), k = 0.9f;
                float[] ta = v(a[0] * 0.86f, -8.72f, a[2] * 0.86f), tb = v(b[0] * 0.86f, -8.72f, b[2] * 0.86f), ea = v(a[0], -8.05f, a[2]), eb = v(b[0], -8.05f, b[2]);
                float u0 = (i % 8) / 8f + 0.004f, u1 = u0 + 0.117f;
                float[] n0 = add(out(t0), out(t1), 1), c = v(0, -8.72f, 0);
                front = a[2] < -4 && b[2] < -4;
                quad(c, c, tb, ta, u0, u1, 0.3f, 0.42f, k * 0.9f, k, v(0, -1, 0));
                quad(ta, tb, eb, ea, u0, u1, 0.42f, 0.45f, k, k * 1.05f, add(n0, v(0, -1, 0), 2));
                quad(ea, eb, v(b[0], yb, b[2]), v(a[0], ya, a[2]), u0, u1, 0.45f, 0.45f + (ya + 8) / 32f, k * 1.05f, k * 0.93f, n0);
            }
            front = false;
        }

        /** Bas de la calotte : dégage le front, descend en patte devant l'oreille puis vers la nuque. */
        private float low(float t, float side, float back) {
            float s = Math.min(t, 1 - t);
            if (s < 0.115f) return -7.35f;
            if (s < 0.15f) return lerp(-7.35f, side, 0.55f);
            return lerp(side, back, smooth((s - 0.27f) / 0.13f));
        }

        /** Côtés et nuque courts : petites mèches couchées vers l'arrière et le bas. */
        void sides(float bottomSide, float bottomBack, float rad, float w) {
            if (far) return;
            for (int row = 0; row < 2; row++) for (int sx = -1; sx <= 1; sx += 2) for (int i = 0; i < 8; i++) {
                float s = 0.155f + (0.5f - 0.155f) * (i + 0.5f * row) / 7.5f;
                if (s > 0.5f) continue;
                float t = sx > 0 ? s : 1 - s, y1 = low(t, bottomSide, bottomBack) - row * 1.25f + rnd(-0.3f, 0.3f), y0 = -8.1f + row * 0.1f;
                float t2 = t + sx * 0.022f, rr = rad + 0.16f + row * 0.13f, k = rnd(0.95f, 1.06f);
                float[] a = ring(t, rr * 0.97f), b = ring(t + sx * 0.01f, rr + 0.08f), c = ring(t2, rr - 0.12f);
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(a[0], y0, a[2]), unit(add(out(t), v(0, -1, 0), 0.6f)), w, 0.35f, k * 1.06f));
                l.add(new Pt(v(b[0], lerp(y0, y1, 0.5f), b[2]), out(t), w * 1.05f, 0.4f, k * 1.03f));
                l.add(new Pt(v(c[0], y1, c[2]), out(t2), w * 0.6f, 0.2f, k * 0.94f));
                lock(l);
            }
        }

        /** Mèches tirées de la lisière jusqu'à un point derrière la tête. */
        void pulled(float ty, float tz, float nape) {
            int n = far ? 12 : 22;
            for (int i = 0; i < n; i++) {
                float t = i / (float) n, s = Math.min(t, 1 - t), k = 0.95f + 0.08f * (i % 3) + rnd(-0.02f, 0.02f);
                float y0 = s < 0.115f ? -7.5f : s < 0.16f ? -5.9f : s < 0.26f ? -4.6f : lerp(-4.0f, nape, smooth((s - 0.26f) / 0.2f));
                float[] e = ring(t, 4.66f), nn = out(t);
                float[] a = v(e[0], y0, e[2]), z = v(e[0] * 0.13f, ty, tz);
                front = e[2] < -4.2f;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(a, nn, 1.5f, 0.35f, k * 0.93f));
                int c = 4;
                for (int j = 1; j <= c; j++) {
                    float q = j / (float) c;
                    float[] p = lerp(a, z, q);
                    // reste sur la surface arrondie du crâne
                    float cy = -4.3f, dx = p[0] / 4.85f, dy = (p[1] - cy) / 4.75f, dz = p[2] / 4.85f;
                    float m = (float) Math.pow(Math.pow(Math.abs(dx), 5) + Math.pow(Math.abs(dy), 5) + Math.pow(Math.abs(dz), 5), 0.2);
                    if (m > 0.01f) p = v(p[0] / m, cy + (p[1] - cy) / m, p[2] / m);
                    float[] g = unit(v((float) Math.pow(Math.abs(dx / m), 4) * Math.signum(dx), (float) Math.pow(Math.abs(dy / m), 4) * Math.signum(dy), (float) Math.pow(Math.abs(dz / m), 4) * Math.signum(dz)));
                    l.add(new Pt(p, g, lerp(1.75f, 0.8f, q * q), 0.4f, k * (0.98f + 0.14f * smooth(1 - Math.abs(p[1] + 7.8f) / 1.6f)) * (q > 0.99f ? 0.82f : 1)));
                }
                lock(l);
            }
            front = false;
        }

        /** Queue attachée : élastique puis mèches qui retombent. */
        void tail(float x, float y, float z, float dx, float dz, float len, float w, int count) {
            tie = y;
            block(x, y, z, 1.7f * w, 1.7f * w, 1.5f * w, 0, 0, 0, 0.5f);
            pivot = 2;
            for (int i = 0; i < (far ? 2 : count); i++) {
                double a = Math.PI * 2 * i / count;
                float ox = (float) Math.cos(a), oz = (float) Math.sin(a), k = i == 0 ? 0.92f : rnd(0.95f, 1.08f), tip = len * rnd(0.86f, 1.04f);
                float[] o = unit(v(ox + dx * 0.5f, 0, oz + dz * 0.5f));
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x + dx * 0.5f + ox * 0.35f * w, y - 0.1f, z + dz * 0.5f + oz * 0.35f * w), unit(v(ox, -0.6f, oz)), 1.1f * w, 0.8f, k * 0.85f));
                float[] rr = {0.12f, 0.35f, 0.65f, 1f}, out = {0.85f, 1.15f, 1.0f, 0.35f}, go = {1.5f, 2.0f, 2.0f, 1.7f};
                for (int j = 0; j < 4; j++)
                    l.add(new Pt(v(x + dx * go[j] + ox * out[j] * w, y + tip * rr[j], z + dz * go[j] + oz * out[j] * w), o, (j == 3 ? 0.9f : 1.75f) * w, 0.7f, k * (j == 0 ? 1.12f : 1.04f - j * 0.03f)));
                lock(l);
            }
            pivot = 0; tie = 99;
        }

        /** Natte ou rasta : une corde qui part du crâne et pend ; {@code knots} : renflements serrés. */
        void rope(float t, float tip, float w, boolean knots, boolean bead) {
            float[] e = ring(t, 4.7f + w * 0.42f), n = out(t);
            pivot = tip <= 0.6f ? 0 : e[2] <= -1.2f ? 3 : 1;
            front = e[2] < -3.2f;
            List<Pt> l = new ArrayList<>();
            float k = rnd(0.94f, 1.06f), rx = px + (e[0] - px) * 0.1f, rz = clamp(e[2] * 0.7f, -3.4f, whorl);
            l.add(new Pt(v(rx, -9.0f, rz), v(0, -1, 0), w * 0.9f, w * 0.7f, k * 0.85f));
            l.add(new Pt(v(lerp(rx, e[0], 0.6f), -9.05f, lerp(rz, e[2], 0.6f)), v(0, -1, 0), w, w * 0.7f, k));
            l.add(new Pt(v(e[0] * 0.95f, -8.35f, e[2] * 0.95f), unit(add(v(0, -1, 0), n, 1)), w, w * 0.8f, k * 1.1f));
            List<Pt> h = new ArrayList<>();
            float step = far ? 3f : knots ? 0.95f : 1.7f;
            int c = Math.max(2, Math.round((tip + 7.4f) / step));
            for (int i = 0; i <= c; i++) {
                float y = -7.4f + (tip + 7.4f) * i / c, neck = smooth((y + 3) / 3.2f);
                boolean back = e[2] > -1.2f;
                float x = e[0], z = e[2];
                if (tip > 0.6f && neck > 0) { z = lerp(z, back ? Math.max(z, 3.7f + w * 0.4f) : Math.min(z, -3.2f - w * 0.4f), neck); x = lerp(x, back ? x * 0.93f : clamp(x, -3.8f, 3.8f), neck); }
                float[] m = tip > 0.6f ? unit(lerp(n, v(n[0] * 0.3f, 0, back ? 1 : -1), neck)) : n;
                float g = knots ? (i % 2 == 0 ? 1.12f : 0.74f) : rnd(0.88f, 1.1f);
                h.add(new Pt(v(x + (knots ? 0 : rnd(-0.12f, 0.12f)), y, z), m, w * g, w * g * 0.85f, k * (knots ? (i % 2 == 0 ? 1.08f : 0.8f) : sheen(y, 99) * rnd(0.94f, 1.05f))));
            }
            l.add(h.get(0));
            lock(l);
            cord(h);
            Pt end = h.get(h.size() - 1);
            if (bead && !far) block(end.p[0] - end.n[0] * w * 0.4f, end.p[1] + 0.3f, end.p[2] - end.n[2] * w * 0.4f, w * 1.15f, 0.8f, w * 1.15f, 0, 0, 0, 0.55f);
            pivot = 0; front = false;
        }

        /** Corde à quatre faces (dessus, tranches, dessous), sans pointe effilée. */
        void cord(List<Pt> l) {
            int strip = r.nextInt(8);
            float u0 = strip / 8f + 0.004f, u1 = u0 + 0.117f, d = 0;
            for (int i = 0; i + 1 < l.size(); i++) {
                Pt a = l.get(i), b = l.get(i + 1);
                float[] wa = unit(cross(v(0, 1, 0), a.n)), wb = unit(cross(v(0, 1, 0), b.n));
                float v0 = d / 32f % 0.5f, v1 = v0 + (b.p[1] - a.p[1]) / 32f;
                d += b.p[1] - a.p[1];
                float[][] x = {add(a.p, wa, -a.w / 2), add(a.p, wa, a.w / 2), add(b.p, wb, b.w / 2), add(b.p, wb, -b.w / 2)}, y = new float[4][];
                for (int j = 0; j < 4; j++) y[j] = add(x[j], j < 2 ? a.n : b.n, -(j < 2 ? a.t : b.t));
                quad(x[0], x[1], x[2], x[3], u0, u1, v0, v1, a.k, b.k, a.n);
                if (far) continue;
                quad(y[0], x[0], x[3], y[3], u0, u1, v0, v1, a.k * 0.88f, b.k * 0.88f, sub(x[0], x[1]));
                quad(x[1], y[1], y[2], x[2], u0, u1, v0, v1, a.k * 0.88f, b.k * 0.88f, sub(x[1], x[0]));
            }
        }

        /** Masse de boucles serrées sur un volume arrondi ; {@code low} : bas des côtés, {@code nape} : bas derrière. */
        void curls(int n, float rx, float ry, float low, float nape, float s0, float s1) {
            skull = true;
            if (far) { n /= 3; s0 *= 1.7f; s1 *= 1.7f; }
            for (int i = 0; i < n; i++) { // répartition régulière sur une sphère
                double y = 1 - 2 * (i + 0.5) / n, a = i * 2.399963, q = Math.sqrt(1 - y * y);
                float dx = (float) (Math.cos(a) * q), dy = (float) -y, dz = (float) (Math.sin(a) * q);
                float m = (float) Math.pow(Math.pow(Math.abs(dx), 3) + Math.pow(Math.abs(dy), 3) + Math.pow(Math.abs(dz), 3), 1 / 3.0);
                float px = dx / m * rx, py = -4.6f + dy / m * ry, pz = dz / m * rx, s = rnd(s0, s1);
                if (py > lerp(low, nape, smooth(pz / 3))) continue;
                if (pz < -2.6f && py > -7.6f) continue; // visage dégagé
                if (pz < 0 && py > -4.4f && low < -1) continue;
                front = pz < -4 && py > -8.2f;
                float k = 0.98f + 0.10f * smooth((-py - 5) / 5) + rnd(-0.09f, 0.07f);
                block(px, py, pz, s, s * rnd(0.85f, 1.1f), s, rnd(-0.6f, 0.6f), rnd(-0.8f, 0.8f), rnd(-0.6f, 0.6f), k);
            }
            front = false; skull = false;
        }

        // -------------------------------------------------------------- Les 24 coiffures

        void style(int st) {
            switch (st) {
                case 1 -> { // court
                    cap(-4.6f, -3.6f, 4.62f); sides(-4.4f, -3.3f, 4.62f, 1.5f);
                    top(4, 5, 3.0f, 0.32f, 0.32f, 0.55f);
                }
                case 3 -> { high = 0.25f; cap(-4.2f, -2.4f, 4.62f); sides(-3.7f, -1.9f, 4.64f, 1.6f); open = 0.13f; crown(-5.6f); fringe(-4.4f, 4.4f, -5.35f, 0.35f, 0); }
                case 4 -> { open = 0.105f; px = 1.2f; layers(19, 1.95f, s -> -0.1f, 0.45f); parted(1.2f, -3.6f); }
                case 5 -> { open = 0.105f; layers(19, 1.95f, s -> s < 0.2f ? 4.2f : 9.5f, 1.0f); parted(0, -3.2f); }
                case 6 -> { cap(-3.6f, -1.6f, 4.62f); wave = 0.4f; body = 0.6f; high = 0.3f; open = 0.13f; layers(15, 1.4f, s -> lerp(-2.4f, -0.5f, smooth((s - 0.2f) / 0.2f)), 0.6f); curls(210, 5.35f, 5.3f, -2.6f, -1.0f, 1.0f, 1.45f); }
                case 7 -> { pulled(-8.2f, 4.9f, -1.4f); tie = -8.4f; block(0, -8.5f, 4.9f, 2.6f, 2.2f, 1.4f, 0.6f, 0, 0, 0.5f); ball(0, -9.1f, 6.1f, 2.35f, 2.2f, 2.0f, 1.02f); bunWrap(); tie = 99; }
                case 8 -> mohawk();
                case 9 -> { pulled(-6.2f, 4.9f, -1.8f); wisps(-3.6f); tail(0, -6.3f, 5.6f, 0, 0.75f, 10.5f, 1f, 5); }
                case 10 -> { cap(-7.1f, -6.8f, 4.22f); top(4, 5, 3.3f, 0.85f, 0.28f, 0.9f); }
                case 11 -> { cap(-7.0f, -6.0f, 4.6f); for (int i = 0; i < 20; i++) { float s = 0.13f + 0.74f * (i + 0.5f) / 20, d = Math.min(s, 1 - s); rope(s, d < 0.19f ? rnd(1.2f, 2.4f) : d < 0.31f ? rnd(-0.6f, 0.2f) : rnd(5.5f, 7.5f), 0.95f, true, true); } }
                case 12 -> slick();
                case 13 -> { px = -2.2f; open = 0.105f; layers(19, 1.95f, s -> s < 0.2f ? 3.4f : 8f, 1.0f); sweep(1, -2.2f, -3.9f); parted(-2.2f, -3.4f); }
                case 14 -> { high = 0.45f; body = 0.6f; px = -1.4f; open = 0.105f; layers(19, 1.95f, s -> lerp(0.35f, -3.4f, smooth((s - 0.12f) / 0.32f)), 0.18f); sweep(1, -1.4f, -4.9f); parted(-1.4f, -2.2f); }
                case 15 -> { cap(-3.4f, -1.6f, 4.62f); curls(330, 6.4f, 6.4f, -2.4f, -1.0f, 1.25f, 1.75f); }
                case 16 -> { wave = 0.5f; body = 0.6f; high = 0.5f; open = 0.105f; px = 0.8f; layers(18, 1.85f, s -> s < 0.2f ? 3.6f : 7.4f, 1.0f); parted(0.8f, -3.0f); }
                case 17 -> { pulled(-6.6f, 4.7f, -1.6f); fringe(-4.3f, 4.3f, -5.7f, 0.3f, 0); for (int sx = -1; sx <= 1; sx += 2) tail(sx * 5.1f, -6.4f, 0.9f, sx * 0.85f, 0.1f, 8.2f, 0.9f, 5); }
                case 18 -> undercut();
                case 19 -> { cap(-4.6f, -2.4f, 4.62f); sides(-4.4f, -2.2f, 4.62f, 1.5f); open = 0.33f; high = 0.2f; layers(9, 1.9f, s -> 4.6f, 0.9f); top(4, 5, 3.0f, 0.38f, 0.32f, -0.4f); }
                case 20 -> { cap(-4.4f, -3.2f, 4.62f); sides(-3.7f, -2.6f, 4.66f, 1.6f); px = 2.4f; high = 0.35f; crown(-5.8f); sweep(-1, 2.4f, -4.6f); }
                case 21 -> { open = 0.105f; layers(19, 1.95f, s -> s < 0.2f ? 3.8f : 8.2f, 1.0f); pulledTop(); tail(0, -7.4f, 5.7f, 0, 0.6f, 6.2f, 0.72f, 4); wisps(-3.0f); }
                case 22 -> { cap(-7.0f, -6.0f, 4.6f); for (int i = 0; i < 16; i++) { float s = 0.13f + 0.74f * (i + 0.5f) / 16, d = Math.min(s, 1 - s); rope(s, d < 0.19f ? rnd(1.6f, 2.8f) : d < 0.31f ? rnd(-0.7f, 0.2f) : rnd(5.5f, 8f), 1.4f, false, false); } }
                case 23 -> { open = 0.105f; px = -0.8f; layers(20, 1.95f, s -> s < 0.2f ? 6.4f : 15.5f, 1.3f); parted(-0.8f, -3.0f); }
                default -> {} // 0 chauve, 2 rasé : peints sur la tête
            }
        }

        /** Dessus ébouriffé : rangées de touffes couchées vers l'avant. */
        void top(int rows, int cols, float len, float lift, float spread, float tilt) {
            for (int j = rows - 1; j >= 0; j--) for (int i = 0; i < cols; i++) {
                float x = (i + 0.5f - cols / 2f + (j % 2 - 0.5f) * 0.4f) * 8.6f / cols + rnd(-0.3f, 0.3f), z = -2.3f + j * 6.2f / (rows - 1) + rnd(-0.45f, 0.45f);
                float yaw = -x * 0.10f * (tilt > 0.3f ? -1 : 1) + rnd(-spread, spread) + tilt * 0.6f;
                front = j == 0;
                tuft(x * 0.92f, -8.72f - rnd(0, 0.2f), z, yaw, len * rnd(0.8f, 1.25f) * (j == 0 ? 0.8f : 1), rnd(1.7f, 2.3f), lift * rnd(0.55f, 1.35f) * (j == 0 ? 1.2f : 1), rnd(0.94f, 1.07f));
            }
            front = false;
        }

        /** Dessus lisse d'une coupe courte : mèches de la raie jusqu'à la courbe du crâne. */
        void crown(float tip) {
            int n = far ? 10 : 18;
            for (int i = 0; i < n; i++) {
                float t = 0.13f + 0.74f * (i + 0.5f) / n;
                fall(t, 4.86f, tip + rnd(-0.4f, 0.4f), 1.85f, 0.45f, rnd(0.96f, 1.05f), true);
            }
        }

        /** Mèches de devant, de la raie vers les tempes : dégagent le front en rideau. */
        void parted(float x, float tip) {
            front = true;
            for (int sx = -1; sx <= 1; sx += 2) for (int i = 0; i < (far ? 1 : 3); i++) {
                float k = rnd(0.99f, 1.07f), z = -4.72f - 0.16f * i, y = tip - i * 0.9f + rnd(-0.2f, 0.2f), ex = sx * (4.55f + 0.16f * i);
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x + sx * 0.15f, -8.6f - high, -2.4f + i * 0.5f), v(0, -1, 0), 1.7f, 0.5f, k * 0.84f));
                l.add(new Pt(v(x + sx * 0.75f, -8.55f - high, -4.0f), unit(v(0, -1, -0.5f)), 1.75f, 0.5f, k * 1.04f));
                l.add(new Pt(v(lerp(x, ex, 0.55f), -7.75f, z - 0.1f), unit(v(sx * 0.2f, -0.5f, -1)), 1.7f, 0.5f, k * 1.12f));
                l.add(new Pt(v(lerp(x, ex, 0.93f), -6.3f, z), unit(v(sx * 0.6f, -0.1f, -1)), 1.55f, 0.5f, k * 1.03f));
                l.add(new Pt(v(ex, lerp(-6.3f, y, 0.55f), z + 0.25f), unit(v(sx, 0, -1)), 1.4f, 0.5f, k * 0.97f));
                l.add(new Pt(v(ex + sx * 0.05f, y, z + 0.5f), unit(v(sx, 0, -1)), 0.8f, 0.3f, k * 0.95f));
                lock(l);
            }
            front = false;
        }

        /** Deux fines mèches échappées devant les oreilles. */
        void wisps(float tip) {
            if (far) return;
            front = true;
            for (int sx = -1; sx <= 1; sx += 2) {
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(sx * 3.6f, -7.9f, -4.7f), unit(v(0, -0.7f, -1)), 0.9f, 0.4f, 0.95f));
                l.add(new Pt(v(sx * 4.4f, -6.2f, -4.85f), unit(v(sx, 0, -1)), 0.95f, 0.4f, 1.08f));
                l.add(new Pt(v(sx * 4.75f, -4.6f, -4.7f), unit(v(sx, 0, -1)), 0.85f, 0.4f, 1f));
                l.add(new Pt(v(sx * 4.55f, tip, -4.6f), unit(v(sx, 0, -1)), 0.5f, 0.3f, 0.98f));
                lock(l);
            }
            front = false;
        }

        /** Cheveux du dessus ramenés vers l'arrière (demi-queue). */
        void pulledTop() {
            int n = far ? 5 : 9;
            for (int i = 0; i < n; i++) {
                float q = (i + 0.5f) / n * 2 - 1, k = rnd(0.97f, 1.07f), x = q * 4.5f;
                front = true;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x, -7.5f + Math.abs(q) * 0.8f, -4.85f), v(0, 0, -1), 1.3f, 0.5f, k * 0.95f));
                l.add(new Pt(v(x, -8.75f, -4.2f), unit(v(0, -1, -1)), 1.4f, 0.5f, k * 1.12f));
                l.add(new Pt(v(x * 0.98f, -9.35f + Math.abs(q) * 0.3f, -0.8f), v(0, -1, 0), 1.45f, 0.5f, k * 1.03f));
                l.add(new Pt(v(x * 0.7f, -9.2f + Math.abs(q) * 0.3f, 3.2f), v(0, -1, 0.3f), 1.2f, 0.5f, k));
                l.add(new Pt(v(x * 0.14f, -7.6f, 5.6f), unit(v(0, -0.5f, 1)), 0.7f, 0.5f, k * 0.82f));
                lock(l);
            }
            front = false;
        }

        /** Mèche enroulée autour du chignon. */
        void bunWrap() {
            if (far) return;
            for (int j = 0; j < 2; j++) {
                List<Pt> l = new ArrayList<>();
                for (int i = 0; i <= 7; i++) {
                    double a = Math.PI * 2 * i / 7.5 + j * 2.6;
                    float ca = (float) Math.cos(a), sa = (float) Math.sin(a), h = lerp(-0.7f, 0.75f, i / 7f) * (j == 0 ? 1 : -1);
                    float q = (float) Math.sqrt(1 - Math.min(0.9f, h * h * 0.6f));
                    l.add(new Pt(v(ca * 2.55f * q, -9.1f - h * 1.6f, 6.1f + sa * 2.2f * q), unit(v(ca, -h * 0.4f, sa)), 1.15f, 0.4f, 0.98f + 0.1f * ((i + j) & 1)));
                }
                lock(l);
            }
        }

        void mohawk() {
            front = false;
            int n = far ? 5 : 9;
            for (int side = 0; side < (far ? 1 : 3); side++) for (int i = 0; i < n; i++) {
                float q = (i + (side == 1 ? 0.5f : 0)) / n, a = -0.95f + q * 2.35f; // de l'avant du front à la nuque
                float cy = -4.3f, sy = (float) -Math.cos(a), sz = (float) Math.sin(a), m = (float) Math.pow(Math.pow(Math.abs(sy), 6) + Math.pow(Math.abs(sz), 6), 1 / 6.0);
                float y = cy + sy / m * 4.3f, z = sz / m * 4.3f, x = (side - 1) * 0.62f, h = (3.2f + 1.5f * (float) Math.sin(q * Math.PI)) * rnd(0.85f, 1.1f) * (side == 1 ? 1.12f : 0.85f);
                if (far) x = 0;
                float dy = (float) -Math.cos(a * 0.72f + 0.05f), dz = (float) Math.sin(a * 0.72f + 0.05f);
                float[] o = side == 1 ? v(0, dz, -dy) : v(Math.signum(x), 0, 0);
                float k = rnd(0.94f, 1.05f);
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x, y + dy * -0.4f, z + dz * -0.4f), o, 1.7f, 1.0f, k * 0.8f));
                l.add(new Pt(v(x * 1.15f, y + dy * h * 0.4f, z + dz * h * 0.4f + 0.05f), o, 1.75f, 0.9f, k * 0.98f));
                l.add(new Pt(v(x * 0.8f, y + dy * h * 0.75f, z + dz * h * 0.75f + 0.15f), o, 1.3f, 0.6f, k * 1.08f));
                l.add(new Pt(v(x * 0.3f, y + dy * h, z + dz * h + 0.35f), o, 0.55f, 0.2f, k * 1.14f));
                lock(l);
            }
        }

        /** Plaqué : mèches peignées du front vers la nuque. */
        void slick() {
            cap(-4.4f, -2.4f, 4.6f);
            int n = far ? 5 : 8;
            for (int layer = 0; layer < (far ? 1 : 2); layer++) for (int i = 0; i < n - layer; i++) {
                float q = (i + 0.5f + layer * 0.5f) / n * 2 - 1, x = q * 4.55f, k = layer == 0 ? 0.95f : rnd(1f, 1.07f), u = layer * 0.22f, c = Math.abs(q) * 0.35f;
                front = true;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x * 0.96f, -7.55f, -4.75f - u), v(0, 0, -1), 1.4f, 0.4f, k * 0.93f));
                l.add(new Pt(v(x * 0.96f, -8.95f - u + c, -4.45f), unit(v(0, -1, -1)), 1.45f, 0.5f, k * 1.12f));
                l.add(new Pt(v(x, -9.55f - u + c, -2.4f), v(0, -1, 0), 1.45f, 0.5f, k * 1.08f));
                l.add(new Pt(v(x, -9.15f - u + c, 1.6f), v(0, -1, 0.1f), 1.45f, 0.5f, k));
                l.add(new Pt(v(x * 0.97f, -8.2f + c, 4.5f + u), unit(v(0, -1, 1)), 1.45f, 0.5f, k * 1.08f));
                l.add(new Pt(v(x * 0.93f, -5.2f, 4.95f + u), v(0, 0, 1), 1.4f, 0.5f, k * 0.98f));
                l.add(new Pt(v(x * 0.85f, -2.3f + rnd(-0.4f, 0.4f) - u, 4.8f), v(0, 0, 1), 0.9f, 0.3f, k * 0.92f));
                lock(l);
            }
            front = false;
            for (int sx = -1; sx <= 1; sx += 2) for (int i = 0; i < (far ? 2 : 4); i++) { // côtés peignés vers l'arrière
                float y = -7.6f + i * 0.95f, k = rnd(0.96f, 1.06f);
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(sx * 4.62f, y, -3.6f + i * 0.35f), v(sx, 0, 0), 1.1f, 0.35f, k * 0.96f));
                l.add(new Pt(v(sx * 4.9f, y + 0.2f, -0.8f), v(sx, 0, 0), 1.3f, 0.4f, k * 1.08f));
                l.add(new Pt(v(sx * 4.88f, y + 0.8f, 2.4f), v(sx, 0, 0), 1.3f, 0.4f, k));
                l.add(new Pt(v(sx * 4.4f, y + 1.7f, 4.75f), unit(v(sx, 0, 1)), 0.8f, 0.3f, k * 0.93f));
                lock(l);
            }
        }

        /** Undercut : côtés ras (peints), dessus long rabattu d'un côté. */
        void undercut() {
            cap(-7.2f, -6.9f, 4.22f);
            int n = far ? 4 : 7;
            for (int layer = 0; layer < (far ? 1 : 2); layer++) for (int i = 0; i < n; i++) {
                float z = -4.2f + (i + 0.5f * layer) * 8.6f / n, k = layer == 0 ? 0.94f : rnd(1f, 1.07f), u = layer * 0.3f, y = lerp(-3.6f, -5.0f, i / (float) n) + rnd(-0.4f, 0.4f) - layer * 0.7f;
                front = z < -3.2f;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(-4.1f, -8.5f, z), unit(v(-0.6f, -1, 0)), 1.5f, 0.5f, k * 0.86f));
                l.add(new Pt(v(-2.4f, -9.5f - u, z - 0.2f), unit(v(-0.2f, -1, 0)), 1.6f, 0.6f, k * 1.02f));
                l.add(new Pt(v(1.2f, -9.75f - u, z - 0.35f), v(0, -1, 0), 1.65f, 0.6f, k * 1.08f));
                l.add(new Pt(v(4.2f, -8.9f - u * 0.6f, z - 0.4f), unit(v(1, -1, 0)), 1.6f, 0.6f, k * 1.12f));
                l.add(new Pt(v(5.15f + u * 0.6f, -7.0f, z - 0.4f), v(1, 0, 0), 1.5f, 0.6f, k));
                l.add(new Pt(v(4.95f + u * 0.4f, y, z - 0.2f), v(1, 0, 0), 0.9f, 0.3f, k * 0.95f));
                lock(l);
            }
            for (int i = 0; i < 7; i++) { // derrière : le dessus se referme sur la nuque rasée
                float x = -3.8f + i * 1.4f, k = rnd(0.95f, 1.05f), top = x < -2 ? -9.0f : x > 3.5f ? -9.1f : -9.75f;
                List<Pt> l = new ArrayList<>();
                l.add(new Pt(v(x, top, 2.6f), v(0, -1, 0), 1.6f, 0.4f, k));
                l.add(new Pt(v(x + 0.1f, top + 0.35f, 4.4f), unit(v(0, -1, 1)), 1.65f, 0.5f, k * 1.08f));
                l.add(new Pt(v(x + 0.25f, -7.6f, 4.75f), v(0, 0, 1), 1.55f, 0.5f, k));
                l.add(new Pt(v(x + 0.4f, -6.3f + rnd(-0.4f, 0.4f), 4.4f), v(0, 0, 1), 0.9f, 0.3f, k * 0.93f));
                lock(l);
            }
            front = false;
        }

        // -------------------------------------------------------------- Mise à plat

        /**
         * k = 0 : tête nue ; 1 : capuche ; sinon couvre-chef descendant jusqu'à y = k - 10. Ce qu'il recouvre est coupé net,
         * et ce qui dépasse sort de sous son bord au lieu de le traverser.
         */
        float[] bake(int k) {
            List<Face> l = out;
            float y = k - 10f, rim = y > 0.5f ? 4.85f : 4.5f;
            if (k == 1) { y = -7.45f; }
            if (k > 0) {
                l = new ArrayList<>();
                for (Face f : out) {
                    if (k == 1 && !f.front) continue;
                    if (f.tie < 90 && (k == 1 || f.tie < y + 1.2f)) continue; // queue attachée sous le couvre-chef
                    if (f.tie < 90) { l.add(f); continue; }
                    float[][] c = clip(f.c, y, true);
                    if (c.length < 3) continue;
                    if (k > 1) { // coupes supplémentaires : la mèche se resserre en courbe sous le bord
                        for (float[][] p : new float[][][]{clip(c, y + 0.7f, false), clip(clip(c, y + 0.7f, true), y + 1.6f, false), clip(c, y + 1.6f, true)})
                            if (p.length >= 3) l.add(new Face(squeeze(p, y, rim), f.n, f.pivot, f.front, f.tie));
                    } else {
                        for (int i = 0; i < c.length; i++) if (c[i][1] < 0.3f) { c[i] = c[i].clone(); c[i][0] = clamp(c[i][0], -4.3f, 4.3f); c[i][2] = Math.max(c[i][2], -5.1f); }
                        l.add(new Face(c, f.n, f.pivot, f.front, f.tie));
                    }
                }
            }
            int n = 0;
            for (Face f : l) n += (f.c.length - 1) / 2 * 4;
            float[] m = new float[n * STRIDE];
            int o = 0;
            for (Face f : l) for (int i = 1; i + 1 < f.c.length; i += 2) { // un polygone de n coins devient des quadrilatères
                float[][] q = {f.c[0], f.c[i], f.c[i + 1], f.c[Math.min(i + 2, f.c.length - 1)]};
                for (float[] c : q) {
                    System.arraycopy(c, 0, m, o, 6);
                    m[o + 6] = f.n[0]; m[o + 7] = f.n[1]; m[o + 8] = f.n[2];
                    m[o + 9] = group(f.pivot, c[1]);
                    o += STRIDE;
                }
            }
            return m;
        }

        static int group(int pivot, float y) {
            if (pivot == 0) return 0;
            float w = pivot == 2 ? (y + 6.2f) / 3f : (y + 2.4f) / 3.6f;
            int s = (int) clamp((float) Math.ceil(w * 4), 0, 4);
            return s == 0 ? 0 : (pivot - 1) * 4 + s;
        }

        static float[][] squeeze(float[][] c, float y, float rim) {
            float[][] o = new float[c.length][];
            for (int i = 0; i < c.length; i++) {
                o[i] = c[i].clone();
                float m = Math.max(Math.abs(c[i][0]), Math.abs(c[i][2])), q = smooth((c[i][1] - y) / 1.6f);
                if (m > rim) { float s = lerp(rim / m, 1, q); o[i][0] *= s; o[i][2] *= s; }
            }
            return o;
        }

        /** Garde la partie sous (below) ou au-dessus de la hauteur y. */
        static float[][] clip(float[][] c, float y, boolean below) {
            List<float[]> o = new ArrayList<>();
            for (int i = 0; i < c.length; i++) {
                float[] a = c[i], b = c[(i + 1) % c.length];
                boolean ia = below ? a[1] >= y : a[1] <= y, ib = below ? b[1] >= y : b[1] <= y;
                if (ia) o.add(a);
                if (ia != ib) {
                    float t = (y - a[1]) / (b[1] - a[1]);
                    float[] m = new float[6];
                    for (int j = 0; j < 6; j++) m[j] = lerp(a[j], b[j], t);
                    o.add(m);
                }
            }
            return o.toArray(new float[0][]);
        }
    }
}
