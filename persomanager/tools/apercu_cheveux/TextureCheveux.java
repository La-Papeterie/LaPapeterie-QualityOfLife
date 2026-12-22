import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/** Dessine la texture des mèches : 8 bandes de 8 pixels, fils verticaux, bords sombres, pointes effilées en bas. Argument : fichier. */
class TextureCheveux {
    public static void main(String[] a) throws Exception {
        int w = 64, h = 128;
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(5);
        double[] edge = {0.80, 0.93, 1.0, 1.0, 0.98, 1.0, 0.92, 0.78};
        for (int s = 0; s < 8; s++) {
            int[] tip = new int[8];
            int peak = 2 + r.nextInt(4);
            for (int x = 0; x < 8; x++) tip[x] = Math.max(0, Math.abs(x - peak) - 1 + r.nextInt(2)); // rangées vides sous chaque fil
            for (int x = 0; x < 8; x++) {
                double thread = 0.90 + r.nextDouble() * 0.13, drift = 0;
                if (r.nextInt(5) == 0) thread -= 0.10;
                int next = 0;
                for (int y = 0; y < h; y++) {
                    if (y >= next) { drift = (r.nextDouble() - 0.5) * 0.09; next = y + 3 + r.nextInt(9); } // fil par petites touches
                    int v = (int) Math.max(0, Math.min(255, 255 * Math.min(1, edge[x] * thread + drift) * 0.93));
                    o.setRGB(s * 8 + x, y, (y >= h - tip[x] ? 0 : 0xFF000000) | v << 16 | v << 8 | v);
                }
            }
        }
        ImageIO.write(o, "png", new File(a[0]));
    }
}
