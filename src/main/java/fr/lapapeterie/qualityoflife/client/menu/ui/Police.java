package fr.lapapeterie.qualityoflife.client.menu.ui;

import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

/** Une police vectorielle : chaque lettre est calculée à la taille demandée, jamais agrandie. */
public final class Police {
    private final ByteBuffer donnees; // doit rester en vie autant que info
    private final STBTTFontinfo info = STBTTFontinfo.create();
    private final Map<Integer, Integer> glyphes = new HashMap<>(), avances = new HashMap<>();
    private final Map<Long, Integer> crenages = new HashMap<>();

    public Police(InputStream in) throws IOException {
        if (in == null) throw new IOException("police introuvable");
        byte[] b;
        try (in) { b = in.readAllBytes(); }
        donnees = BufferUtils.createByteBuffer(b.length);
        donnees.put(b).flip();
        if (!STBTruetype.stbtt_InitFont(info, donnees)) throw new IOException("police illisible");
    }

    /** 0 si la police n'a pas ce caractère. */
    int glyphe(int c) {
        return glyphes.computeIfAbsent(c, k -> STBTruetype.stbtt_FindGlyphIndex(info, k));
    }

    float echelle(float px) { return STBTruetype.stbtt_ScaleForMappingEmToPixels(info, px); }

    int avance(int g) {
        return avances.computeIfAbsent(g, k -> {
            try (MemoryStack s = MemoryStack.stackPush()) {
                IntBuffer a = s.mallocInt(1), l = s.mallocInt(1);
                STBTruetype.stbtt_GetGlyphHMetrics(info, k, a, l);
                return a.get(0);
            }
        });
    }

    int crenage(int a, int b) {
        return crenages.computeIfAbsent((long) a << 32 | b, k -> STBTruetype.stbtt_GetGlyphKernAdvance(info, a, b));
    }

    /** Lettre posée sur la planche, avec son décalage par rapport au point d'écriture. */
    record Lettre(Atlas.Zone zone, int dx, int dy) {}

    Lettre rend(Atlas atlas, int g, float px, float decalage) {
        float e = echelle(px);
        try (MemoryStack s = MemoryStack.stackPush()) {
            IntBuffer x0 = s.mallocInt(1), y0 = s.mallocInt(1), x1 = s.mallocInt(1), y1 = s.mallocInt(1);
            STBTruetype.stbtt_GetGlyphBitmapBoxSubpixel(info, g, e, e, decalage, 0, x0, y0, x1, y1);
            int w = x1.get(0) - x0.get(0), h = y1.get(0) - y0.get(0);
            if (w <= 0 || h <= 0) return new Lettre(null, 0, 0);
            ByteBuffer img = BufferUtils.createByteBuffer(w * h);
            STBTruetype.stbtt_MakeGlyphBitmapSubpixel(info, img, w, h, w, e, e, decalage, 0, g);
            Atlas.Zone z = atlas.place(w, h);
            for (int j = 0; j < z.h(); j++) for (int i = 0; i < z.w(); i++) atlas.a[(z.y() + j) * Atlas.T + z.x() + i] = img.get(j * w + i);
            return new Lettre(z, x0.get(0), y0.get(0));
        }
    }
}
