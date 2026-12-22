package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.Arrays;

/** Planche des lettres, coins et icônes, dessinés à la taille exacte de l'écran : un pixel de planche = un pixel d'écran. */
public final class Atlas {
    public static final int T = 2048;

    public record Zone(int x, int y, int w, int h) {}

    /** Opacité de chaque pixel ; la couleur est donnée au moment du dessin. */
    public final byte[] a = new byte[T * T];
    /** Lignes à renvoyer à la carte graphique (haut inclus, bas exclu). */
    public int haut, bas;
    /** Change quand la planche est vidée : les places déjà données ne valent plus. */
    public int generation;
    private int x, y, ligne;

    public Atlas() { vider(); }

    public void vider() {
        Arrays.fill(a, (byte) 0);
        x = y = ligne = 0;
        generation++;
        Zone z = place(4, 4); // carré plein, toujours en haut à gauche
        for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) a[(z.y + j) * T + z.x + i] = -1;
        haut = 0;
        bas = T;
    }

    public Zone place(int w, int h) {
        w = Math.min(w, T - 1);
        h = Math.min(h, T - 1);
        if (x + w + 1 > T) { x = 0; y += ligne; ligne = 0; }
        if (y + h + 1 > T) vider();
        Zone z = new Zone(x, y, w, h);
        x += w + 1;
        ligne = Math.max(ligne, h + 1);
        haut = Math.min(haut, z.y);
        bas = Math.max(bas, z.y + h);
        return z;
    }

    public void met(Zone z, int i, int j, float v) {
        if (i >= 0 && j >= 0 && i < z.w && j < z.h) a[(z.y + j) * T + z.x + i] = (byte) Math.round(255 * Math.max(0, Math.min(1, v)));
    }
}
