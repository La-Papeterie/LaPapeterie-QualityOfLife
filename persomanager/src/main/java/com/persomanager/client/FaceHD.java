package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.persomanager.CharacterData;

/**
 * Agrandit un skin généré par {@link FaceBuilder} (64x64) en 256x256 ou 512x512 et y dessine le visage : relief de la peau, oreilles,
 * yeux, sourcils, nez, bouche, barbe, puis les cheveux peints en mèches. {@link FaceBuilder#KIND} dit où sont les cheveux.
 * Chaque trait est une forme calculée en plusieurs points par pixel : bords nets, sans bavure, quelle que soit la finesse.
 * Repères de la face avant, à toutes les finesses : 32x32 unités, x vers la droite, y vers le bas, milieu du visage à x = 16.
 */
final class FaceHD {
    private FaceHD() {}

    /** Unités par pixel de skin, et pixels par unité (1 ou 2). */
    static final int S = 4;
    private static int Q = 1;
    private static NativeImage out;
    /** Couleur du point en cours, 0..255. */
    private static float r, g, b;
    /** Coin de la face en cours de dessin dans la texture. */
    private static int fx, fy;

    private interface Ink { void at(float x, float y); }

    static NativeImage upscale(NativeImage src, CharacterData d, int tone, int q) {
        Q = q;
        int P = S * q;
        out = new NativeImage(64 * P, 64 * P, true);
        for (int y = 0; y < 64 * P; y++) for (int x = 0; x < 64 * P; x++) out.setPixelRGBA(x, y, src.getPixelRGBA(x / P, y / P));
        int hair = d.hairColor < 0 ? 0x3B2A20 : d.hairColor;
        byte[] K = FaceBuilder.KIND;
        float eyeCy = (3.5f + 0.25f * d.eyeY) * S, mouthCy = Math.min(7.6f, 5.5f + 0.5f * d.mouthY) * S;
        float noseY = mouthCy - 3.2f + (d.noseY - 3) * 0.6f - (d.nose == 3 ? 0.7f : d.nose == 7 ? -0.9f : 0);

        // 1. Peau : teinte de chaque côté de la tête, grain très léger, ombre portée des cheveux
        for (int y = 0; y < 16 * P; y++) for (int x = 0; x < 32 * P; x++) {
            int ox = x / P, oy = y / P;
            if (K[oy * 64 + ox] == 4 || K[oy * 64 + ox] == 0) continue;
            float k = faceShade(ox, oy) / 1000f * (0.985f + 0.03f * noise(x * 0.35f / q, y * 0.35f / q));
            if (oy > 8 && K[(oy - 1) * 64 + ox] == 4) k *= 0.86f + 0.035f * (y % P / (float) q);
            if (oy >= 8 && (ox < 8 || ox >= 16)) k *= 1 - 0.10f * smooth(5.5f, 8f, y / (float) P - 8); // cou et mâchoire
            set(x, y, FaceBuilder.mul(tone, k));
        }
        fx = 8 * S; fy = 8 * S;
        skin(d, eyeCy, mouthCy, noseY);
        for (int side = 0; side < 2; side++) ear(d, side == 0, tone, eyeCy);
        fx = 8 * S; fy = 8 * S;

        // 2. Traits
        if (d.marks == 1) freckles(tone, eyeCy);
        if (d.age > 0) age(d, eyeCy, mouthCy, noseY);
        nose(d, tone, noseY, eyeCy);
        if (d.beard > 0) beard(d, tone, d.beardColor < 0 ? hair : d.beardColor, eyeCy, mouthCy, noseY);
        fx = 8 * S; fy = 8 * S;
        mouth(d, tone, mouthCy);
        float half = 5.5f + d.eyeGap;                                 // milieu d'un pixel : iris symétrique et net
        for (int side = -1; side <= 1; side += 2) {
            eye(d, tone, 4 * S + side * half, eyeCy, side);
            brow(d, hair, 4 * S + side * half, eyeCy, side);
        }
        marks(d, tone, 4 * S + half, eyeCy, mouthCy);
        jewel(d, 4 * S + half, eyeCy, mouthCy, noseY);

        // 4. Cheveux : mèches, pointes irrégulières en bas de chaque zone
        for (int y = 0; y < 16 * P; y++) for (int x = 0; x < 64 * P; x++) {
            int ox = x / P, oy = y / P;
            if (K[oy * 64 + ox] != 4 || (out.getPixelRGBA(x, y) >>> 24) == 0) continue;
            boolean edge = oy % 8 != 7 && K[(oy + 1) * 64 + ox] != 4 || oy % 8 == 7 && oy >= 8;
            int sub = y % P;
            float len = hash(x, 3) * P;                                  // longueur de la pointe sur ce pixel
            if (edge && sub >= P - len * 0.8f) {
                if (ox >= 32) set(x, y, -1); else set(x, y, FaceBuilder.mul(tone, 0.85f * faceShade(ox, oy) / 1000f)); // peau à l'ombre des pointes
                continue;
            }
            boolean topFace = oy < 8;
            float a = (topFace ? y : x) / (float) q, l = (topFace ? x : y) / (float) q;                                  // les mèches suivent la longueur
            float str = (float) Math.sin(a * 1.9f + 3.2f * noise(l * 0.22f, a * 0.3f));
            float fine = (float) Math.sin(a * 4.3f + 4f * noise(l * 0.3f + 17, a * 0.5f));       // fibres
            float sheen = topFace ? 0 : 0.12f * (float) Math.max(0, Math.sin((y / (float) q - S * 9.5f) * 0.55f)) * (0.5f + 0.5f * str); // reflet en bande
            float root = topFace ? 0.92f : 1f;                                                            // racines plus sombres sur le dessus
            float k = (0.84f + 0.1f * str + 0.05f * fine + 0.06f * hash(x, y) + sheen) * root * (oy >= 8 && ox % 32 >= 24 ? 0.88f : 1f);
            int base = get(x, y);
            set(x, y, FaceBuilder.mix(base, FaceBuilder.mul(hair, k), 0.75f));
        }
        NativeImage r = out;
        out = null;
        return r;
    }

    // ------------------------------------------------------------------ Peau

    /** Relief du visage : front et pommettes éclairés, orbites, tempes, mâchoire et dessous de lèvre dans l'ombre, joues rosées. */
    private static void skin(CharacterData d, float eyeCy, float mouthCy, float noseY) {
        float half = 5.5f + d.eyeGap;
        boolean f = d.female();
        for (int y = 0; y < 32 * Q; y++) for (int x = 0; x < 32 * Q; x++) {
            if (hair(x, y)) continue;
            float px = (x + 0.5f) / Q, py = (y + 0.5f) / Q, X = Math.abs(px - 16);
            float k = 1 - 0.09f * sq(X / 16);
            k += 0.045f * blob(X, py - eyeCy + 9.5f, 9, 4.5f);                                 // front
            k += (f ? 0.05f : 0.06f) * blob(X - half - 1.5f, py - eyeCy - 4.4f, 3.6f, 1.8f);          // pommettes
            k -= 0.10f * blob(X - half + 3.2f, py - eyeCy + 1.4f, 2.4f, 2.8f);                 // creux de l'œil, côté nez
            k -= 0.05f * blob(X - half, py - eyeCy - 3.2f, 3.4f, 1.2f);                        // cernes
            k -= (f ? 0.05f : 0.10f) * smooth(9, 16, X) * smooth(eyeCy + 5, 31, py);             // mâchoire
            k -= 0.12f * blob(X, py - mouthCy - 2.9f, 3.2f, 1.0f);                             // sous la lèvre
            k += 0.05f * blob(X, py - mouthCy - 5f, 3.2f, 1.6f);                               // menton
            k -= 0.06f * smooth(29.5f, 32, py);
            load(x, y);
            shade(k);
            if (d.marks == 7 && 0.7f * noise(px * 0.23f + 3, py * 0.23f + 9) + 0.3f * noise(px * 0.6f + 31, py * 0.6f + 5) + 0.32f * blob(X - half, py - eyeCy, 5, 4.5f) + 0.3f * blob(X, py - mouthCy, 7, 4) > 0.74f) over(0xF3D9C8, 0.72f);
            if (d.marks == 9) over(0x5A3A5A, 0.42f * blob(X - half + 0.6f, py - eyeCy - 2.9f, 3.9f, 2.1f));
            float cheek = blob(X - half - 1, py - eyeCy - 5.6f, 3.8f, 3f);
            if (d.makeup == 4 || d.makeup == 5) over(FaceBuilder.mix(d.makeupColor, 0xE0505E, 0.5f), 0.42f * blob(X - half - 1.5f, py - eyeCy - 5.2f, 4.6f, 3.2f));
            over(0xD8605C, (f ? 0.20f : 0.09f) * cheek + 0.07f * blob(X, py - noseY + 0.6f, 2, 1.6f));
            store(x, y);
        }
    }

    /** Oreille au milieu du côté de la tête, cachée par les cheveux qui passent devant. */
    private static void ear(CharacterData d, boolean right, int tone, float eyeCy) {
        fx = right ? 0 : 16 * S;
        float cy = Math.min(eyeCy + 1.8f, 20);
        ink(8, (int) cy - 6, 24, (int) cy + 7, (x, y) -> {
            float u = (right ? 32 - x : x) - 16.5f, v = y - cy;                                 // u vers l'arrière de la tête
            float w = 2.7f + 0.35f * Math.max(-1, -v / 4), e = (float) Math.sqrt(sq(u - 0.12f * -v) / sq(w) + sq(v / 4.6f));
            if (e > 1.28f) return;
            if (e > 1) { if (u > -1) shade(0.86f); return; }                                    // ombre derrière
            r = tone >> 16 & 255; g = tone >> 8 & 255; b = tone & 255;
            over(0xD8605C, 0.10f);
            shade(e > 0.68f ? 1.0f : e > 0.46f ? 0.72f : 0.86f);
            if (e < 0.75f && u < -0.6f && v < 1.6f) shade(1.12f);                               // devant du pavillon
            if (sq(u + 0.7f) + sq(v - 0.5f) < 0.8f) shade(0.62f);                              // conduit
            if (v > 3) shade(1.04f);
        });
        if (d.jewel != 1 && d.jewel != 2 && d.jewel != 7) return;
        ink(8, (int) cy, 24, (int) cy + 12, (x, y) -> {
            float u = (right ? 32 - x : x) - 16.2f, v = y - cy - 4.2f;
            if (d.jewel == 2) { float e = (float) Math.hypot(u, v - 2.2f); if (e < 2.5f && e > 1.5f) metal(d, u, v - 2.2f); }
            else if (Math.abs(u) < 0.8f && Math.abs(v) < 0.8f) metal(d, u, v);
        });
    }

    private static void freckles(int tone, float eyeCy) {
        int c = FaceBuilder.mix(FaceBuilder.mul(tone, 0.62f), 0x9A4A20, 0.35f);
        for (int i = 0; i < 26; i++) {
            float px = 16 + (hash(i, 7) * 0.7f + hash(i, 19) * 0.7f - 0.7f) * 17, py = eyeCy + 3.2f + hash(7, i) * 4.4f - 0.08f * Math.abs(px - 16);
            float size = 0.42f + 0.22f * hash(i, 23), a = 0.22f + 0.28f * hash(i, 3);
            ink((int) px - 1, (int) py - 1, (int) px + 3, (int) py + 3, (x, y) -> { if (sq(x - px) + sq(y - py) < sq(size)) over(c, a); });
        }
    }

    private static void marks(CharacterData d, int tone, float eyeX, float eyeCy, float mouthCy) {
        if (d.marks == 2 || d.marks == 6) { // grain de beauté : près de la bouche ou sous l'œil
            float mx = d.marks == 2 ? 22.5f : Math.min(29.5f, eyeX + 2), my = (float) Math.floor(d.marks == 2 ? mouthCy - 2 : eyeCy + 4) + 0.5f;
            ink((int) mx - 2, (int) my - 2, (int) mx + 3, (int) my + 3, (x, y) -> { float e = sq(x - mx) + sq(y - my); if (e < 0.52f) over(FaceBuilder.mul(tone, 0.28f), 0.88f); });
        }
        if (d.marks == 3) // cicatrice : du sourcil à la pommette, trait clair bordé d'ombre
            ink((int) eyeX - 3, (int) eyeCy - 8, (int) eyeX + 6, (int) eyeCy + 8, (x, y) -> {
                float v = y - eyeCy, u = x - eyeX - 1.2f - 0.22f * v;
                if (v < -7 || v > 6.5f || v > -2.6f && v < 1.9f) return;                             // l'œil reste entier
                float w = 0.62f * (1 - sq((v + 0.25f) / 7.4f));
                if (Math.abs(u) < w) over(FaceBuilder.mix(tone, 0xF4C8BE, 0.6f), 0.9f);
                else if (u > 0 && u < w + 0.7f) shade(0.74f);
            });
        if (d.marks == 5) // cicatrice en travers de la joue
            ink(2, (int) eyeCy + 2, 13, 32, (x, y) -> {
                float u = x - 7.2f, v = y - eyeCy - 7 + 0.8f * u, n = 0.55f * (1 - sq(u / 4.4f));
                if (Math.abs(u) > 4.4f) return;
                if (Math.abs(v) < n + 0.1f) over(FaceBuilder.mix(tone, 0xF4C8BE, 0.6f), 0.9f);
                else if (v > 0 && v < n + 0.9f) shade(0.74f);
                else if (Math.abs(v) < 1.5f && Math.abs(Math.abs(u) - 1.6f) < 0.35f) shade(0.80f);         // points de suture
            });
        if (d.marks == 8) // pansement sur la joue
            ink(1, (int) eyeCy + 1, 14, 32, (x, y) -> {
                float u = (x - 7.5f) * 0.94f - (y - eyeCy - 6) * 0.34f, v = (x - 7.5f) * 0.34f + (y - eyeCy - 6) * 0.94f;
                if (Math.abs(u) > 4.1f || Math.abs(v) > 1.55f || Math.abs(u) > 3.6f && Math.abs(v) > 1.1f) {
                    if (Math.abs(u) < 4.3f && v > 0 && v < 2.2f) shade(0.82f);
                    return;
                }
                over(0xE2B48C, 1);
                if (Math.abs(u) < 1.4f) over(0xF3DCC0, 0.9f); else if (Math.floorMod((int) Math.floor(u * 1.3f + 20), 2) == 0 && Math.abs(v) < 0.6f) shade(0.86f);
                if (v > 1) shade(0.9f);
            });
        if (d.marks == 4) { // fossettes
            float half = mouthHalf(d) + 1.7f;
            ink(3, (int) mouthCy - 5, 29, (int) mouthCy + 4, (x, y) -> {
                float u = Math.abs(x - 16) - half, v = y - mouthCy + 0.9f, arc = u - 0.7f + 0.13f * v * v;
                if (Math.abs(v) < 2.2f && Math.abs(arc) < 0.5f) shade(0.70f);
                else if (Math.abs(v) < 2 && arc >= 0.5f && arc < 1.4f) shade(1.06f);
            });
        }
    }

    /** Rides : sillons du nez à la bouche, puis front, coins des yeux et poches. */
    private static void age(CharacterData d, float eyeCy, float mouthCy, float noseY) {
        float k = d.age / 3f, half = 5.5f + d.eyeGap, mh = mouthHalf(d) + 1.3f, nw = NOSES[d.nose][0] + 0.9f;
        ink(0, 0, 32, 32, (x, y) -> {
            float X = Math.abs(x - 16), v = (y - noseY + 1) / Math.max(2, mouthCy - noseY + 0.5f);
            if (v > 0 && v < 1) {
                float u = X - nw - (mh - nw) * (float) Math.pow(v, 0.8f);
                if (Math.abs(u) < 0.5f) shade(1 - (0.12f + 0.20f * k) * (float) Math.sin(Math.PI * (0.15f + 0.8f * v)));
                else if (u >= 0.5f && u < 1.4f) shade(1 + 0.05f * k);
            }
            if (d.age < 2) return;
            float line = y - eyeCy + 8.4f + 0.35f * (float) Math.sin(x * 0.7f), n = (float) Math.floor(line / -2.3f + 0.5f);
            if (n >= 0 && n < d.age && X < 9 - n && Math.abs(line + n * 2.3f) < 0.42f) shade(1 - 0.20f * k * (1 - sq(X / 9.5f)));
            float u = X - half - 4.1f, w = y - eyeCy;
            if (u > 0 && u < 2.4f) for (int i = -1; i <= 1; i++) if (Math.abs(w - 0.3f - i * (0.9f + 0.45f * u)) < 0.33f) shade(1 - 0.26f * k);
            float bag = w - 3.6f + 0.10f * sq(X - half);
            if (Math.abs(X - half) < 3 && Math.abs(bag) < 0.42f) shade(1 - 0.24f * k);
            if (d.age == 3) shade(1 - 0.10f * blob(X - 11.5f, y - mouthCy + 2.5f, 2.6f, 4));                  // joues creusées
        });
    }

    /** Bijoux du visage ; ceux des oreilles sont dessinés avec elles. */
    private static void jewel(CharacterData d, float eyeX, float eyeCy, float mouthCy, float noseY) {
        float nw = NOSES[d.nose][0];
        if (d.jewel == 3) ink(12, (int) noseY - 2, 20, (int) noseY + 5, (x, y) -> { // anneau dans la cloison
            float e = (float) Math.hypot(x - 16, y - noseY - 1.0f);
            if (e < 1.75f && e > 0.95f && y > noseY + 0.6f) metal(d, x - 16, y - noseY - 1);
        });
        if (d.jewel == 4 || d.jewel == 7) stud(d, 16.2f + nw + 0.1f, noseY - 0.4f);
        if (d.jewel == 5) { stud(d, eyeX + 3.6f, eyeCy - 6.7f); stud(d, eyeX + 4.2f, eyeCy - 3.7f); }
        if (d.jewel == 6) stud(d, 16.5f, mouthCy + 3);
    }

    /** Petite bille d'un pixel, calée sur la grille pour rester nette. */
    private static void stud(CharacterData d, float cx, float cy) {
        float x0 = (float) Math.floor(Math.min(31, cx)) + 0.5f, y0 = (float) Math.floor(Math.min(31, cy)) + 0.5f;
        ink((int) x0 - 2, (int) y0 - 2, (int) x0 + 3, (int) y0 + 3, (x, y) -> {
            if (Math.abs(x - x0) < 0.5f && Math.abs(y - y0) < 0.5f) metal(d, -0.4f, -0.4f);
            else if (Math.abs(x - x0) < 0.5f && y > y0 && y < y0 + 1.5f) shade(0.76f);
        });
    }

    private static void metal(CharacterData d, float u, float v) {
        over(d.jewelColor, 1);
        if (u + v < -0.6f) over(0xFFFFFF, 0.45f); else if (u + v > 1) shade(0.68f);
    }

    // ------------------------------------------------------------------ Yeux et sourcils

    /** Par forme d'œil : demi-largeur, ouverture vers le haut, vers le bas, coin externe relevé, rayon de l'iris, épaisseur de la paupière. */
    private static final float[][] EYES = {
            {3.7f, 2.1f, 1.45f, 0.3f, 1.75f, 0.9f},    // amande
            {3.3f, 2.7f, 2.0f, 0.1f, 1.95f, 0.9f},     // rondes
            {4.0f, 1.2f, 0.95f, 0.35f, 1.7f, 0.9f},    // fines
            {3.7f, 1.9f, 1.5f, -0.9f, 1.75f, 0.9f},    // tombantes
            {3.7f, 2.2f, 1.45f, 0.4f, 1.75f, 1.15f},   // grands cils
            {3.7f, 0.45f, 1.5f, 0.1f, 1.75f, 1.0f},    // mi-closes
            {4.1f, 1.8f, 1.25f, 1.25f, 1.75f, 1.15f},  // de chat
            {3.9f, 3.3f, 2.5f, 0.2f, 2.6f, 1.2f},      // manga
            {3.9f, 1.9f, -0.35f, 0.0f, 1.75f, 1.0f},    // rieurs
            {3.9f, 1.5f, 1.2f, 0.6f, 1.75f, 0.95f},    // sans pli
            {3.6f, 1.7f, 1.4f, 0.0f, 1.7f, 0.9f},      // enfoncés
            {4.1f, 1.25f, 1.45f, 0.7f, 1.6f, 1.3f}};   // perçants

    /** side = -1 œil gauche de l'image, 1 œil droit. */
    private static void eye(CharacterData d, int tone, float cx, float cy, int side) {
        int sh = d.eyeShape;
        float[] e = EYES[sh];
        float k = 0.76f + 0.12f * d.eyeSize, W = e[0] * k, up = e[1] * k, lo = e[2] * k, tilt = e[3] * k, iris = e[4] * (0.5f + 0.5f * k), lw = e[5] + (d.makeup == 3 || d.makeup >= 5 ? 0.3f : 0);
        float base = sh == 8 ? 0.7f : 0;
        boolean f = d.female();
        int lash = FaceBuilder.mix(FaceBuilder.mul(tone, 0.22f), 0x14100E, 0.55f), white = FaceBuilder.mix(0xF1EDE8, tone, 0.10f), eye = side > 0 && d.eyeColor2 >= 0 ? d.eyeColor2 : d.eyeColor;
        int mk = d.makeup, mc = mk == 6 ? FaceBuilder.mix(d.makeupColor, 0x120C14, 0.7f) : mk == 2 ? FaceBuilder.mix(d.makeupColor, 0x1C1618, 0.45f) : d.makeupColor;
        boolean liner = mk == 3 || mk == 5 || mk == 6;
        float fard = mk == 1 ? 1.9f : mk == 2 || mk == 5 ? 2.7f : mk == 6 ? 3.3f : 0, strong = mk == 1 ? 0.5f : mk == 6 ? 0.9f : 0.72f;
        float pupil = iris * (sh == 7 ? 0.40f : 0.36f);
        ink((int) (cx - W - 3), (int) (cy - up - 5), (int) (cx + W + 4), (int) (cy + 5), (x, y) -> {
            float u = (x - cx) * side, v = y - cy - base, t = u / W, a = Math.abs(t);
            float corner = -tilt * t, q = Math.max(0, 1 - a * a);
            float top = corner - up * (float) Math.pow(q, t < 0 ? 0.75f : 0.6f), bot = corner + lo * q;
            if (a <= 1 && v > top && v < bot) {
                float ir = (float) Math.hypot(u, v + base * 0.6f);
                if (ir < iris) {
                    float rr = ir / iris;
                    r = eye >> 16 & 255; g = eye >> 8 & 255; b = eye & 255;
                    shade(0.88f + 0.42f * smooth(-iris, iris, v));                         // lumière en bas de l'iris
                    over(0x0A0A0E, 0.62f * smooth(0.62f, 1, rr));                          // bord foncé
                    if (Math.max(Math.abs(u), Math.abs(v + base) * 0.8f) < pupil + 0.02f) over(0x08080A, 1);
                } else {
                    r = white >> 16 & 255; g = white >> 8 & 255; b = white & 255;
                    over(0xC98A80, 0.45f * smooth(0.66f, 1, a) + (t < -0.8f ? 0.3f : 0));  // coins rosés
                }
                over(lash, 0.42f * (1 - smooth(0, 1.1f, v - top)));                        // ombre de la paupière
                float hx = x - cx + iris * 0.43f + 0.02f, hy = v + iris * 0.43f;                // reflet, du même côté dans les deux yeux
                if (Math.abs(hx) < 0.5f * (sh == 7 ? 1.6f : 1) && Math.abs(hy) < 0.5f * (sh == 7 ? 1.6f : 1)) over(0xFFFFFF, 0.95f);
                if (sh == 7 && sq(x - cx - 1.3f) + sq(v - 1.2f) < 0.4f) over(0xFFFFFF, 0.7f);
                return;
            }
            float w = lw * (0.55f + 0.45f * smooth(-1, 0.4f, t)) * (f ? 1.12f : 1);              // plus épaisse vers l'extérieur
            if (a <= 1.04f && v <= top + (a > 1 ? 0.4f : 0) && v > top - w) { over(lash, 0.94f); return; }
            // coin externe : cils ou trait d'eye-liner
            float wing = sh == 4 ? 2.3f : sh == 6 ? 2.0f : sh == 7 ? 1.4f : f ? 1.3f : 0;
            if (liner) wing = Math.max(wing, 2.4f);
            if (wing > 0 && t > 0.72f && u < W + wing) {
                float line = corner - (u - W * 0.72f) * (sh == 4 ? 0.95f : 0.7f) - 0.15f;
                if (v > line - 0.75f && v < line + 0.35f && v < corner + 0.2f) { over(lash, 0.9f); return; }
            }
            if (sh == 4 && a < 0.9f && v < top - w && v > top - w - 1.35f * smooth(-1.1f, 0.7f, t) && Math.floorMod((int) Math.floor(u - 0.45f * v + 20), 2) == 0) { over(lash, 0.85f); return; }
            if (fard > 0) { // fard : de la paupière vers le sourcil, et sous l'œil pour les plus marqués
                float over = top - v, o = Math.max(0, a - 0.85f) / 0.35f;
                if (over > 0 && over < w + fard && a < 1.2f) over(mc, strong * (1 - smooth(0.35f, 1, over / (w + fard))) * (1 - Math.min(1, o)));
                if ((mk == 2 || mk == 6) && a < 1.05f && v >= bot && v < bot + 1.5f) over(mc, strong * 0.75f * (1 - (v - bot) / 1.5f));
            }
            // pli de la paupière, puis dessous de l'œil
            float fold = top - w - (sh == 5 ? 0.1f : 0.9f);
            if (sh == 5 && a < 1 && v < top && v > corner - 2.1f * k * (float) Math.pow(q, 0.6f)) { shade(0.86f); return; }
            if (sh != 9 && a < 1 && v < fold && v > fold - (sh == 10 ? 1.5f : 0.75f)) shade(sh == 2 ? 0.86f : sh == 10 ? 0.70f : 0.76f);
            if (a < 1 && v >= bot && v < bot + 0.7f) { shade(0.78f); if (f || sh == 4) over(lash, 0.22f * smooth(0, 0.8f, t)); }
            if (sh == 8 && a < 0.9f && v > bot + 1.3f && v < bot + 2) shade(0.86f);        // pommette remontée
        });
    }

    private static void brow(CharacterData d, int hair, float cx, float cy, int side) {
        int st = d.brows;
        float k = 0.76f + 0.12f * d.eyeSize, up = Math.max(1.6f, EYES[d.eyeShape][1]) * k;
        // fins, épais, arqués, droits, broussailleux
        float th = new float[]{1.2f, 2.1f, 1.5f, 1.5f, 2.4f, 1.9f, 1.8f, 1.8f}[st] * (d.female() ? 0.86f : 1), arch = new float[]{0.6f, 0.6f, 1.7f, 0f, 0.5f, 0.3f, 0.3f, 0.6f}[st];
        float y0 = cy - up - 3.0f + (st == 3 ? -0.2f : 0), in = st == 5 ? -4.2f : -3.6f, end = st == 4 ? 4.3f : st == 6 ? 1.8f : 4.7f;
        int c = FaceBuilder.mul(hair, lum(hair) > 120 ? 0.62f : 0.78f);
        ink((int) (cx - 7), (int) (y0 - 5), (int) (cx + 7), (int) (y0 + 5), (x, y) -> {
            float u = (x - cx) * side, t = (u - in) / (end - in);
            if (t < -0.08f || t > 1 || st == 7 && t > 0.62f && t < 0.74f) return;
            float mid = y0 - arch * (t < 0.62f ? smooth(0, 0.62f, t) : 1 - 0.85f * smooth(0.62f, 1, t)) + (st == 3 ? 0 : 0.8f * sq(Math.max(0, t - 0.62f) / 0.38f)) + (st == 5 ? 1.5f - 2.2f * Math.min(t, 0.75f) : 0);
            float w = th * (t < 0.55f ? 0.85f + 0.15f * smooth(0, 0.4f, t) : 1 - 0.72f * smooth(0.55f, 1, t));
            float h = hash((int) Math.floor((x + (y - mid) * side * 0.5f + 40) * Q), 31 + st), edge = (st == 4 ? 0.9f : 0.35f) * (h - 0.5f);
            float v = Math.abs(y - mid + (st == 4 ? (h - 0.5f) * 0.5f : 0)) - w / 2 - edge;
            if (v > 0) return;
            int col = FaceBuilder.mul(c, 0.82f + 0.36f * h);
            over(col, (t < 0.12f ? 0.55f : 0.94f));
        });
    }

    // ------------------------------------------------------------------ Nez et bouche

    /** Discret, normal, large, retroussé, aquilin, fin : demi-largeur, force de l'arête, narines, longueur de l'arête. */
    private static final float[][] NOSES = {{1.5f, 0.35f, 0.45f, 3f}, {1.95f, 0.7f, 0.8f, 5f}, {2.9f, 0.75f, 0.9f, 4.5f}, {1.8f, 0.6f, 1f, 3f}, {2.0f, 1.25f, 0.75f, 9f}, {1.25f, 1.0f, 0.7f, 8f},
            {2.3f, 0.45f, 0.6f, 3f}, {1.75f, 0.9f, 0.8f, 8.5f}, {2.1f, 1.05f, 0.75f, 8f}}; // rond, long, cassé

    private static void nose(CharacterData d, int tone, float ny, float eyeCy) {
        float[] n = NOSES[d.nose];
        float w = n[0], s = n[1], len = Math.min(n[3], ny - eyeCy + 1.5f);
        ink(10, (int) (ny - len - 2), 22, (int) ny + 4, (x, y) -> {
            float v = y - ny, u = x - 16 - (d.nose == 8 ? 1.1f * blob(0, v + len * 0.55f, 1, 3) : 0), a = Math.abs(u);
            // arête : reflet au milieu, ombre de chaque côté (plus forte à droite, la lumière vient de la gauche)
            if (v < -0.8f && v > -len - 1) {
                float p = smooth(-len - 1, -len + 1.5f, v), br = 0.75f + 0.25f * w * smooth(-len, 0, v);
                if (d.nose == 4 || d.nose == 8) br += 0.55f * blob(0, v + len * 0.55f, 1, 1.7f);               // bosse
                if (a < br) shade(1 + 0.07f * s * p);
                else if (a < br + 1.05f) shade(1 - (u > 0 ? 0.17f : 0.09f) * s * p);
            }
            if (sq(u + 0.2f) + sq(v + 1.3f) < sq((d.nose == 6 ? 0.75f : 0.55f) * w)) shade(d.nose == 3 || d.nose == 6 ? 1.12f : 1.08f);   // bout du nez
            // ailes, narines et ombre dessous
            float wing = (float) Math.hypot((a - w + 0.55f) / 0.9f, (v + 0.25f) / 1.15f);
            if (wing > 0.85f && wing < 1.55f && a > w - 0.5f && v < 0.9f) shade(1 - 0.24f * n[2]);
            float hole = (float) Math.hypot((a - w * 0.52f) / (0.42f * w + 0.12f), (v - 0.35f) / (d.nose == 3 ? 0.75f : 0.55f));
            if (hole < 1) over(FaceBuilder.mul(tone, 0.34f), 0.82f * n[2]);
            else if (v > 0.1f && v < 1.15f && a < w + 0.1f) shade(1 - 0.20f * Math.max(0.55f, n[2]));
        });
    }

    private static float mouthHalf(CharacterData d) {
        float h = switch (d.mouth) { case 2 -> 5.4f; case 10 -> 5.9f; case 4 -> 2.9f; case 5 -> 4.3f; case 9 -> 2.0f; case 6 -> 4.7f; case 11 -> 3.6f; case 12 -> 5.4f; case 13 -> 4.6f; default -> 4.5f; };
        return h * (0.8f + 0.1f * d.mouthSize);
    }

    private static void mouth(CharacterData d, int tone, float cy) {
        int m = d.mouth;
        boolean open = m == 2 || m == 10 || m == 12 || m == 13, red = m == 3 || d.lipColor >= 0;
        float half = mouthHalf(d), f = d.female() ? 1.12f : 0.92f;
        // lèvre du haut, lèvre du bas, coins (négatif : relevés), ouverture
        float up = (m == 4 ? 1.35f : m == 11 ? 1.7f : m == 5 ? 0.55f : m == 6 ? 1.6f : m == 9 ? 0.8f : open ? 0.85f : 1.05f) * f;
        float lo = (m == 4 ? 1.75f : m == 11 ? 2.0f : m == 5 ? 0.7f : m == 6 ? 2.1f : m == 9 ? 0.9f : open ? 1.0f : 1.45f) * f;
        float gap = m == 2 ? 1.7f : m == 10 ? 2.6f : m == 12 ? 2.1f : m == 13 ? 1.7f : 0;
        int lip = d.lipColor >= 0 ? d.lipColor : red ? 0xB3202E : FaceBuilder.mix(FaceBuilder.mul(tone, 0.86f), lum(tone) > 120 ? 0xB5484A : 0x8E3638, d.female() ? 0.5f : 0.34f);
        if (m == 6 && !red) lip = FaceBuilder.mix(lip, 0xC24A58, 0.35f);
        int col = lip, dark = FaceBuilder.mix(FaceBuilder.mul(lip, 0.36f), 0x1A0A0A, 0.35f);
        ink((int) (16 - half - 3), (int) cy - 5, (int) (16 + half + 4), (int) cy + 7, (x, y) -> {
            float t = (x - 16) / half, a = Math.abs(t), v = y - cy;
            if (m == 9) { // en O
                float e = (float) Math.hypot(x - 16, v * 0.88f) / half;
                if (e < 0.62f) over(0x2A0E10, 1);
                else if (e < 1.08f) { over(col, 0.95f); shade(v < 0 ? 0.86f : 1.08f); }
                else if (e < 1.4f && v > 0) shade(0.86f);
                return;
            }
            float c = switch (m) { case 1 -> 0.55f - 1.7f * a * a; case 2, 12, 13 -> 0.2f - 1.5f * a * a; case 10 -> 0.2f - 2.1f * a * a; case 8 -> -0.5f + 1.8f * a * a;
                case 7 -> 0.35f - (t > 0 ? 2.3f : 0.2f) * a * a; case 4, 11 -> 0; default -> 0.2f * (1 - a) - 0.25f * a * a; };
            if (a > 1) { // commissures
                float cr = (Math.abs(x - 16) - half);
                if (cr < 0.9f && Math.abs(v - c) < 0.75f) shade(0.72f);
                return;
            }
            v -= c;
            if (m == 13 && v > 0.5f && v < 4.1f && sq((x - 16.4f) / 2.0f) + sq(Math.max(0, v - 2.3f) / 1.8f) < 1) { // langue
                over(0xD8606C, 1); shade(1 + 0.08f * blob(x - 15.6f, v - 2, 1.2f, 1.5f) - (Math.abs(x - 16.4f) < 0.3f && v < 3 ? 0.18f : 0));
                return;
            }
            float bow = 1 - (m == 11 ? 0.55f : 0.34f) * (float) Math.exp(-sq(t / 0.16f)), q = 1 - a * a;                       // arc de Cupidon
            float hu = up * (float) Math.pow(q, 0.7f) * bow + 0.12f, g0 = gap * (float) Math.pow(q, 0.8f), hl = lo * (float) Math.pow(q, 0.65f) + 0.1f;
            if (v < -hu) return;
            if (v < -0.32f) { over(col, 0.94f); shade(0.80f + (red ? 0.06f : 0)); return; }                 // lèvre du haut, dans l'ombre
            if (g0 > 0.5f && v < g0) { // dents, puis fond de la bouche
                if (v < 0) over(dark, 0.95f);
                else if (a < 0.84f && v < g0 - (m == 10 ? 0.45f : 0.2f)) { over(0xF0EAE0, 1); shade(1 - 0.30f * smooth(0.35f, 0.9f, a) - 0.12f * (1 - smooth(0, 0.7f, v)));
                    if (m == 12 && Math.abs(x - 16) < 0.32f) shade(0.35f); }
                else over(0x3A1214, 1);
                return;
            }
            float w = v - Math.max(0, g0);
            if (w < 0.34f && gap == 0) { over(dark, 0.86f - 0.2f * a); return; }                            // ligne des lèvres
            if (w < hl) { over(col, 0.94f); shade(1.02f + 0.16f * blob(x - 15.6f, w - hl * 0.45f, half * 0.45f, 0.6f * lo)); if (red) over(0xFFFFFF, 0.10f * blob(x - 15, w - hl * 0.4f, 1.4f, 0.5f)); return; }
            if (w < hl + 0.8f && a < 0.7f) shade(0.84f);
        });
    }

    // ------------------------------------------------------------------ Barbe

    /** Naissante, moustache, barbe, bouc, collier : poils peignés vers le bas, contour irrégulier. */
    private static void beard(CharacterData d, int tone, int hair, float eyeCy, float mouthCy, float noseY) {
        int st = d.beard;
        boolean must = st != 5 && st != 7 && st != 8, full = st == 1 || st == 3 || st == 9;
        float half = mouthHalf(d);
        fx = 8 * S;
        ink(0, 0, 32, 32, (x, y) -> {
            float X = Math.abs(x - 16), in = -9;                                               // in : distance vers l'intérieur de la barbe
            if (must) { // moustache : de sous le nez aux coins de la bouche
                float t = X / (half + (st == 2 ? 1.9f : st == 6 ? 3.6f : 1.2f)), curl = st == 6 ? 5.2f * smooth(0.6f, 1, t) : 0;
                float top = noseY + 0.8f + 1.5f * t * t - curl, bot = mouthCy + 0.15f - 0.3f * (1 - t) + 1.5f * t * t - curl;
                if (t < 1) in = Math.max(in, Math.min(Math.min(y - top, bot - y), (1 - t) * 4));
            }
            if (st == 4) in = Math.max(in, Math.min(half + 1.2f - X, Math.min(y - mouthCy + 1, 2 + X)));   // bouc : autour de la bouche et menton
            if (st == 8) in = Math.max(in, Math.min(3.0f - 0.25f * (y - mouthCy - 2.4f) - X, y - mouthCy - 2.3f));
            if (st == 7) in = Math.max(in, Math.min(X - 13.2f + 0.1f * Math.abs(y - eyeCy - 6), Math.min(y - eyeCy, mouthCy + 1 - y)));
            if (full) in = Math.max(in, y - (mouthCy - 2.2f - 0.055f * sq(Math.max(0, X - half)) - 1.6f * smooth(half, half + 2, X) + 2.0f * blob(X - half - 2.5f, 0, 2, 1)));
            if (st == 5) in = Math.max(in, y - Math.min(29.6f, 29.6f - 0.10f * sq(Math.max(0, X - 8)) - 2.4f * smooth(13, 16, X) * smooth(13, 16, X)));
            hairs(x, y, in, st, tone, hair);
        });
        if (st == 2 || st == 4 || st == 6 || st == 8) return;
        for (int s = 0; s < 2; s++) { // côtés : mâchoire et favoris
            boolean right = s == 0;
            fx = right ? 0 : 16 * S;
            ink(0, 0, 32, 32, (x, y) -> {
                float back = right ? 32 - x : x;                                                  // distance depuis le visage
                float jaw = st == 5 ? 21.5f + 0.25f * back : mouthCy - 2.2f - 0.055f * sq(16 - half) - 1.6f + 0.30f * back;
                float in = st == 7 ? Math.min(Math.min(y - eyeCy + 1, mouthCy + 1.5f - y), 11 - back) : Math.min(y - jaw, (15 - back) * 0.8f);
                in = Math.max(in, Math.min(Math.min(back - 6.2f, 12.5f - back), y - eyeCy + 4));                // favori, jusqu'aux cheveux
                hairs(x + (right ? 0 : 64), y, in, st, tone, hair);
            });
        }
        fx = 16 * S; fy = 0; // sous le menton
        if (st != 1 && st != 7) ink(0, 0, 32, 32, (x, y) -> { hairs(x, y * 0.7f, 5, st, tone, hair); shade(0.8f); });
        fy = 8 * S;
    }

    private static void hairs(float x, float y, float in, int st, int tone, int hair) {
        if (in < -1) return;
        int ix = (int) Math.floor(x * Q);
        float h = hash(ix, 41 + (int) Math.floor((y + 3 * hash(ix, 5)) / 3)), edge = in + (h - 0.6f) * 1.3f;
        if (edge < 0) return;
        if (st == 1) { over(FaceBuilder.mul(hair, 0.8f), 0.40f * smooth(-0.5f, 2.2f, in) * (0.62f + 0.6f * h)); return; } // naissante : ombre et petits poils
        if (st == 9) { over(FaceBuilder.mul(hair, 0.7f + 0.45f * h), (0.52f + 0.3f * h) * smooth(-0.4f, 2.2f, in)); return; } // courte : la peau se devine
        float strand = 0.74f + 0.34f * h + 0.10f * (float) Math.sin(x * 2.1f + y * 0.35f);
        over(FaceBuilder.mul(hair, strand), 0.72f + 0.26f * smooth(0, 1.4f, edge));
    }

    // ------------------------------------------------------------------ Pinceau

    /** Dessine une forme sur la face en cours, sans toucher aux cheveux. Bornes en unités, fin exclue. */
    private static void ink(int x0, int y0, int x1, int y1, Ink shape) {
        int n = Q == 1 ? 3 : 2; // points par côté de pixel
        for (int y = Math.max(0, y0 * Q); y < Math.min(32, y1) * Q; y++) for (int x = Math.max(0, x0 * Q); x < Math.min(32, x1) * Q; x++) {
            if (hair(x, y)) continue;
            load(x, y);
            float r0 = r, g0 = g, b0 = b, sr = 0, sg = 0, sb = 0;
            for (int i = 0; i < n * n; i++) {
                r = r0; g = g0; b = b0;
                shape.at((x + (i % n + 0.5f) / n) / Q, (y + (i / n + 0.5f) / n) / Q);
                sr += r; sg += g; sb += b;
            }
            r = sr / (n * n); g = sg / (n * n); b = sb / (n * n);
            store(x, y);
        }
    }

    private static boolean hair(int x, int y) { return FaceBuilder.KIND[(fy * Q + y) / (S * Q) * 64 + (fx * Q + x) / (S * Q)] == 4; }

    private static void load(int x, int y) { int c = get(fx * Q + x, fy * Q + y); r = c >> 16 & 255; g = c >> 8 & 255; b = c & 255; }

    private static void store(int x, int y) { set(fx * Q + x, fy * Q + y, byteOf(r) << 16 | byteOf(g) << 8 | byteOf(b)); }

    private static int byteOf(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    private static void over(int c, float a) {
        r += ((c >> 16 & 255) - r) * a; g += ((c >> 8 & 255) - g) * a; b += ((c & 255) - b) * a;
    }

    /** Assombrit ou éclaircit sans changer de teinte : une peau très claire ne vire pas au vert en saturant. */
    private static void shade(float k) {
        if (k > 1) k = Math.max(1, Math.min(k, 252 / Math.max(1, Math.max(r, Math.max(g, b)))));
        r *= k; g *= k; b *= k;
    }

    private static float lum(int c) { return 0.299f * (c >> 16 & 255) + 0.587f * (c >> 8 & 255) + 0.114f * (c & 255); }

    /** Tache douce : 1 au centre, 0 au bord de l'ellipse. */
    private static float blob(float x, float y, float rx, float ry) {
        float e = 1 - sq(x / rx) - sq(y / ry);
        return e <= 0 ? 0 : e * e;
    }

    private static float smooth(float from, float to, float v) {
        float t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    /** Éclairage de chaque face de la tête 64x64 (comme FaceBuilder.face), x1000. */
    private static int faceShade(int x, int y) {
        if (y < 8) return x >= 16 ? 780 : 1040;
        return x < 8 || x >= 16 && x < 24 ? 900 : x >= 24 ? 840 : 1000;
    }

    private static float noise(float x, float y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), e = hash(ix + 1, iy + 1);
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + e) * fx * fy;
    }

    static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    private static float sq(float v) { return v * v; }

    private static int get(int x, int y) {
        int c = out.getPixelRGBA(x, y);
        return ((c & 255) << 16) | (c & 0xFF00) | ((c >> 16) & 255);
    }

    /** rgb = -1 : transparent. */
    private static void set(int x, int y, int rgb) {
        out.setPixelRGBA(x, y, rgb == -1 ? 0 : 0xFF000000 | ((rgb & 255) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 255));
    }
}
