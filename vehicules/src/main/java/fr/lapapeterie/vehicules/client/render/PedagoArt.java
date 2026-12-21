package fr.lapapeterie.vehicules.client.render;

/** Écran du radar pédagogique : « VOUS ROULEZ À », vitesse en points lumineux, « km/h ». */
public final class PedagoArt {
    private static final int YELLOW = 0xF2D20C;
    private static final int GREEN = 0xFF3CE06A;
    private static final int RED = 0xFFFF3B30;
    /** Chiffres 5 × 7, une ligne par entier (bit de poids fort à gauche). */
    private static final int[][] DIGITS = {
            {14, 17, 17, 17, 17, 17, 14}, {4, 12, 4, 4, 4, 4, 14}, {14, 17, 1, 2, 4, 8, 31}, {30, 1, 1, 14, 1, 1, 30},
            {2, 6, 10, 18, 31, 2, 2}, {31, 16, 30, 1, 1, 17, 14}, {6, 8, 16, 30, 17, 17, 14}, {31, 1, 2, 4, 8, 8, 8},
            {14, 17, 17, 14, 17, 17, 14}, {14, 17, 17, 15, 1, 2, 12}};

    private PedagoArt() {}

    /** {@code speed} 0 : écran éteint. {@code z} : plan de l'écran. */
    public static void draw(Canvas c, float z, int speed, int limit) {
        if (speed <= 0) {
            return;
        }
        c.text("VOUS ROULEZ À", 0F, 1.78F, z, c.fit("VOUS ROULEZ À", 0.82F, 0.1F), YELLOW, 1);
        String value = Integer.toString(speed);
        float dot = value.length() > 2 ? 0.05F : 0.068F;
        float width = value.length() * 6 * dot - dot;
        float x = -width / 2;
        float top = 1.385F + 3.5F * dot;
        int color = speed > limit ? RED : GREEN;
        for (char ch : value.toCharArray()) {
            int[] rows = DIGITS[ch - '0'];
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    if ((rows[row] & (16 >> col)) != 0) {
                        float px = x + col * dot;
                        float py = top - row * dot;
                        c.rect(px + dot * 0.1F, py - dot * 0.9F, px + dot * 0.9F, py - dot * 0.1F, z, color, true);
                    }
                }
            }
            x += 6 * dot;
        }
        c.text("km/h", 0.4F, 1.07F, z, 0.11F, YELLOW, 2);
    }
}
