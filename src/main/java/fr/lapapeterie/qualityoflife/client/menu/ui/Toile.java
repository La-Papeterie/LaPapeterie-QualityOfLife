package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Surface de dessin des menus. Les mesures sont données pour un écran de 1080 lignes ; tout est ensuite posé sur les
 * vrais pixels de l'écran, sans dépendre de la taille d'interface de Minecraft. Ne produit que des rectangles
 * texturés, que {@code Rendu} envoie au jeu (et que l'outil de contrôle hors jeu sait dessiner aussi).
 */
public final class Toile {
    /** Suite de rectangles qui partagent la même image (null : la planche). */
    public static final class Lot {
        public Object image;
        public boolean opaque;
        public int debut, fin;
    }

    /** Texte que nos polices ne savent pas écrire (chinois, arabe…) : confié à Minecraft. */
    public interface Secours {
        float largeur(String s, float px);
        void texte(String s, float x, float base, float px, int couleur, int[] cadre);
    }

    private static final int[] POIDS = {300, 400, 500, 600, 700};

    public final Atlas atlas = new Atlas();
    private final Police[] polices = new Police[POIDS.length];
    private final Police autre;
    public Secours secours;
    /** Textes confiés à Minecraft, à écrire après les rectangles. */
    public final List<Runnable> apres = new ArrayList<>();

    public float[] v = new float[8 * 512];
    public int[] c = new int[4 * 512];
    public int n;
    public final List<Lot> lots = new ArrayList<>();

    /** Pixels d'écran par unité, puis taille de l'écran en unités. */
    public float u = 1, w, h;
    public int lpx, hpx;
    /** Opacité et décalage appliqués à tout ce qui est dessiné (apparition des écrans). */
    public float alpha = 1, dx, dy;
    private final ArrayDeque<int[]> cadres = new ArrayDeque<>();
    private int[] cadre = {0, 0, 0, 0};

    private final Map<Object, Object> cache = new HashMap<>();
    private int generation;

    public interface Source { java.io.InputStream ouvre(String nom) throws java.io.IOException; }

    public Toile(Source s) throws java.io.IOException {
        for (int i = 0; i < POIDS.length; i++) polices[i] = new Police(s.ouvre("/assets/lapapeterie_qualityoflife/menu/outfit_" + POIDS[i] + ".ttf"));
        autre = new Police(s.ouvre("/assets/multimedia/font/notosans.ttf"));
    }

    public void debut(int lpx, int hpx) {
        float nu = Math.max(Math.min(hpx / 1080f, lpx / 1600f), Math.min(.6f, Math.min(hpx / 760f, lpx / 1100f)));
        if (nu != u) { u = nu; atlas.vider(); }
        this.lpx = lpx;
        this.hpx = hpx;
        w = lpx / u;
        h = hpx / u;
        n = 0;
        alpha = 1;
        dx = dy = 0;
        lots.clear();
        apres.clear();
        cadres.clear();
        cadre = new int[]{0, 0, lpx, hpx};
    }

    // ---------- Rectangles ----------
    private int px(float a) { return Math.round(a * u); }

    private int fondu(int c) { return alpha >= 1 ? c : Math.round((c >>> 24) * Math.max(0, alpha)) << 24 | c & 0xFFFFFF; }

    /** Même couleur, opacité multipliée par k. */
    public static int voile(int c, float k) { return Math.round((c >>> 24) * Math.max(0, Math.min(1, k))) << 24 | c & 0xFFFFFF; }

    public static int melange(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = 0;
        for (int s = 0; s < 32; s += 8) r |= Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t) << s;
        return r;
    }

    /** Rectangle en pixels, découpé au cadre en cours. Couleurs : haut gauche, bas gauche, bas droite, haut droite. */
    private void quad(Object image, boolean opaque, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int hg, int bg, int bd, int hd) {
        if (x1 <= x0 || y1 <= y0) return;
        float a = Math.max(x0, cadre[0]), b = Math.max(y0, cadre[1]), d = Math.min(x1, cadre[2]), e = Math.min(y1, cadre[3]);
        if (d <= a || e <= b) return;
        if (a != x0 || b != y0 || d != x1 || e != y1) {
            float tx0 = (a - x0) / (x1 - x0), tx1 = (d - x0) / (x1 - x0), ty0 = (b - y0) / (y1 - y0), ty1 = (e - y0) / (y1 - y0);
            if (hg != bg || hg != hd || hg != bd) {
                int g0 = melange(hg, bg, ty0), g1 = melange(hg, bg, ty1), r0 = melange(hd, bd, ty0), r1 = melange(hd, bd, ty1);
                hg = melange(g0, r0, tx0); hd = melange(g0, r0, tx1); bg = melange(g1, r1, tx0); bd = melange(g1, r1, tx1);
            }
            float nu0 = u0 + (u1 - u0) * tx0, nu1 = u0 + (u1 - u0) * tx1, nv0 = v0 + (v1 - v0) * ty0, nv1 = v0 + (v1 - v0) * ty1;
            u0 = nu0; u1 = nu1; v0 = nv0; v1 = nv1;
        }
        Lot l = lots.isEmpty() ? null : lots.get(lots.size() - 1);
        if (l == null || l.image != image || l.opaque != opaque) {
            l = new Lot();
            l.image = image;
            l.opaque = opaque;
            l.debut = n;
            lots.add(l);
        }
        if (n * 8 == v.length) { v = Arrays.copyOf(v, v.length * 2); c = Arrays.copyOf(c, c.length * 2); }
        int i = n * 8, j = n * 4;
        v[i] = a; v[i + 1] = b; v[i + 2] = d; v[i + 3] = e; v[i + 4] = u0; v[i + 5] = v0; v[i + 6] = u1; v[i + 7] = v1;
        c[j] = fondu(hg); c[j + 1] = fondu(bg); c[j + 2] = fondu(bd); c[j + 3] = fondu(hd);
        l.fin = ++n;
    }

    private static final float K = 1f / Atlas.T;

    private void plein(int x0, int y0, int x1, int y1, int hg, int bg, int bd, int hd) {
        quad(null, false, x0, y0, x1, y1, 2 * K, 2 * K, 2 * K, 2 * K, hg, bg, bd, hd);
    }

    private void zone(Atlas.Zone z, int x0, int y0, int x1, int y1, boolean retX, boolean retY, int haut, int bas) {
        float a = z.x() * K, b = z.y() * K, d = (z.x() + z.w()) * K, e = (z.y() + z.h()) * K;
        quad(null, false, x0, y0, x1, y1, retX ? d : a, retY ? e : b, retX ? a : d, retY ? b : e, haut, bas, bas, haut);
    }

    public void rect(float x, float y, float w, float h, int couleur) { degrade(x, y, w, h, couleur, couleur, couleur, couleur); }

    public void degrade(float x, float y, float w, float h, int hg, int bg, int bd, int hd) {
        x += dx; y += dy;
        plein(px(x), px(y), px(x + w), px(y + h), hg, bg, bd, hd);
    }

    /** Ligne horizontale d'un pixel d'écran. */
    public void trait(float x, float y, float w, int couleur) {
        x += dx; y += dy;
        plein(px(x), px(y), px(x + w), px(y) + Math.max(1, Math.round(u)), couleur, couleur, couleur, couleur);
    }

    /** Image du jeu : x, y, w, h en unités, u0…v1 entre 0 et 1. */
    public void image(Object image, boolean opaque, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int teinte) {
        x += dx; y += dy;
        quad(image, opaque, px(x), px(y), px(x + w), px(y + h), u0, v0, u1, v1, teinte, teinte, teinte, teinte);
    }

    // ---------- Formes lissées ----------
    @SuppressWarnings("unchecked")
    private <V> V garde(Object cle, java.util.function.Supplier<V> f) {
        if (generation != atlas.generation) { cache.clear(); generation = atlas.generation; }
        Object o = cache.get(cle);
        if (o == null) {
            o = f.get();
            if (generation != atlas.generation) { cache.clear(); generation = atlas.generation; } // planche vidée pendant le calcul
            cache.put(cle, o);
        }
        return (V) o;
    }

    private record Coin(int r) {}

    private Atlas.Zone coin(int r) {
        return garde(new Coin(r), () -> {
            Atlas.Zone z = atlas.place(r, r);
            for (int j = 0; j < r; j++) for (int i = 0; i < r; i++) atlas.met(z, i, j, r - (float) Math.hypot(r - i - .5f, r - j - .5f) + .5f);
            return z;
        });
    }

    public void rond(float x, float y, float w, float h, float r, int couleur) { rond(x, y, w, h, r, couleur, couleur); }

    /** Rectangle arrondi, avec dégradé vertical. */
    public void rond(float x, float y, float w, float h, float r, int haut, int bas) {
        x += dx; y += dy;
        int x0 = px(x), y0 = px(y), x1 = px(x + w), y1 = px(y + h), q = Math.min(px(r), Math.min(x1 - x0, y1 - y0) / 2);
        if (x1 <= x0 || y1 <= y0) return;
        if (q <= 0) { plein(x0, y0, x1, y1, haut, bas, bas, haut); return; }
        Atlas.Zone z = coin(q);
        int m0 = haut == bas ? haut : melange(haut, bas, q / (float) (y1 - y0)), m1 = haut == bas ? haut : melange(haut, bas, 1 - q / (float) (y1 - y0));
        zone(z, x0, y0, x0 + q, y0 + q, false, false, haut, m0);
        zone(z, x1 - q, y0, x1, y0 + q, true, false, haut, m0);
        zone(z, x0, y1 - q, x0 + q, y1, false, true, m1, bas);
        zone(z, x1 - q, y1 - q, x1, y1, true, true, m1, bas);
        plein(x0 + q, y0, x1 - q, y0 + q, haut, m0, m0, haut);
        plein(x0, y0 + q, x1, y1 - q, m0, m1, m1, m0);
        plein(x0 + q, y1 - q, x1 - q, y1, m1, bas, bas, m1);
    }

    public void disque(float cx, float cy, float r, int couleur) {
        int q = Math.max(1, px(r)), x = px(cx + dx), y = px(cy + dy);
        Atlas.Zone z = coin(q);
        zone(z, x - q, y - q, x, y, false, false, couleur, couleur);
        zone(z, x, y - q, x + q, y, true, false, couleur, couleur);
        zone(z, x - q, y, x, y + q, false, true, couleur, couleur);
        zone(z, x, y, x + q, y + q, true, true, couleur, couleur);
    }

    private record Ombre(int r, int f) {}

    /** Ombre ou halo doux autour d'un rectangle arrondi. */
    public void ombre(float x, float y, float w, float h, float r, float flou, int couleur) {
        x += dx; y += dy;
        int f = Math.max(1, px(flou)), q = px(r), n = q + 2 * f;
        int x0 = px(x) - f, y0 = px(y) - f, x1 = px(x + w) + f, y1 = px(y + h) + f;
        n = Math.min(n, Math.min(x1 - x0, y1 - y0) / 2);
        int t = n;
        Atlas.Zone z = garde(new Ombre(q * 4096 + t, f), () -> {
            Atlas.Zone o = atlas.place(t, t);
            for (int j = 0; j < t; j++) for (int i = 0; i < t; i++) {
                float a = Math.max(0, f + q - i - .5f), b = Math.max(0, f + q - j - .5f);
                float d = (float) Math.hypot(a, b) - q; // distance au bord du rectangle, négative à l'intérieur
                if (a == 0 || b == 0) d = Math.max(f - i - .5f, f - j - .5f);
                float k = Math.max(0, Math.min(1, (f - d) / (2 * f)));
                atlas.met(o, i, j, k * k * (3 - 2 * k));
            }
            return o;
        });
        zone(z, x0, y0, x0 + n, y0 + n, false, false, couleur, couleur);
        zone(z, x1 - n, y0, x1, y0 + n, true, false, couleur, couleur);
        zone(z, x0, y1 - n, x0 + n, y1, false, true, couleur, couleur);
        zone(z, x1 - n, y1 - n, x1, y1, true, true, couleur, couleur);
        Atlas.Zone hb = new Atlas.Zone(z.x() + n - 1, z.y(), 1, n), gd = new Atlas.Zone(z.x(), z.y() + n - 1, n, 1);
        zone(hb, x0 + n, y0, x1 - n, y0 + n, false, false, couleur, couleur);
        zone(hb, x0 + n, y1 - n, x1 - n, y1, false, true, couleur, couleur);
        zone(gd, x0, y0 + n, x0 + n, y1 - n, false, false, couleur, couleur);
        zone(gd, x1 - n, y0 + n, x1, y1 - n, true, false, couleur, couleur);
        plein(x0 + n, y0 + n, x1 - n, y1 - n, couleur, couleur, couleur, couleur);
    }

    private record Icone(String nom, int n, float trait) {}

    /** Icône centrée sur (cx, cy). */
    public void icone(String nom, float cx, float cy, float taille, float trait, int couleur) {
        int q = Math.max(4, px(taille)), x = Math.round((cx + dx) * u - q / 2f), y = Math.round((cy + dy) * u - q / 2f);
        Atlas.Zone z = garde(new Icone(nom, q, trait), () -> Icones.rend(atlas, nom, q, trait));
        zone(z, x, y, x + q, y + q, false, false, couleur, couleur);
    }

    // ---------- Texte ----------
    private record Cle(int police, int glyphe, int taille, int phase) {}

    private static int rang(int poids) {
        for (int i = 0; i < POIDS.length; i++) if (POIDS[i] >= poids) return i;
        return POIDS.length - 1;
    }

    /** Grands titres : lettres un peu plus serrées. */
    private static float approche(float taille) { return taille >= 40 ? -.02f * taille : 0; }

    private static int sain(int cp) { return cp == 0xA0 || cp == 0x202F || cp == 0x2009 || cp == '\t' ? ' ' : cp; }

    private boolean connu(String s, Police p) {
        for (int i = 0; i < s.length(); ) {
            int cp = sain(s.codePointAt(i));
            if (p.glyphe(cp) == 0 && autre.glyphe(cp) == 0) return false;
            i += Character.charCount(s.codePointAt(i));
        }
        return true;
    }

    public float largeur(String s, float taille, int poids) {
        if (s == null || s.isEmpty()) return 0;
        Police p = polices[rang(poids)];
        if (secours != null && !connu(s, p)) return secours.largeur(s, taille * u) / u;
        return parcours(s, p, rang(poids), taille, 0, 0, 0, false) / u;
    }

    /** Écrit (ou mesure seulement) à partir du pixel x, et rend la position de fin. */
    private float parcours(String s, Police p, int rang, float taille, float x, int base, int couleur, boolean dessine) {
        float px = taille * u, serre = approche(taille) * u;
        Police avant = null;
        int ga = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            cp = sain(cp);
            Police q = p.glyphe(cp) != 0 || autre.glyphe(cp) == 0 ? p : autre;
            int g = q.glyphe(cp);
            float e = q.echelle(px);
            if (avant == q) x += q.crenage(ga, g) * e;
            if (dessine) {
                int entier = (int) Math.floor(x), phase = (int) ((x - entier) * 4);
                Police.Lettre l = garde(new Cle(q == p ? rang : -1, g, Math.round(px * 16), phase), () -> q.rend(atlas, g, px, phase / 4f));
                if (l.zone() != null) {
                    Atlas.Zone z = l.zone();
                    zone(z, entier + l.dx(), base + l.dy(), entier + l.dx() + z.w(), base + l.dy() + z.h(), false, false, couleur, couleur);
                }
            }
            x += q.avance(g) * e + serre;
            avant = q;
            ga = g;
        }
        return x;
    }

    /** Texte aligné à gauche, centré en hauteur sur cy. Rend l'abscisse de fin. */
    public float texte(String s, float x, float cy, float taille, int poids, int couleur) {
        if (s == null || s.isEmpty()) return x;
        Police p = polices[rang(poids)];
        float gx = (x + dx) * u;
        int base = Math.round((cy + dy) * u + taille * u * .35f); // hauteur des capitales : 0,7
        if (secours != null && !connu(s, p)) {
            int teinte = fondu(couleur);
            int[] k = cadre.clone();
            apres.add(() -> secours.texte(s, gx, base, taille * u, teinte, k));
            return x + secours.largeur(s, taille * u) / u;
        }
        return parcours(s, p, rang(poids), taille, gx, base, couleur, true) / u - dx;
    }

    public void droite(String s, float x, float cy, float taille, int poids, int couleur) { texte(s, x - largeur(s, taille, poids), cy, taille, poids, couleur); }

    public void centre(String s, float x, float cy, float taille, int poids, int couleur) { texte(s, x - largeur(s, taille, poids) / 2, cy, taille, poids, couleur); }

    /** Raccourcit avec « … » si le texte dépasse max. */
    public String coupe(String s, float taille, int poids, float max) {
        if (s == null || largeur(s, taille, poids) <= max) return s;
        int a = 0, b = s.length();
        while (a < b) {
            int m = (a + b + 1) / 2;
            if (largeur(s.substring(0, m) + "…", taille, poids) <= max) a = m; else b = m - 1;
        }
        if (a > 0 && Character.isHighSurrogate(s.charAt(a - 1))) a--;
        return s.substring(0, a).stripTrailing() + "…";
    }

    /** Découpe en lignes qui tiennent dans max. */
    public List<String> lignes(String s, float taille, int poids, float max) {
        List<String> r = new ArrayList<>();
        for (String para : s.split("\n", -1)) {
            StringBuilder l = new StringBuilder();
            for (String mot : para.split(" ")) {
                String essai = l.isEmpty() ? mot : l + " " + mot;
                if (!l.isEmpty() && largeur(essai, taille, poids) > max) { r.add(l.toString()); l.setLength(0); l.append(mot); }
                else { l.setLength(0); l.append(essai); }
            }
            r.add(coupe(l.toString(), taille, poids, max));
        }
        return r;
    }

    // ---------- Cadre de découpe ----------
    public void entre(float x, float y, float w, float h) {
        cadres.push(cadre);
        x += dx; y += dy;
        cadre = new int[]{Math.max(cadre[0], px(x)), Math.max(cadre[1], px(y)), Math.min(cadre[2], px(x + w)), Math.min(cadre[3], px(y + h))};
    }

    public void sort() { cadre = cadres.pop(); }

    /** Cadre de découpe, en pixels : x0, y0, x1, y1. */
    public int[] cadre() { return cadre; }
}
