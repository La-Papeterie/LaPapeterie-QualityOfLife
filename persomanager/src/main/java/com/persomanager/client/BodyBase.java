package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.ArrayList;
import java.util.List;

/**
 * Remplace le corps du skin (tronc, bras, jambes) par un corps "nu" de la couleur de peau du visage,
 * avec ou sans sous-vêtements. La tête (visage, cheveux, couche chapeau) est conservée.
 * Les couches extérieures (veste, manches, pantalon) sont effacées : ce sont les vêtements du mod qui habillent.
 */
final class BodyBase {
    private BodyBase() {}

    private static final int FALLBACK = 0xE0AC8A; // RGB
    static final int DEFAULT_UW = 0x2E3440;
    /** Couleur des sous-vêtements pour le prochain apply (thread de rendu uniquement). */
    static int UNDERWEAR = DEFAULT_UW, BRA = DEFAULT_UW;

    /** @param tone couleur de peau imposée (RGB), ou -1 pour la prendre sur le visage du skin. */
    static void apply(NativeImage img, boolean underwear, boolean female, boolean slim, int tone) {
        int s = img.getWidth() / 64; // skins HD : facteur d'échelle
        if (tone < 0) tone = skinTone(img, s);
        int aw = slim ? 3 : 4;

        // Les zones des bras sont vidées d'abord (passage large -> fin)
        img.fillRect(40 * s, 16 * s, 16 * s, 16 * s, 0);
        img.fillRect(32 * s, 48 * s, 16 * s, 16 * s, 0);
        // Couches de base : corps, bras droit, jambe droite, jambe gauche, bras gauche
        int[][] cubes = {{16, 16, 8, 12, 4}, {40, 16, aw, 12, 4}, {0, 16, 4, 12, 4}, {16, 48, 4, 12, 4}, {32, 48, aw, 12, 4}};
        for (int[] c : cubes) paintCube(img, s, c[0], c[1], c[2], c[3], c[4], 0, c[3], tone, true, true);

        // Couches extérieures effacées
        int[][] overlays = {{16, 32, 24, 16}, {40, 32, 16, 16}, {0, 32, 16, 16}, {0, 48, 16, 16}, {48, 48, 16, 16}};
        for (int[] o : overlays) img.fillRect(o[0] * s, o[1] * s, o[2] * s, o[3] * s, 0);

        if (underwear) {
            paintCube(img, s, 16, 16, 8, 12, 4, 10, 12, UNDERWEAR, false, true);   // bas du tronc
            paintCube(img, s, 0, 16, 4, 12, 4, 0, 2, UNDERWEAR, true, false);      // haut des cuisses
            paintCube(img, s, 16, 48, 4, 12, 4, 0, 2, UNDERWEAR, true, false);
            if (female) bra(img, s);
        }
    }

    /** Soutien-gorge : bonnets (rangées 1 à 3 de la face avant, alignées sur le relief de la poitrine), bretelles et bande dans le dos. */
    private static void bra(NativeImage img, int s) {
        int c = BRA;
        // face avant : x 20..27, y 20..31 ; bonnets sur les rangées 3 à 6, là où se pose le volume de la poitrine (UV 18,21)
        for (int y = 3; y <= 6; y++) for (int x = 0; x < 8; x++) {
            if (y == 3 && (x == 0 || x == 3 || x == 4 || x == 7)) continue;  // décolleté + haut des bonnets arrondi
            if (y == 6 && (x == 0 || x == 7)) continue;
            fill(img, s, 20 + x, 20 + y, 1, 1, c, y == 6 ? 0.84f : y == 3 ? 1.06f : 1f);
        }
        fill(img, s, 21, 20, 1, 3, c, 1.05f); fill(img, s, 26, 20, 1, 3, c, 1.05f); // bretelles avant
        fill(img, s, 23, 25, 2, 1, 0xD8B4A0, 1f);                                 // petit noeud
        fill(img, s, 16, 24, 4, 2, c, 0.88f); fill(img, s, 28, 24, 4, 2, c, 0.88f);   // côtés
        fill(img, s, 32, 24, 8, 2, c, 0.92f);                                       // dos
        fill(img, s, 33, 20, 1, 4, c, 0.92f); fill(img, s, 38, 20, 1, 4, c, 0.92f);
        fill(img, s, 21, 16, 1, 4, c, 1.04f); fill(img, s, 26, 16, 1, 4, c, 1.04f); // dessus des épaules
    }

    /** Couleur de peau = médiane des pixels "chair" du visage, sinon une teinte par défaut. */
    static int skinTone(NativeImage img, int s) {
        List<Integer> px = new ArrayList<>();
        for (int y = 8 * s; y < 16 * s; y++) for (int x = 0; x < 32 * s; x++) {
            int c = img.getPixelRGBA(x, y);
            if ((c >>> 24) < 200) continue;
            int r = c & 255, g = (c >> 8) & 255, b = (c >> 16) & 255;
            if (SkinTinter.isSkin(r / 255f, g / 255f, b / 255f)) px.add((r << 16) | (g << 8) | b);
        }
        if (px.isEmpty()) return FALLBACK;
        px.sort((a, b) -> Integer.compare(lum(a), lum(b)));
        return px.get(px.size() / 2);
    }

    private static int lum(int rgb) { return ((rgb >> 16) & 255) * 3 + ((rgb >> 8) & 255) * 6 + (rgb & 255); }

    /**
     * Peint les rangées [rowFrom, rowTo) des 4 faces latérales d'un cube (disposition UV "box" de Minecraft),
     * plus ses faces haut/bas si demandé. Légère ombre sur les côtés et le dos.
     */
    static void paintCube(NativeImage img, int s, int u, int v, int w, int h, int d, int rowFrom, int rowTo, int rgb,
                          boolean top, boolean bottom) {
        int[] faceX = {u, u + d, u + d + w, u + 2 * d + w};
        int[] faceW = {d, w, d, w};
        float[] shade = {0.88f, 1f, 0.88f, 0.94f};
        for (int f = 0; f < 4; f++)
            fill(img, s, faceX[f], v + d + rowFrom, faceW[f], rowTo - rowFrom, rgb, shade[f]);
        if (top) fill(img, s, u + d, v, w, d, rgb, 1.04f);
        if (bottom) fill(img, s, u + d + w, v, w, d, rgb, 0.8f);
    }

    static void fill(NativeImage img, int s, int x, int y, int w, int h, int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * k));
        int b = Math.min(255, Math.round((rgb & 255) * k));
        int abgr = 0xFF000000 | (b << 16) | (g << 8) | r;
        for (int yy = y * s; yy < (y + h) * s; yy++)
            for (int xx = x * s; xx < (x + w) * s; xx++)
                if (xx < img.getWidth() && yy < img.getHeight()) img.setPixelRGBA(xx, yy, abgr);
    }
}
