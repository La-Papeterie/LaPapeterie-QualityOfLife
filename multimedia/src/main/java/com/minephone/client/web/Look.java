package com.minephone.client.web;

/**
 * Rendu d'image demandé par un écran, en % : {@code oled} noirs profonds et contraste, {@code vivid} couleurs (la peau est
 * épargnée), {@code sharp} netteté ; {@code smooth} : images intermédiaires calculées, une par image du jeu ; {@code glow} : lueur autour.
 */
public record Look(int oled, int vivid, int sharp, boolean smooth, int glow) {
    public static final Look PLAIN = new Look(0, 0, 0, false, 0), IMAX = new Look(80, 65, 40, true, 60);
}
