package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Icônes au trait sur une grille de 24, écrites comme des tracés SVG et calculées à la taille de l'écran. */
final class Icones {
    private Icones() {}

    private static final Map<String, String> TRACES = new HashMap<>();
    private static final Map<String, List<float[]>> LIGNES = new HashMap<>();

    static {
        TRACES.put("jouer", "M8 5.5L18 12L8 18.5Z");
        TRACES.put("nouveautes", "M4 5h13v14H6a2 2 0 0 1 -2 -2zM17 9h3v8a2 2 0 0 1 -2 2M7 9h7M7 13h7");
        TRACES.put("options", "M4 7h9M17 7h3M4 17h3M11 17h9" + rond(15, 7, 2) + rond(9, 17, 2));
        TRACES.put("site", rond(12, 12, 9) + "M3 12h18M12 3c3.5 3.5 3.5 14.5 0 18M12 3c-3.5 3.5 -3.5 14.5 0 18");
        TRACES.put("discord", "M20 11a8 8 0 0 1 -11.5 7.2L4 20l1.6 -4.2A8 8 0 1 1 20 11z");
        TRACES.put("quitter", "M14 4H6v16h8M11 12h10M17 8l4 4l-4 4");
        TRACES.put("retour", "M14.5 5l-7 7l7 7");
        TRACES.put("gauche", "M14 7l-5 5l5 5");
        TRACES.put("droite", "M10 7l5 5l-5 5");
        TRACES.put("haut", "M7 14l5 -5l5 5");
        TRACES.put("bas", "M7 10l5 5l5 -5");
        TRACES.put("plus", "M12 6v12M6 12h12");
        TRACES.put("moins", "M6 12h12");
        TRACES.put("banque", "M4 10l8 -5.5l8 5.5zM6.5 10v7M10.2 10v7M13.8 10v7M17.5 10v7M4 19.5h16");
        TRACES.put("document", "M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6");
        TRACES.put("image", "M4 5h16v14H4zM4 16l5 -5l4 4l3 -3l4 4M15.5 9h.1");
        TRACES.put("sac", "M5 8h14l1 12H4zM8.5 10.5V7a3.5 3.5 0 0 1 7 0v3.5");
        TRACES.put("wifi", "M3 9.5a13 13 0 0 1 18 0M6 13a8.5 8.5 0 0 1 12 0M9 16.5a4.2 4.2 0 0 1 6 0M12 19.8h.1");
        TRACES.put("horsligne", "M3 9.5a13 13 0 0 1 18 0M6 13a8.5 8.5 0 0 1 12 0M12 19.8h.1M4 4l16 16");
        TRACES.put("actualise", "M19 5v5h-5M18.5 10A7.5 7.5 0 1 0 19.5 14");
        TRACES.put("etoile", "M12 4l2.5 5.2l5.700 .8l-4.100 4l1 5.700L12 17l-5.100 2.700l1 -5.700l-4.100 -4l5.700 -.8z");
        TRACES.put("coeur", "M12 20C5 15.5 3.5 12 3.5 9.2A4.300 4.300 0 0 1 12 8a4.300 4.300 0 0 1 8.5 1.2C20.5 12 19 15.5 12 20z");
        TRACES.put("envoi", "M4 12l16 -8l-6 16l-3 -6.5zM11 13.5L20 4");
        TRACES.put("lettre", "M4 6h16v12H4zM4 7l8 6l8 -6");
        TRACES.put("imprimer", "M7 9V4h10v5M7 17H4V9h16v8h-3M7 14h10v6H7z");
        TRACES.put("puissance", "M12 4v8M7.5 7A7 7 0 1 0 16.5 7");
        TRACES.put("carre", "M6 6h12v12H6z");
        TRACES.put("double", "M9 9V5h10v10h-4M5 9h10v10H5z");
        TRACES.put("batterie", "M4 8h14v8H4zM18 10.5h2v3h-2M7 11v2M10 11v2M13 11v2");
        TRACES.put("cadenas", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3");
        TRACES.put("carte", "M3 6h18v12H3zM3 10h18M6 14.5h4");
        TRACES.put("voiture", "M4 16v-4l2 -5h12l2 5v4zM4 12h16M7 16v2M17 16v2M7 14h.1M17 14h.1");
        TRACES.put("personne", "M12 4a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0 -7zM5 20c.5 -4.5 3.5 -6 7 -6s6.5 1.5 7 6");
        TRACES.put("lune", "M19 14A8 8 0 1 1 10 5a6.5 6.5 0 0 0 9 9z");
        TRACES.put("palette", "M12 4a8 8 0 1 0 0 16c2 0 1.5 -2 2.5 -3s4.5 0 5 -3.5C20 8 16.5 4 12 4zM8 12h.1M10 8.5h.1M14 8.5h.1");
        TRACES.put("info", "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0 -16zM12 11v5M12 8h.1");
        TRACES.put("copie", "M8 8h11v12H8zM5 16V4h11");
        TRACES.put("amende", "M6 3h12v18l-3 -2l-3 2l-3 -2l-3 2zM9 8h6M9 12h6");
        TRACES.put("radio", "M4 9h16v11H4zM8 9l8 -5M8 14.5h.1M13 13h4M13 16h4");
        TRACES.put("micro", "M12 4a2.5 2.5 0 0 0 -2.5 2.5v5a2.5 2.5 0 0 0 5 0v-5A2.5 2.5 0 0 0 12 4zM6 11a6 6 0 0 0 12 0M12 17v3");
        TRACES.put("telephone", "M7 4h3l1.5 4l-2 1.5a10 10 0 0 0 5 5l1.5 -2l4 1.5v3a2 2 0 0 1 -2 2A14 14 0 0 1 5 6a2 2 0 0 1 2 -2z");
        TRACES.put("question", "M9 9a3 3 0 1 1 4 3c-1 .5 -1 1 -1 2M12 17h.1");
        TRACES.put("musique", "M9 18V6l10 -2v12M9 18a2.5 2.5 0 1 1 -5 0a2.5 2.5 0 1 1 5 0zM19 16a2.5 2.5 0 1 1 -5 0a2.5 2.5 0 1 1 5 0z");
        TRACES.put("lampe", "M9 17h6M10 20h4M8 13a5.5 5.5 0 1 1 8 0c-1 1 -1 2 -1 4h-6c0 -2 0 -3 -1 -4z");
        TRACES.put("code", "M8 7l-5 5l5 5M16 7l5 5l-5 5");
        TRACES.put("croix", "M7 7l10 10M17 7l-10 10");
        TRACES.put("coche", "M5 12.5l4.5 4.5L19 7.5");
        TRACES.put("annuler", "M5 5v5h5M5.5 10A7.5 7.5 0 1 1 4.5 14");
        TRACES.put("chercher", rond(11, 11, 6) + "M15.5 15.5L20 20");
        TRACES.put("general", rond(12, 12, 3) + "M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2 2M16.4 16.4l2 2M18.4 5.6l-2 2M7.6 16.4l-2 2");
        TRACES.put("graphismes", "M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V7a2 2 0 0 1 2 -2zM9 21h6");
        TRACES.put("son", "M4 10v4h4l5 4V6l-5 4zM17 9c1.5 2 1.5 4 0 6");
        TRACES.put("commandes", "M5 7h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V9a2 2 0 0 1 2 -2zM7 11h.1M11 11h.1M15 11h.1M8 15h8");
        TRACES.put("discussion", "M4 5h16v11H9l-5 4z");
        TRACES.put("apparence", rond(12, 8, 4) + "M4 21c1 -5 4 -7 8 -7s7 2 8 7");
        TRACES.put("langue", "M4 6h9M8.5 4v2M11 6c-1 4 -4 7 -7 8M6 9c1 2 4 4 6 5M13 20l4 -10l4 10M14.5 17h5");
        TRACES.put("packs", "M4 8l8 -4l8 4l-8 4zM4 12l8 4l8 -4M4 16l8 4l8 -4");
        TRACES.put("accessibilite", rond(12, 4.5f, 1.5f) + "M5 9l7 1l7 -1M12 10v5M12 15l-3 6M12 15l3 6");
        TRACES.put("fleche", "M6 4l12 9l-6 1l-2.5 6z");
        TRACES.put("cible", rond(12, 12, 6) + "M12 3v5M12 16v5M3 12h5M16 12h5");
        TRACES.put("poubelle", "M5 7h14M9 7V4h6v3M7 7l1 13h8l1 -13M10 11v5M14 11v5");
        TRACES.put("pont", "M3 16h18M3 16c4 -9 14 -9 18 0M8 11v5M12 9.5v6.5M16 11v5M5 16v4M19 16v4");
        TRACES.put("tunnel", "M4 20V12a8 8 0 0 1 16 0v8M8 20v-7a4 4 0 0 1 8 0v7M2 20h20");
        TRACES.put("goutte", "M12 3c4 4.8 6.5 8 6.5 11.5a6.5 6.5 0 0 1 -13 0c0 -3.5 2.5 -6.7 6.5 -11.5z");
        TRACES.put("eclair", "M13 3L5 14h6l-1 7l8 -11h-6z");
        TRACES.put("usine", "M3 20V10l6 4v-4l6 4V5h4v15zM8 17h.1M12 17h.1M16 17h.1");
        TRACES.put("immeuble", "M6 21V4h12v17M3 21h18M9.5 8h.1M14.5 8h.1M9.5 12h.1M14.5 12h.1M9.5 16h.1M14.5 16h.1");
        TRACES.put("maison", "M4 11l8 -7l8 7M6 10v10h12V10M10 20v-6h4v6");
        TRACES.put("poste", "M4 21V9l8 -4l8 4v12zM12.5 9.5l-3 5h5l-3 5");
        TRACES.put("mallette", "M4 8h16v11H4zM9 8V5h6v3M4 13h16");
        TRACES.put("telecharge", "M12 4v11M7.5 11l4.5 4.5l4.5 -4.5M5 20h14");
        TRACES.put("mods", "M5 5h6v6H5zM13 5h6v6h-6zM5 13h6v6H5zM16 13v6M13 16h6");
    }

    private static String rond(float x, float y, float r) {
        return "M" + (x - r) + " " + y + "A" + r + " " + r + " 0 1 1 " + (x + r) + " " + y + "A" + r + " " + r + " 0 1 1 " + (x - r) + " " + y + "z";
    }

    /** Traits de l'icône : suites de points x, y. */
    static List<float[]> lignes(String nom) {
        return LIGNES.computeIfAbsent(nom, n -> decoupe(TRACES.getOrDefault(n, "M6 6h12v12H6z")));
    }

    private static final Pattern MOTS = Pattern.compile("[A-Za-z]|-?\\d*\\.?\\d+");

    private static List<float[]> decoupe(String d) {
        List<String> m = new ArrayList<>();
        Matcher r = MOTS.matcher(d);
        while (r.find()) m.add(r.group());
        List<float[]> sortie = new ArrayList<>();
        List<Float> p = new ArrayList<>();
        float x = 0, y = 0, dx = 0, dy = 0, cx = 0, cy = 0;
        char c = 'M';
        for (int i = 0; i < m.size(); ) {
            if (Character.isLetter(m.get(i).charAt(0))) c = m.get(i++).charAt(0);
            boolean rel = Character.isLowerCase(c);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            char k = Character.toUpperCase(c);
            float[] a = new float[switch (k) { case 'H', 'V' -> 1; case 'C' -> 6; case 'S' -> 4; case 'A' -> 7; case 'Z' -> 0; default -> 2; }];
            for (int j = 0; j < a.length; j++) a[j] = Float.parseFloat(m.get(i++));
            switch (k) {
                case 'M' -> {
                    fin(sortie, p);
                    x = dx = ox + a[0];
                    y = dy = oy + a[1];
                    p.add(x); p.add(y);
                    c = rel ? 'l' : 'L';
                }
                case 'L' -> { x = ox + a[0]; y = oy + a[1]; p.add(x); p.add(y); }
                case 'H' -> { x = ox + a[0]; p.add(x); p.add(y); }
                case 'V' -> { y = oy + a[0]; p.add(x); p.add(y); }
                case 'Z' -> { x = dx; y = dy; p.add(x); p.add(y); }
                case 'C', 'S' -> {
                    int s = k == 'C' ? 2 : 0;
                    float x1 = k == 'C' ? ox + a[0] : 2 * x - cx, y1 = k == 'C' ? oy + a[1] : 2 * y - cy;
                    float x2 = ox + a[s], y2 = oy + a[s + 1], x3 = ox + a[s + 2], y3 = oy + a[s + 3];
                    for (int j = 1; j <= 20; j++) {
                        float t = j / 20f, q = 1 - t;
                        p.add(q * q * q * x + 3 * q * q * t * x1 + 3 * q * t * t * x2 + t * t * t * x3);
                        p.add(q * q * q * y + 3 * q * q * t * y1 + 3 * q * t * t * y2 + t * t * t * y3);
                    }
                    cx = x2; cy = y2; x = x3; y = y3;
                }
                case 'A' -> {
                    float fx = ox + a[5], fy = oy + a[6];
                    arc(p, x, y, a[0], a[3] != 0, a[4] != 0, fx, fy);
                    x = fx; y = fy;
                }
                default -> throw new IllegalArgumentException(d);
            }
        }
        fin(sortie, p);
        return sortie;
    }

    private static void fin(List<float[]> s, List<Float> p) {
        if (p.size() > 1) {
            float[] f = new float[p.size()];
            for (int i = 0; i < f.length; i++) f[i] = p.get(i);
            s.add(f);
        }
        p.clear();
    }

    private static void arc(List<Float> p, float x0, float y0, float r, boolean grand, boolean sens, float x1, float y1) {
        double mx = (x0 + x1) / 2, my = (y0 + y1) / 2, hx = (x1 - x0) / 2, hy = (y1 - y0) / 2, d = Math.hypot(hx, hy), rr = Math.max(r, d);
        double h = Math.sqrt(Math.max(0, rr * rr - d * d)) * (grand == sens ? -1 : 1);
        double cx = mx - hy / d * h, cy = my + hx / d * h;
        double a0 = Math.atan2(y0 - cy, x0 - cx), a1 = Math.atan2(y1 - cy, x1 - cx), da = a1 - a0;
        if (sens && da < 0) da += 2 * Math.PI;
        if (!sens && da > 0) da -= 2 * Math.PI;
        for (int j = 1; j <= 28; j++) {
            p.add((float) (cx + rr * Math.cos(a0 + da * j / 28)));
            p.add((float) (cy + rr * Math.sin(a0 + da * j / 28)));
        }
    }

    /** Dessine l'icône sur la planche, dans un carré de n pixels. */
    static Atlas.Zone rend(Atlas atlas, String nom, int n, float trait) {
        Atlas.Zone z = atlas.place(n, n);
        List<float[]> l = lignes(nom);
        float e = n / 24f, demi = trait * e / 2;
        boolean plein = nom.equals("jouer");
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            float x = (i + .5f) / e, y = (j + .5f) / e, d2 = 1e9f;
            boolean dedans = false;
            for (float[] q : l) for (int k = 0; k + 3 < q.length; k += 2) {
                float ax = q[k], ay = q[k + 1], bx = q[k + 2] - ax, by = q[k + 3] - ay, w = bx * bx + by * by;
                float t = w == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * bx + (y - ay) * by) / w));
                float ex = x - ax - t * bx, ey = y - ay - t * by;
                d2 = Math.min(d2, ex * ex + ey * ey);
                if (plein && ay > y != q[k + 3] > y && x < bx * (y - ay) / by + ax) dedans = !dedans;
            }
            atlas.met(z, i, j, dedans ? 1 : demi - (float) Math.sqrt(d2) * e + .5f);
        }
        return z;
    }
}
