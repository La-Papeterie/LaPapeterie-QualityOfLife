package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Texture d'un personnage avec ses versions réduites (jusqu'à 64x64) : la carte graphique lit la plus petite qui suffit,
 * les visages ne scintillent pas de loin. Rien n'est gardé en mémoire vive après l'envoi.
 */
final class SkinTexture extends AbstractTexture {
    SkinTexture(NativeImage[] levels) {
        TextureUtil.prepareImage(getId(), levels.length - 1, levels[0].getWidth(), levels[0].getHeight());
        bind();
        for (int i = 0; i < levels.length; i++) levels[i].upload(i, 0, 0, 0, 0, levels[i].getWidth(), levels[i].getHeight(), false, true, false, false);
    }

    @Override public void load(ResourceManager rm) {}

    /** Les rendus du jeu demandent une texture sans versions réduites : on les garde. */
    @Override public void setFilter(boolean blur, boolean mipmap) { super.setFilter(blur, true); }

    /** L'image et ses moitiés successives ; un pixel reste plein ou vide, la découpe des cheveux ne devient pas floue. */
    static NativeImage[] levels(NativeImage img) {
        int n = 1;
        for (int w = img.getWidth(); w > 64; w /= 2) n++;
        NativeImage[] out = new NativeImage[n];
        out[0] = img;
        for (int i = 1; i < n; i++) {
            NativeImage a = out[i - 1], b = out[i] = new NativeImage(a.getWidth() / 2, a.getHeight() / 2, false);
            for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
                int k = 0, r = 0, g = 0, bl = 0;
                for (int j = 0; j < 4; j++) {
                    int c = a.getPixelRGBA(x * 2 + (j & 1), y * 2 + (j >> 1));
                    if ((c >>> 24) < 128) continue;
                    k++; r += c & 255; g += c >> 8 & 255; bl += c >> 16 & 255;
                }
                b.setPixelRGBA(x, y, k < 2 ? 0 : 0xFF000000 | bl / k << 16 | g / k << 8 | r / k);
            }
        }
        return out;
    }
}
