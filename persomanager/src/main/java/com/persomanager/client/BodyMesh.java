package com.persomanager.client;

import java.util.Arrays;

/** Boîte de modèle découpée en grille et déplacée par {@link BodyShape}. Calcul pur, sans classe de Minecraft. */
final class BodyMesh {
    /** 8 nombres par sommet : position (pixels), texture, normale ; 4 sommets par face. */
    final float[] v;
    final int vertices;

    private BodyMesh(float[] v, int n) { this.v = v; this.vertices = n; }

    /** Demi-tailles et centres d'origine des membres (sans gonflement). */
    private static final float[][] HALF = {{0, 0, 0}, {4, 6, 2}, {2, 6, 2}, {2, 6, 2}, {2, 6, 2}, {2, 6, 2}};
    private static final float[][] CENTER = {{0, 0, 0}, {0, 6, 0}, {-1, 4, 0}, {1, 4, 0}, {0, 6, 0}, {0, 6, 0}};

    private static final float[][] CUT_X = {{-1, -0.75f, -0.5f, -0.25f, 0, 0.25f, 0.5f, 0.75f, 1}, {-1, -0.5f, 0, 0.5f, 1}};
    private static final float[][] CUT_Y = {{0, 1, 2, 3, 4, 5, 6, 7, 8.5f, 10, 11, 12}, {0, 2, 4, 6, 8.5f, 12}};
    private static final float[] LIMB_X = {-1, -0.5f, 0, 0.5f, 1}, FAR_X = {-1, 0, 1};
    private static final float[][] LIMB_Y = {{0, 1, 2, 3.2f, 4.5f, 5.8f, 7, 8.2f, 9.5f, 12}, {0, 2, 4.5f, 7, 9.5f, 12}};

    /**
     * @param quads   faces de la boîte : 4 sommets de 5 nombres (x, y, z, u, v)
     * @param normals normale de chaque face
     * @param loose   volume rapporté (col, jupe, ceinture) : suit la surface du membre au lieu d'en être une couche
     * @param far     découpe grossière, pour les joueurs éloignés
     */
    static BodyMesh build(float[][] quads, float[][] normals, int zone, BodyShape shape, boolean loose, boolean far) {
        float[] min = {1e9f, 1e9f, 1e9f}, max = {-1e9f, -1e9f, -1e9f};
        for (float[] q : quads) for (int i = 0; i < 4; i++) for (int a = 0; a < 3; a++) {
            min[a] = Math.min(min[a], q[i * 5 + a]); max[a] = Math.max(max[a], q[i * 5 + a]);
        }
        float[] c = CENTER[zone].clone(), h = HALF[zone].clone();
        // une boîte de la taille du membre, au gonflement près, est une couche : mêmes points relatifs que la peau
        boolean layer = !loose;
        for (int a = 0; a < 3 && layer; a++) {
            float hh = (max[a] - min[a]) / 2, d = hh - h[a];
            if (d < -0.6f || d > (a == 2 ? 2.2f : 1.4f) || Math.abs((max[a] + min[a]) / 2 - c[a]) > 1.2f) layer = false;
        }
        if (layer) for (int a = 0; a < 3; a++) { c[a] = (max[a] + min[a]) / 2; h[a] = (max[a] - min[a]) / 2; }

        boolean body = zone == BodyShape.BODY;
        int lod = far ? 1 : 0;
        float[] ys = (body ? CUT_Y : LIMB_Y)[lod], ny = new float[ys.length];
        for (int i = 0; i < ys.length; i++) ny[i] = ys[i] / 6 - 1;
        float[][] cuts = {body ? CUT_X[lod] : far ? FAR_X : LIMB_X, ny, body || far ? FAR_X : LIMB_X};

        float[] out = new float[1024];
        int n = 0;
        for (int f = 0; f < quads.length; f++) {
            float[] q = quads[f];
            float[] s = params(q, 0, 1, c, h, cuts, loose), t = params(q, 0, 3, c, h, cuts, loose);
            int w = s.length, l = t.length;
            float[][] p = new float[w * l][];
            float most = 0;
            for (int j = 0; j < l; j++) for (int i = 0; i < w; i++) {
                float[] g = p[j * w + i] = bilinear(q, s[i], t[j]);
                most = Math.max(most, move(g, c, h, zone, shape, layer));
            }
            if (most < 0.004f) { // face restée plate : inutile de la découper
                p = new float[][]{bilinear(q, 0, 0), bilinear(q, 1, 0), bilinear(q, 0, 1), bilinear(q, 1, 1)};
                w = l = 2;
            }
            float[][] nn = new float[p.length][];
            for (int j = 0; j < l; j++) for (int i = 0; i < w; i++) {
                float[] a = p[j * w + Math.max(0, i - 1)], b = p[j * w + Math.min(w - 1, i + 1)];
                float[] d = p[Math.max(0, j - 1) * w + i], e = p[Math.min(l - 1, j + 1) * w + i];
                nn[j * w + i] = most < 0.004f ? normals[f] : normal(a, b, d, e, normals[f]);
            }
            for (int j = 0; j + 1 < l; j++) for (int i = 0; i + 1 < w; i++)
                for (int k : new int[]{j * w + i, j * w + i + 1, (j + 1) * w + i + 1, (j + 1) * w + i}) {
                    if (n + 8 > out.length) out = Arrays.copyOf(out, out.length * 2);
                    System.arraycopy(p[k], 0, out, n, 5);
                    System.arraycopy(nn[k], 0, out, n + 5, 3);
                    n += 8;
                }
        }
        return new BodyMesh(Arrays.copyOf(out, n), n / 8);
    }

    /** Déplace le point, renvoie la distance parcourue. */
    private static float move(float[] g, float[] c, float[] h, int zone, BodyShape shape, boolean layer) {
        float nx = clamp((g[0] - c[0]) / h[0]), nz = clamp((g[2] - c[2]) / h[2]), y = ((g[1] - c[1]) / h[1] + 1) * 6;
        if (layer) y = Math.max(0, Math.min(12, y)); else if (zone != BodyShape.BODY) y = Math.min(12, y);
        y = Math.max(0, y);
        float[] d = new float[3];
        shape.displace(zone, nx, y, nz, d);
        g[0] += d[0]; g[1] += d[1]; g[2] += d[2];
        return Math.abs(d[0]) + Math.abs(d[1]) + Math.abs(d[2]);
    }

    private static float clamp(float v) { return Math.max(-1, Math.min(1, v)); }

    /** Points de découpe (0 à 1) de l'arête a-b : aux mêmes endroits du membre pour toutes les couches et toutes les faces. */
    private static float[] params(float[] q, int a, int b, float[] c, float[] h, float[][] cuts, boolean loose) {
        int axis = 0;
        float best = 0, len = 0;
        for (int i = 0; i < 3; i++) {
            float d = Math.abs(q[b * 5 + i] - q[a * 5 + i]);
            len += d * d;
            if (d > best) { best = d; axis = i; }
        }
        if (loose) {
            int k = Math.max(1, Math.round((float) Math.sqrt(len) / 1.1f));
            float[] r = new float[k + 1];
            for (int i = 0; i <= k; i++) r[i] = i / (float) k;
            return r;
        }
        float from = q[a * 5 + axis], d = q[b * 5 + axis] - from;
        float[] r = new float[cuts[axis].length + 2];
        int n = 0;
        r[n++] = 0; r[n++] = 1;
        if (best > 0) for (float k : cuts[axis]) {
            float t = (c[axis] + h[axis] * k - from) / d;
            if (t > 0.001f && t < 0.999f) r[n++] = t;
        }
        r = Arrays.copyOf(r, n);
        Arrays.sort(r);
        return r;
    }

    private static float[] bilinear(float[] q, float s, float t) {
        float[] r = new float[5];
        for (int i = 0; i < 5; i++)
            r[i] = (q[i] * (1 - s) + q[5 + i] * s) * (1 - t) + (q[15 + i] * (1 - s) + q[10 + i] * s) * t;
        return r;
    }

    private static float[] normal(float[] a, float[] b, float[] d, float[] e, float[] ref) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = e[0] - d[0], vy = e[1] - d[1], vz = e[2] - d[2];
        float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        if (l < 1e-6f) return ref;
        if (x * ref[0] + y * ref[1] + z * ref[2] < 0) l = -l;
        return new float[]{x / l, y / l, z / l};
    }
}
