package com.cinematv.client.cinema;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.awt.image.BufferedImage;

/** Image avec ses versions réduites : nette de près, sans scintillement de loin. */
final class ImageTexture extends AbstractTexture implements AutoCloseable {
    private static int count;
    final ResourceLocation id = new ResourceLocation("multimedia", "affiche/" + count++);
    final int w, h;

    /** Préparation des niveaux, hors du fil de rendu. Fond noir sous les parties transparentes. */
    static NativeImage[] levels(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight(), n = 1;
        for (int k = Math.min(w, h); k > 24; k /= 2) n++;
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            int c = px[i], a = c >>> 24;
            px[i] = (c >> 16 & 255) * a / 255 << 16 | (c >> 8 & 255) * a / 255 << 8 | (c & 255) * a / 255;
        }
        NativeImage[] out = new NativeImage[n];
        for (int l = 0; l < n; l++) {
            NativeImage o = out[l] = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = px[y * w + x];
                o.setPixelRGBA(x, y, 0xFF000000 | (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255);
            }
            int nw = w / 2, nh = h / 2;
            if (l == n - 1) break;
            int[] half = new int[nw * nh];
            for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
                int a = px[2 * y * w + 2 * x], b = px[2 * y * w + 2 * x + 1], c = px[(2 * y + 1) * w + 2 * x], d = px[(2 * y + 1) * w + 2 * x + 1];
                int r = (a >> 16) + (b >> 16) + (c >> 16) + (d >> 16), g = (a >> 8 & 255) + (b >> 8 & 255) + (c >> 8 & 255) + (d >> 8 & 255), u = (a & 255) + (b & 255) + (c & 255) + (d & 255);
                half[y * nw + x] = r / 4 << 16 | g / 4 << 8 | u / 4;
            }
            px = half;
            w = nw;
            h = nh;
        }
        return out;
    }

    /** Sur le fil de rendu ; les images sont libérées après l'envoi. */
    ImageTexture(NativeImage[] levels) {
        w = levels[0].getWidth();
        h = levels[0].getHeight();
        TextureUtil.prepareImage(getId(), levels.length - 1, w, h);
        bind();
        for (int i = 0; i < levels.length; i++) levels[i].upload(i, 0, 0, 0, 0, levels[i].getWidth(), levels[i].getHeight(), true, true, true, true);
        Minecraft.getInstance().getTextureManager().register(id, this);
    }

    @Override
    public void load(ResourceManager rm) {}

    /** Les rendus du jeu demandent une texture sans versions réduites : on les garde. */
    @Override
    public void setFilter(boolean blur, boolean mipmap) {
        super.setFilter(true, true);
    }

    @Override
    public void close() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) mc.getTextureManager().release(id);
        else mc.execute(() -> mc.getTextureManager().release(id));
    }
}
