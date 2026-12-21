package com.persomanager.client;

/**
 * Jupes, robes et bas de manteau : le tissu suit les jambes au lieu de rester droit. Devant, il suit la jambe la plus avancée ;
 * derrière, la plus reculée ; assis, les deux cuisses. Calcul pur, sans classe de Minecraft.
 */
final class Skirt {
    private Skirt() {}

    /** Hauteur (depuis le haut du tronc) à partir de laquelle un volume tombe sur les jambes. */
    static final float FROM = 13;
    private static final float HIP = 1.9f, FOLD = 1.2f;

    /**
     * @param legs jambe droite puis gauche dans le repère du tronc : 12 nombres par jambe, lignes d'une matrice 3x4
     * @param bend angle avant-arrière de chaque jambe par rapport au tronc (négatif = vers l'avant)
     * @return position et normale de chaque sommet (6 nombres), ou null si les jambes sont droites
     */
    static float[] follow(BodyMesh m, float[][] legs, float[] bend) {
        boolean still = true;
        for (int s = 0; s < 2; s++) {
            float[] rest = {1, 0, 0, s == 0 ? -HIP : HIP, 0, 1, 0, 12, 0, 0, 1, 0};
            for (int i = 0; i < 12; i++) if (Math.abs(legs[s][i] - rest[i]) > 0.01f) still = false;
        }
        if (still) return null;
        int front = bend[0] < bend[1] ? 0 : 1;
        float apart = ramp(Math.abs(bend[0] - bend[1]), 0.1f, 0.5f);
        float zmin = 0, zmax = 0, top = 99;
        for (int i = 0; i < m.vertices; i++) { zmin = Math.min(zmin, m.v[i * 8 + 2]); zmax = Math.max(zmax, m.v[i * 8 + 2]); top = Math.min(top, m.v[i * 8 + 1]); }
        float hz = Math.min(-zmin, zmax);
        float[] out = new float[m.vertices * 6], r = new float[3], l = new float[3], f = new float[3], g = new float[3];
        for (int i = 0; i < m.vertices; i++) {
            float x = m.v[i * 8], y = m.v[i * 8 + 1], z = m.v[i * 8 + 2], w = ramp(y, top, top + FOLD);
            // jambes ensemble : chaque côté suit la sienne
            at(legs[0], x + HIP, y - 12, z, r);
            at(legs[1], x - HIP, y - 12, z, l);
            float side = ramp(x, -4, 4);
            // jambes écartées : le tissu fait le tour de la cuisse avant (0 à 0,4), passe dessous, puis de la cuisse arrière (0,6 à 1)
            float depth = ramp(z, -hz, hz), over = z - Math.max(-hz, Math.min(hz, z)), k = ramp(depth, 0.4f, 0.6f);
            at(legs[front], x + (front == 0 ? HIP : -HIP), y - 12, -hz + 2 * hz * ramp(depth, 0, 0.4f) + Math.min(0, over), f);
            at(legs[1 - front], x + (front == 0 ? -HIP : HIP), y - 12, -hz + 2 * hz * ramp(depth, 0.6f, 1) + Math.max(0, over), g);
            float[] p = {x, y, z};
            for (int a = 0; a < 3; a++) {
                float near = r[a] + (l[a] - r[a]) * side, wide = f[a] + (g[a] - f[a]) * k;
                out[i * 6 + a] = p[a] + (near + (wide - near) * apart - p[a]) * w;
            }
        }
        for (int q = 0; q < m.vertices; q += 4) BodyMesh.refold(m.v, out, q);
        return out;
    }

    private static float ramp(float v, float a, float b) { return Math.max(0, Math.min(1, (v - a) / (b - a))); }

    private static void at(float[] m, float x, float y, float z, float[] out) {
        for (int a = 0; a < 3; a++) out[a] = m[a * 4] * x + m[a * 4 + 1] * y + m[a * 4 + 2] * z + m[a * 4 + 3];
    }
}
