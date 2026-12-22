package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.persomanager.CharacterData;

import java.util.Random;

/**
 * Dessine une tête entièrement personnalisée (visage + coiffure) sur une texture 64x64 vierge.
 * Faces de la tête (disposition skin) : droite x0-7, avant x8-15, gauche x16-23, arrière x24-31 (y8-15),
 * dessus x8-15 / dessous x16-23 (y0-7). La couche « chapeau » (+32 en x) donne du volume aux cheveux.
 */
final class FaceBuilder {
    private FaceBuilder() {}

    static final String[] HAIR_NAMES = {"Chauve", "Court", "Rasé", "Frange", "Mi-long", "Long", "Bouclé", "Chignon", "Crête", "Queue de cheval", "Dégradé", "Tresses", "Plaqué", "Frange côté", "Carré", "Afro", "Ondulé", "Couettes", "Undercut", "Mulet", "Pixie", "Demi-queue", "Locks", "Très long"};
    static final String[] BROW_NAMES = {"Fins", "Épais", "Arqués", "Droits", "Broussailleux"};
    static final String[] MOUTH_NAMES = {"Neutre", "Sourire", "Large", "Rouge à lèvres", "Moue", "Fine", "Pulpeuse", "En coin", "Triste", "En O", "Grand sourire"};
    static final String[] EYE_NAMES = {"Amande", "Rondes", "Fines", "Tombantes", "Grands cils", "Mi-closes", "De chat", "Manga", "Rieurs"};
    static final String[] NOSE_NAMES = {"Discret", "Normal", "Large", "Retroussé", "Aquilin", "Fin"};
    static final String[] BEARD_NAMES = {"Aucune", "Naissante", "Moustache", "Barbe", "Bouc", "Collier"};
    static final String[] MARK_NAMES = {"Aucun", "Taches de rousseur", "Grain de beauté", "Cicatrice", "Fossettes"};

    private static NativeImage img;
    private static Random rnd;
    private static int hair;
    /** Ce que contient chaque pixel de la tête (64x16) : 0 rien, 1 peau, 2 trait du visage, 3 barbe, 4 cheveux. Relu par {@link FaceHD}. */
    static final byte[] KIND = new byte[64 * 16];
    private static byte kind;

    static void paint(NativeImage target, CharacterData d, int tone) {
        img = target;
        rnd = new Random(d.looksKey().hashCode());
        hair = d.hairColor < 0 ? 0x3B2A20 : d.hairColor;
        java.util.Arrays.fill(KIND, (byte) 0);
        kind = 1;

        // Peau de la tête
        face(0, 8, 8, 8, tone, 0.9f);     // droite
        face(8, 8, 8, 8, tone, 1f);       // avant
        face(16, 8, 8, 8, tone, 0.9f);    // gauche
        face(24, 8, 8, 8, tone, 0.84f);   // arrière
        face(8, 0, 8, 8, tone, 1.04f);    // dessus
        face(16, 0, 8, 8, tone, 0.78f);   // dessous
        img.fillRect(32, 0, 32, 16, 0);   // couche chapeau vide
        kind = 2;

        int er = Math.min(5, 3 + (int) (d.eyeY * 0.25f + 0.5f)); // rangée des yeux (3..5) ; position fine en HD
        int mr = Math.max(er + 1, Math.min(7, (int) Math.floor(5 + 0.5f * d.mouthY))); // bouche (redessinée en HD par FaceHD)
        // Joues et nez (ombres légères)
        front(3, er + 1, mul(tone, 0.9f)); front(4, er + 1, mul(tone, 0.86f));
        if (d.female()) { front(1, er + 1, mix(tone, 0xE88A8A, 0.18f)); front(6, er + 1, mix(tone, 0xE88A8A, 0.18f)); }

        // Yeux
        int lw = d.eyeGap <= 3 ? 1 : 0, li = lw + 1, ri = 7 - li, rw = 7 - lw;
        front(lw, er, 0xF4F4F4); front(li, er, d.eyeColor);
        front(ri, er, d.eyeColor); front(rw, er, 0xF4F4F4);
        if (d.female()) { front(lw, er - 1, mul(tone, 0.55f)); front(rw, er - 1, mul(tone, 0.55f)); } // cils

        // Sourcils
        int bc = mul(hair, 0.8f);
        switch (d.brows) {
            case 1, 4 -> { for (int x : new int[]{lw, li, ri, rw}) front(x, er - 1, bc); front(Math.max(0, lw - 1), er - 1, bc); front(Math.min(7, rw + 1), er - 1, bc); }
            case 2 -> { front(li, er - 1, bc); front(ri, er - 1, bc); front(lw, er - 2, bc); front(rw, er - 2, bc); }
            default -> { front(li, er - 1, bc); front(ri, er - 1, bc); if (!d.female()) { front(lw, er - 1, bc); front(rw, er - 1, bc); } }
        }

        // Bouche
        int lip = mix(mul(tone, 0.72f), 0xB0474A, 0.35f);
        switch (d.mouth) {
            case 1 -> { front(3, mr, lip); front(4, mr, lip); front(2, mr - 1, lip); front(5, mr - 1, lip); }
            case 2 -> { for (int x = 2; x <= 5; x++) front(x, mr, x == 2 || x == 5 ? lip : 0xF0E8E0); }
            case 3 -> { front(3, mr, 0xB0303A); front(4, mr, 0xB0303A); front(2, mr, 0xC85060); front(5, mr, 0xC85060); }
            default -> { front(3, mr, lip); front(4, mr, lip); }
        }

        // Signes
        if (d.marks == 1) for (int[] p : new int[][]{{1, er + 1}, {2, er + 2}, {5, er + 1}, {6, er + 2}, {3, er + 2}})
            if (p[1] < 8) front(p[0], p[1], mul(tone, 0.8f));
        if (d.marks == 2) front(6, Math.min(7, mr), 0x3A2418);

        // Barbe
        kind = 3;
        if (d.beard == 1) {
            for (int y = mr - 1; y < 8; y++) for (int x = 0; x < 8; x++)
                if (!(y == mr && x >= 3 && x <= 4) && (y > mr - 1 || (x >= 2 && x <= 5))) front(x, y, mix(tone, hair, 0.32f));
            for (int y = 5; y < 8; y++) for (int i = 0; i < 4; i++) { side(true, 7 - i, y, mix(tone, hair, 0.28f)); side(false, i, y, mix(tone, hair, 0.28f)); }
        } else if (d.beard == 4) { // bouc : moustache et menton
            for (int x = 2; x <= 5; x++) front(x, mr - 1, hairPx());
            for (int y = mr + 1; y < 8; y++) for (int x = 2; x <= 5; x++) front(x, y, hairPx());
        } else if (d.beard == 5) { // collier : le long de la mâchoire, sans moustache
            for (int y = mr + 1; y < 8; y++) for (int x = 0; x < 8; x++) if (y == 7 || x <= 1 || x >= 6) front(x, y, hairPx());
            for (int y = 5; y < 8; y++) for (int i = 0; i < 3; i++) { side(true, 7 - i, y, hairPx()); side(false, i, y, hairPx()); }
            for (int y = 4; y < 8; y++) for (int x = 0; x < 8; x++) set(16 + x, y, mul(hairPx(), 0.8f));
        } else if (d.beard >= 2) {
            for (int x = 2; x <= 5; x++) front(x, mr - 1, hairPx());
            if (d.beard == 3) {
                for (int y = mr; y < 8; y++) for (int x = 0; x < 8; x++)
                    if (!(y == mr && x >= 3 && x <= 4)) front(x, y, hairPx());
                for (int y = 4; y < 8; y++) for (int i = 0; i < 4; i++) { side(true, 7 - i, y, hairPx()); side(false, i, y, hairPx()); }
                for (int y = 4; y < 8; y++) for (int x = 0; x < 8; x++) set(16 + x, y, mul(hairPx(), 0.8f)); // sous le menton
            }
        }

        kind = 4;
        hairStyle(d.hairStyle);
    }

    // ------------------------------------------------------------------ Coiffures

    private static void hairStyle(int st) {
        if (st == 0) return;
        if (st == 10) { hairStyle(1); for (int y = 1; y < 4; y++) for (int i = 0; i < 8; i++) { side(true, i, y, mixPx(0.45f)); side(false, i, y, mixPx(0.45f)); } return; } // dégradé : côtés courts
        if (st == 18) { hairStyle(10); return; }                     // undercut : comme le dégradé
        boolean bob = st == 14, mullet = st == 19; // dégagés dessous ou sur les côtés : sans la couche chapeau
        if (st >= 9) st = switch (st) { case 11, 13, 16, 21, 22, 23 -> 5; case 9, 17 -> 7; case 14, 19 -> 4; case 15 -> 6; default -> 1; };
        if (st == 8) { // crête
            for (int y = 0; y < 8; y++) { top(3, y); top(4, y); hat(8 + 3, y, hairPx()); hat(8 + 4, y, hairPx()); }
            front(3, 0, hairPx()); front(4, 0, hairPx());
            for (int y = 0; y < 6; y++) { set(24 + 3, 8 + y, hairPx()); set(24 + 4, 8 + y, hairPx()); }
            // côtés rasés
            for (int y = 0; y < 4; y++) for (int i = 0; i < 8; i++) {
                side(true, i, y, mixPx(0.4f)); side(false, i, y, mixPx(0.4f));
            }
            return;
        }
        boolean buzz = st == 2;
        int frontRows = st == 3 ? 3 : 1, sideRows = switch (st) { case 3 -> 4; case 4 -> 6; case 5 -> 8; case 6 -> 4; default -> 3; };
        int backRows = switch (st) { case 2 -> 4; case 4, 5 -> 8; case 6, 7 -> 6; case 3 -> 6; default -> 5; };

        if (bob) { sideRows = 5; backRows = 5; }
        if (mullet) sideRows = 3;

        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) set(8 + x, y, buzz ? mixPx(0.55f) : mul(hairPx(), 1.06f));
        for (int y = 0; y < frontRows; y++) for (int x = 0; x < 8; x++) {
            if (st == 3 && y == 2 && (x % 3 == 1)) continue;          // frange effilée
            front(x, y, buzz ? mixPx(0.55f) : hairPx());
        }
        if (st == 1 || st == 2) { front(0, 1, buzz ? mixPx(0.55f) : hairPx()); front(7, 1, buzz ? mixPx(0.55f) : hairPx()); }
        if (st == 4 || st == 5) {                                       // mèches qui encadrent le visage
            int to = st == 5 ? 8 : 4;
            for (int y = 1; y < to; y++) { front(0, y, hairPx()); front(7, y, hairPx()); }
            front(1, 1, hairPx()); front(6, 1, hairPx());
        }
        for (int y = 0; y < sideRows; y++) for (int i = 0; i < 8; i++) {
            // la rangée la plus basse dégage la tempe côté visage
            if (y == sideRows - 1 && sideRows <= 4 && i <= 1) continue;
            side(true, 7 - i, y, buzz ? mixPx(0.55f) : mul(hairPx(), 0.92f));
            side(false, i, y, buzz ? mixPx(0.55f) : mul(hairPx(), 0.92f));
        }
        for (int y = 0; y < backRows; y++) for (int x = 0; x < 8; x++) set(24 + x, 8 + y, buzz ? mixPx(0.55f) : mul(hairPx(), 0.86f));

        // Volume sur la couche chapeau
        if (!bob && !mullet) switch (st) {
            case 4 -> { for (int y = 2; y < 7; y++) for (int i = 0; i < 8; i++) if (i < 6) { hat(i, 8 + y, mul(hairPx(), 0.9f)); hat(16 + 7 - i, 8 + y, mul(hairPx(), 0.9f)); }
                        for (int y = 3; y < 8; y++) for (int x = 0; x < 8; x++) hat(24 + x, 8 + y, mul(hairPx(), 0.84f)); }
            case 5 -> { for (int y = 1; y < 8; y++) for (int i = 0; i < 7; i++) { hat(i, 8 + y, mul(hairPx(), 0.9f)); hat(16 + 7 - i, 8 + y, mul(hairPx(), 0.9f)); }
                        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) hat(24 + x, 8 + y, mul(hairPx(), 0.84f)); }
            case 6 -> { // bouclé : grosse masse
                for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) hat(8 + x, y, curl(x, y, 1.08f));
                for (int x = 0; x < 8; x++) hat(8 + x, 8, curl(x, 0, 1f));
                for (int y = 0; y < 5; y++) for (int i = 0; i < 8; i++) { hat(i, 8 + y, curl(i, y, 0.92f)); hat(16 + i, 8 + y, curl(i, y, 0.92f)); }
                for (int y = 0; y < 7; y++) for (int x = 0; x < 8; x++) hat(24 + x, 8 + y, curl(x, y, 0.86f));
            }
            case 7 -> { // chignon dans le dos et sur le dessus
                for (int y = 1; y < 5; y++) for (int x = 2; x < 6; x++) hat(24 + x, 8 + y, mul(hairPx(), 0.9f));
                for (int y = 0; y < 3; y++) for (int x = 2; x < 6; x++) hat(8 + x, y, mul(hairPx(), 1.04f));
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ Outils

    private static int hairPx() {
        float k = 0.9f + rnd.nextFloat() * 0.16f;
        return mul(hair, k);
    }

    private static int curl(int x, int y, float k) { return mul(hair, k * (((x + y) % 2 == 0) ? 1.06f : 0.88f) * (0.95f + rnd.nextFloat() * 0.08f)); }

    /** Cheveux rasés : mélange peau/cheveux. */
    private static int mixPx(float t) { return mix(skinAt(), hair, t); }

    private static int skinAt() {
        int c = img.getPixelRGBA(12, 12); // joue
        return ((c & 255) << 16) | (((c >> 8) & 255) << 8) | ((c >> 16) & 255);
    }

    private static void face(int x, int y, int w, int h, int rgb, float k) {
        for (int yy = 0; yy < h; yy++) for (int xx = 0; xx < w; xx++) {
            float v = k * (0.98f + rnd.nextFloat() * 0.04f);
            set(x + xx, y + yy, mul(rgb, v));
        }
    }

    private static void front(int x, int y, int rgb) { if (x >= 0 && x < 8 && y >= 0 && y < 8) set(8 + x, 8 + y, rgb); }

    private static void top(int x, int y) { set(8 + x, y, mul(hairPx(), 1.06f)); }

    /** i = colonne en partant de l'arrière (droite) ou de l'avant (gauche), comme sur la texture. */
    private static void side(boolean right, int col, int y, int rgb) {
        if (col < 0 || col > 7 || y < 0 || y > 7) return;
        set((right ? 0 : 16) + col, 8 + y, rgb);
    }

    private static void hat(int x, int y, int rgb) { set(32 + x, y, rgb); }

    private static void set(int x, int y, int rgb) {
        if (y < 16) KIND[y * 64 + x] = kind;
        img.setPixelRGBA(x, y, 0xFF000000 | ((rgb & 255) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 255));
    }

    static int mul(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k)), g = Math.min(255, Math.round(((rgb >> 8) & 255) * k)),
                b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
