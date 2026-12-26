package com.cinematv.client.cinema;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** L'affiche tient dans le panneau, quelle que soit sa forme. Avec la variable APERCU (un dossier), les dessins y sont enregistrés. */
class SignArtTest {
    @Test
    void lAfficheTientDansLePanneau() throws Exception {
        for (int[] t : new int[][]{{1024, 512}, {512, 1024}, {600, 600}, {1280, 200}}) for (float ratio : new float[]{0.67f, 1.78f}) {
            float[] p = SignArt.poster(t[0], t[1], ratio);
            assertTrue(p[0] > 0 && p[1] > 0 && p[2] > 0 && p[0] + p[2] < t[0] && p[1] + p[3] < t[1]);
            assertEquals(ratio, p[2] / p[3], 0.01);
            BufferedImage b = SignArt.room(t[0], t[1], new SignArt.Room("3", "Salle 3", "EN COURS", 3, "Le Comte de Monte-Cristo", "", "", -1, ratio), 0);
            assertEquals(t[0], b.getWidth());
            if (System.getenv("APERCU") == null) continue;
            var g = b.createGraphics();
            g.setColor(new java.awt.Color(0x3A6EA5));
            g.fillRect(Math.round(p[0]), Math.round(p[1]), Math.round(p[2]), Math.round(p[3]));
            ImageIO.write(b, "png", new File(System.getenv("APERCU"), t[0] + "x" + t[1] + "-" + ratio + ".png"));
        }
    }
}
