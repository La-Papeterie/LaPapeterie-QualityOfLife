package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.persomanager.CharacterData;

/**
 * Agrandit un skin généré par {@link FaceBuilder} (64x64) en 256x256 et redessine la tête finement :
 * peau lissée, yeux en amande avec iris, sourcils en trait, nez, bouche avec lèvres, barbe et cheveux en mèches.
 * La position de chaque élément vient de la tête 64x64 ; {@link FaceBuilder#KIND} dit ce que contient chaque pixel.
 */
final class FaceHD {
    private FaceHD() {}

    static final int S = 4;
    private static NativeImage out;

    static NativeImage upscale(NativeImage src, CharacterData d, int tone) {
        out = new NativeImage(64 * S, 64 * S, true);
        for (int y = 0; y < 64 * S; y++) for (int x = 0; x < 64 * S; x++) out.setPixelRGBA(x, y, src.getPixelRGBA(x / S, y / S));
        int hair = d.hairColor < 0 ? 0x3B2A20 : d.hairColor;
        byte[] K = FaceBuilder.KIND;

        // 1. Peau : on garde la teinte de chaque face mais sans les pixels de traits, avec un grain léger.
        for (int y = 0; y < 16 * S; y++) for (int x = 0; x < 32 * S; x++) {
            int k = K[(y / S) * 64 + x / S];
            if (k != 1 && k != 2 && k != 3) continue;
            int faceK = faceShade(x / S, y / S);
            float n = 0.975f + 0.05f * noise(x * 0.35f, y * 0.35f);
            set(x, y, FaceBuilder.mul(tone, faceK / 1000f * n));
        }
        // Face avant : origine (8,8) en 64 -> (32,32) ; joues, ombre sous les yeux et du nez
        int fx = 8 * S, fy = 8 * S;
        float eyeCy = (3.5f + 0.25f * d.eyeY) * S, mouthCy = Math.min(7.6f, 5.5f + 0.5f * d.mouthY) * S;
        for (int y = 0; y < 8 * S; y++) for (int x = 0; x < 8 * S; x++) {
            float cx = x + 0.5f - 4 * S;
            float side = Math.abs(cx) / (4f * S);
            float k = 1f - 0.07f * side * side;                                  // bords plus sombres
            if (y > eyeCy + 2 && y < mouthCy - 2 && Math.abs(cx) < 1.6f && cx > 0) k -= 0.05f; // flanc du nez
            if (y > mouthCy + 3) k -= 0.04f * (y - mouthCy - 3) / (8f * S - mouthCy);      // sous la lèvre
            int c = get(fx + x, fy + y);
            float blush = d.female() ? 0.14f : 0.05f;
            float ch = Math.max(0, 1 - (sq(Math.abs(cx) - 2.6f * S) + sq(y - eyeCy - 1.6f * S)) / sq(1.4f * S));
            set(fx + x, fy + y, FaceBuilder.mix(FaceBuilder.mul(c, k), 0xD46A6A, blush * ch));
        }

        // 2. Barbe : poils fins sur la peau
        for (int y = 0; y < 16 * S; y++) for (int x = 0; x < 32 * S; x++) {
            if (K[(y / S) * 64 + x / S] != 3) continue;
            float dens = d.beard == 1 ? 0.35f : 0.85f;
            float h = hash(x, y);
            int c = get(x, y);
            set(x, y, h < dens ? FaceBuilder.mul(hair, 0.75f + 0.4f * hash(y, x)) : FaceBuilder.mix(c, hair, dens * 0.4f));
        }

        // 3. Traits du visage (jamais sur les cheveux)
        float half = 5.5f + 0.9f * d.eyeGap;                          // demi-écart entre les centres des yeux (px HD)
        float lex = 4 * S - half, rex = 4 * S + half;
        eye(fx, fy, lex, eyeCy, d, tone, -1); eye(fx, fy, rex, eyeCy, d, tone, 1);
        int bc = FaceBuilder.mul(hair, 0.8f);
        for (int i = 0; i < 2; i++) {
            float ex = i == 0 ? lex : rex, dir = i == 0 ? -1 : 1;
            float th = d.brows == 1 ? 1.6f : d.brows == 4 ? 2.0f : d.brows == 2 ? 1.1f : d.female() ? 0.75f : 1.05f;
            for (float t = -1; t <= 1; t += 0.02f) { // fond doux
                float bx = ex + t * 3.6f;
                float arch = d.brows == 2 ? 1.6f * (1 - t * t) : d.brows == 3 ? 0.15f : 0.7f * (1 - t * t);
                float by = eyeCy - 3.9f - arch + (t * dir > 0 ? 0.3f : 0) ;
                float w = th * (0.6f + 0.4f * (1 - Math.abs(t + dir * 0.3f)));
                disc(fx, fy, bx, by, Math.max(0.45f, w * 0.5f), bc, 0.45f);
            }
            for (int h = 0; h < 46; h++) { // poils : penchés vers l'extérieur, plus denses côté nez
                float t = -1 + 2 * hash(h, 31 + i), bx = ex + t * 3.6f;
                float arch = d.brows == 2 ? 1.6f * (1 - t * t) : d.brows == 3 ? 0.15f : 0.7f * (1 - t * t);
                float by = eyeCy - 3.9f - arch + (t * dir > 0 ? 0.3f : 0) + (hash(h, 7 + i) - 0.5f) * th;
                float ang = dir * (0.35f + 0.9f * (t * dir + 1) / 2) + (d.brows == 4 ? (hash(h, 3) - 0.5f) * 1.2f : 0), len = 1.1f + hash(h, 5) * 0.9f;
                int col = FaceBuilder.mul(hair, 0.55f + 0.45f * hash(h, 9 + i));
                for (float s = 0; s < len; s += 0.35f) plot(fx, fy, (int) (bx + Math.sin(ang) * s), (int) (by - Math.cos(ang) * s * 0.6f), col, 0.7f);
            }
        }
        // nez : narines
        float ny = mouthCy - 3.2f + (d.noseY - 3) * 0.6f;                 // position réglable
        // nez : 0 discret, 1 normal, 2 large, 3 retroussé, 4 aquilin, 5 fin
        float nw = d.nose == 0 || d.nose == 5 ? 0.8f : d.nose == 2 ? 1.6f : 1.2f, na = d.nose == 0 ? 0.3f : 0.45f;
        if (d.nose == 3) ny -= 0.6f;
        for (float t = ny - (d.nose == 3 ? 3 : d.nose >= 4 ? 7 : 5); t < ny - 1; t += 0.5f)         // arête, côté ombre
            plot(fx, fy, (int) (4 * S + nw * 0.6f), (int) t, FaceBuilder.mul(tone, d.nose == 4 ? 0.78f : 0.86f), d.nose == 4 ? 0.4f : 0.25f);
        if (d.nose == 4) disc(fx, fy, 4 * S + nw * 0.6f, ny - 3.5f, 0.7f, FaceBuilder.mul(tone, 0.8f), 0.35f); // bosse
        disc(fx, fy, 4 * S, ny + 0.3f, 0.8f + nw * 0.7f, FaceBuilder.mul(tone, 0.8f), 0.35f);
        disc(fx, fy, 4 * S - nw, ny, 0.5f, FaceBuilder.mul(tone, 0.62f), na);
        disc(fx, fy, 4 * S + nw, ny, 0.5f, FaceBuilder.mul(tone, 0.62f), na);
        mouth(fx, fy, mouthCy, d, tone);
        if (d.marks == 1) for (int i = 0; i < 18; i++) {
            float px = 2 + hash(i, 7) * 28, py = eyeCy + 2 + hash(7, i) * 6;
            disc(fx, fy, px, py, 0.4f, FaceBuilder.mul(tone, 0.78f), 0.35f);
        }
        if (d.marks == 2) disc(fx, fy, 6.5f * S, mouthCy, 0.8f, 0x3A2418, 1f);
        if (d.marks == 3) for (float t = 0; t < 1; t += 0.03f) { // cicatrice en travers du sourcil droit
            float px = rex - 1.5f + t * 4, py = eyeCy - 7 + t * 6;
            plot(fx, fy, (int) px, (int) py, FaceBuilder.mix(tone, 0xE8B0A8, 0.5f), 0.9f);
            plot(fx, fy, (int) px + 1, (int) py, FaceBuilder.mul(tone, 0.82f), 0.5f);
        }
        if (d.marks == 4) for (int sgn = -1; sgn <= 1; sgn += 2) { // fossettes
            float px = 4 * S + sgn * 6.2f;
            disc(fx, fy, px, mouthCy - 0.4f, 0.5f, FaceBuilder.mul(tone, 0.8f), 0.5f);
            plot(fx, fy, (int) px, (int) (mouthCy + 0.6f), FaceBuilder.mul(tone, 0.86f), 0.4f);
        }

        // 4. Cheveux : mèches, pointes irrégulières en bas de chaque zone
        for (int y = 0; y < 16 * S; y++) for (int x = 0; x < 64 * S; x++) {
            int ox = x / S, oy = y / S;
            if (K[oy * 64 + ox] != 4 || (out.getPixelRGBA(x, y) >>> 24) == 0) continue;
            boolean edge = oy % 8 != 7 && K[(oy + 1) * 64 + ox] != 4 || oy % 8 == 7 && oy >= 8;
            int sub = y % S;
            float len = hash(x, 3) * S;                                  // longueur de la pointe sur ce pixel
            if (edge && sub >= S - len * 0.8f) {
                if (ox >= 32) set(x, y, -1); else set(x, y, FaceBuilder.mul(tone, faceShade(ox, oy) / 1000f));
                continue;
            }
            boolean topFace = oy < 8;
            float a = topFace ? y : x;                                  // les mèches suivent la longueur
            float str = (float) Math.sin(a * 1.9f + hash((int) (topFace ? x : y) / 2, 11) * 6.3f);
            float fine = (float) Math.sin(a * 4.3f + hash((int) (topFace ? x : y), 17) * 6.3f);       // fibres
            float sheen = topFace ? 0 : 0.12f * (float) Math.max(0, Math.sin((y - S * 9.5f) * 0.55f)) * (0.5f + 0.5f * str); // reflet en bande
            float root = topFace ? 0.92f : 1f;                                                            // racines plus sombres sur le dessus
            float k = (0.84f + 0.1f * str + 0.05f * fine + 0.06f * hash(x, y) + sheen) * root * (oy >= 8 && ox % 32 >= 24 ? 0.88f : 1f);
            int base = get(x, y);
            set(x, y, FaceBuilder.mix(base, FaceBuilder.mul(hair, k), 0.75f));
        }
        NativeImage r = out;
        out = null;
        return r;
    }

    /** side = -1 œil gauche de l'image, 1 droit (pour les yeux tombants). */
    private static void eye(int fx, int fy, float cx, float cy, CharacterData d, int tone, int side) {
        int lid = FaceBuilder.mul(tone, 0.42f), sh = d.eyeShape;
        float k = 0.76f + 0.12f * d.eyeSize;                                // taille des yeux
        if (sh == 7) k *= 1.25f;                                              // manga : très grands
        float rx = k * (sh == 1 ? 2.5f : sh == 2 ? 3.3f : sh == 7 ? 2.7f : 3.1f), ry = k * (sh == 1 ? 2.1f : sh == 2 || sh == 8 ? 1.0f : sh == 7 ? 2.3f : 1.55f);
        for (int y = (int) (cy - 4); y <= cy + 4; y++) for (int x = (int) (cx - 5); x <= cx + 5; x++) {
            float ox = x + 0.5f - cx;
            float tilt = sh == 3 ? ox * side * 0.22f : sh == 6 ? -ox * side * 0.28f : sh == 8 ? 0.35f * ox * ox / k : 0f; // tombants, chat (coin relevé), plissés (arc rieur)
            float dx = (x + 0.5f - cx) / rx, dy = (y + 0.5f - cy - tilt) / ry;
            float e = dx * dx + dy * dy;
            if (e > 1.25f || e > 1f && dy > 0) continue;                 // trait de paupière seulement en haut
            int c;
            float ir = (float) Math.hypot(x + 0.5f - cx, y + 0.5f - cy);
            float irisR = (sh == 7 ? 1.9f : 1.55f) * k;
            if (e <= 1f) {
                float ang = (float) Math.atan2(y + 0.5f - cy, x + 0.5f - cx), fib = hash((int) ((ang + 3.2f) * 9), 21);
                if (ir < 0.6f * k) c = 0x0E0E10;
                else if (ir < irisR) {
                    float rr = ir / irisR;
                    c = FaceBuilder.mul(d.eyeColor, 0.8f + 0.4f * fib);                                         // fibres radiales
                    if (rr < 0.55f) c = FaceBuilder.mix(c, FaceBuilder.mul(d.eyeColor, 1.35f), 0.45f);      // collerette claire
                    if (rr > 0.8f) c = FaceBuilder.mix(c, 0x101010, (rr - 0.8f) * 3f);                      // anneau limbal
                    if (dy < -0.35f) c = FaceBuilder.mul(c, 0.8f);                                          // ombre de la paupière
                } else {
                    c = dy < -0.45f ? 0xD8D0CA : 0xF2EEEA;
                    if (Math.abs(dx) > 0.75f) c = FaceBuilder.mix(c, 0xE8C8C0, 0.4f);                        // coins rosés
                    if (dx * side < -0.85f) c = 0xD89A98;                                                    // caroncule
                }
                if (Math.hypot(x + 0.5f - (cx - 0.7f * k), y + 0.5f - (cy - 0.6f * k)) < 0.55f) c = 0xFFFFFF;   // reflets
                else if (Math.hypot(x + 0.5f - (cx + 0.6f * k), y + 0.5f - (cy + 0.5f * k)) < 0.35f) c = FaceBuilder.mix(c, 0xFFFFFF, 0.6f);
            } else c = FaceBuilder.mul(lid, dx * side > 0.3f ? 0.8f : 1f);                                    // ligne de cils plus marquée au coin externe
            if (sh == 5 && e <= 1f && dy < -0.05f) c = dy > -0.35f ? lid : FaceBuilder.mul(tone, 0.82f); // paupière mi-close
            plot(fx, fy, x, y, c, e > 1f ? 0.75f : 1f);
        }
        if (sh == 4) for (int i = -2; i <= 2; i++) {                        // grands cils
            plot(fx, fy, (int) (cx + i * 1.4f), (int) (cy - ry - 1.2f), lid, 1f);
            plot(fx, fy, (int) (cx + i * 1.4f + side * 0.6f), (int) (cy - ry - 2.0f), lid, 0.7f);
        }
        if (d.female()) for (int i = -2; i <= 2; i++) plot(fx, fy, (int) (cx + i * 1.6f), (int) (cy - 2.1f), lid, 0.8f);
    }

    private static void mouth(int fx, int fy, float cy, CharacterData d, int tone) {
        int lip = FaceBuilder.mix(FaceBuilder.mul(tone, 0.78f), 0xB0474A, 0.35f);
        int line = FaceBuilder.mul(tone, 0.45f);
        int m = d.mouth;
        float half = (m == 2 || m == 10 ? 5.5f : m == 4 ? 2.6f : m == 5 ? 4.0f : m == 9 ? 1.6f : 4.4f) * (0.8f + 0.1f * d.mouthSize), cx = 4 * S;
        if (m == 3) lip = 0xB0303A;
        if (m == 6) lip = FaceBuilder.mix(lip, 0xC85A6A, 0.4f);
        for (float t = -1; t <= 1; t += 0.02f) {
            float x = cx + t * half;
            float curve = m == 1 || m == 2 ? -1.3f * t * t : m == 10 ? -1.8f * t * t : m == 8 ? 1.2f * t * t : m == 7 ? -1.6f * Math.max(0, t) * t : 0.2f * t * t;
            float up = 0.9f * (1 - t * t * 0.6f), lo = 1.3f * (1 - t * t * 0.7f);
            if (m == 4) { up = 1.2f * (1 - t * t * 0.5f); lo = 1.5f * (1 - t * t * 0.6f); }
            if (m == 5) { up = 0.4f; lo = 0.55f * (1 - t * t * 0.5f); }
            if (m == 6) { up = 1.3f * (1 - t * t * 0.5f); lo = 1.9f * (1 - t * t * 0.6f); }
            if (m == 2) { lo = 2.2f * (1 - t * t); }
            if (m == 10) { lo = 2.8f * (1 - t * t); }
            if (m == 9) { up = 1.4f * (float) Math.sqrt(1 - t * t); lo = up; }
            for (float v = -up; v <= lo; v += 0.25f) {
                int c = v < -0.2f ? FaceBuilder.mul(lip, 0.88f) : v < 0.25f ? line : FaceBuilder.mul(lip, 1.08f);
                if ((m == 2 || m == 10) && v > 0.1f && v < lo - 0.5f) c = Math.abs(t) < 0.75f ? 0xF2EEE6 : 0x401818;
                if (m == 9 && Math.abs(v) < up - 0.5f && Math.abs(t) < 0.7f) c = 0x401818; // bouche en O
                plot(fx, fy, (int) x, (int) (cy + curve + v), c, 0.9f);
            }
        }
    }

    private static void disc(int fx, int fy, float cx, float cy, float r, int c, float a) {
        for (int y = (int) (cy - r - 1); y <= cy + r + 1; y++) for (int x = (int) (cx - r - 1); x <= cx + r + 1; x++) {
            float dd = (float) Math.hypot(x + 0.5f - cx, y + 0.5f - cy);
            if (dd <= r + 0.5f) plot(fx, fy, x, y, c, a * Math.min(1, r + 0.5f - dd + 0.3f));
        }
    }

    /** Dessine sur la face avant (32x32), sauf là où il y a des cheveux. */
    private static void plot(int fx, int fy, int x, int y, int c, float a) {
        if (x < 0 || y < 0 || x >= 8 * S || y >= 8 * S) return;
        if (FaceBuilder.KIND[(8 + y / S) * 64 + 8 + x / S] == 4) return;
        set(fx + x, fy + y, FaceBuilder.mix(get(fx + x, fy + y), c, Math.max(0, Math.min(1, a))));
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
