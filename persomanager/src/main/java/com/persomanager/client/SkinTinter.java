package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.persomanager.CharacterData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Génère le skin final du personnage : tête de son skin (recolorée) ou visage entièrement personnalisé,
 * puis corps de la couleur de peau avec sous-vêtements. Une texture par joueur, recréée en arrière-plan quand l'apparence change.
 */
public final class SkinTinter {
    private static final class Entry {
        String key;
        final ResourceLocation tinted;
        boolean fine;
        long used = System.currentTimeMillis();

        Entry(String key, ResourceLocation tinted, boolean fine) { this.key = key; this.tinted = tinted; this.fine = fine; }
    }

    /** Distance (blocs) en dessous de laquelle le visage est dessiné en fin. */
    private static final double NEAR = 16;
    private static final java.util.Set<Id> PENDING = new java.util.HashSet<>();
    /** Un seul fil d'arrière-plan : les changements et le passage en fin ne bloquent pas l'image (seule la toute première version simple est dessinée tout de suite). */
    private static final java.util.concurrent.Executor PAINTER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PersoManager-visages");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    private static long nextSweep;
    /** Change à chaque déconnexion : un dessin lancé avant est alors jeté. */
    private static int session;

    static final int DEFAULT_TONE = 0xE0AC8A;
    /** Relief des muscles repeint par paliers : la texture n'est refaite que lorsqu'une zone en change. */
    private static final int MUSCLE_STEPS = 8;
    /** Deux textures par joueur au plus : avec et sans sous-vêtements peints (le téléphone lit la première, le corps la seconde). */
    private record Id(UUID player, int base) {}
    private static final Map<Id, Entry> CACHE = new HashMap<>();
    private static int counter;

    private SkinTinter() {}

    /**
     * Quand le joueur porte de vrais sous-vêtements, on ne peint plus ceux du corps généré : ils dépasseraient
     * sous une pièce plus petite. Sans sous-vêtement porté, ceux du corps restent, sauf si le joueur les a retirés à l'armoire :
     * le corps est alors lisse, sans aucun détail.
     */
    public static CharacterData bare(net.minecraft.world.entity.player.Player p, CharacterData d) {
        if (d.base != 1 || !d.bare && ClothingLayer.tops(p, d)[com.persomanager.clothing.Layers.UNDER_BOTTOM].isEmpty()) return d;
        CharacterData c = d.copy();
        c.base = 2;
        return c;
    }

    /** @return la texture générée, ou null si le skin d'origine n'est pas encore lisible. {@code near} : vu de près, visage deux fois plus fin. */
    public static ResourceLocation get(UUID player, ResourceLocation skin, CharacterData d, boolean slim, boolean near) {
        return get(player, skin, d, slim, Morph.muscles(player, d), near);
    }

    /** Assez près de la caméra pour voir le détail du visage. */
    static boolean near(net.minecraft.world.entity.Entity e) {
        return e.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < NEAR * NEAR;
    }

    /** @param m muscles fournis par l'appelant (écran titre : ceux de l'instantané) */
    static ResourceLocation get(UUID player, ResourceLocation skin, CharacterData d, boolean slim, BodyShape m, boolean near) {
        BodyShape relief = new BodyShape(step(m.arms), step(m.shoulders), step(m.pecs), step(m.back), step(m.legs), 0, d.bust, d.female(), 0);
        StringBuilder k = new StringBuilder(d.headMode == 0 ? skin.toString() : "").append('|').append(d.looksKey()).append('|').append(slim);
        if (relief.arms + relief.shoulders + relief.pecs + relief.back + relief.legs > 0)
            for (int zone = BodyShape.BODY; zone <= BodyShape.LEFT_LEG; zone++) k.append('|').append(relief.key(zone));
        String key = k.toString();
        Id id = new Id(player, d.base);
        Entry e = CACHE.get(id);
        long now = System.currentTimeMillis();
        sweep(now);
        if (e != null) e.used = now;
        if (e != null && e.key.equals(key) && (e.fine || !near || d.headMode == 0)) return e.tinted;

        if (e == null || d.headMode == 0) { // première fois : tout de suite, en version simple
            NativeImage src = d.headMode == 0 ? download(skin) : null;
            if (d.headMode == 0 && src == null) return null;
            return install(id, key, false, SkinTexture.levels(paint(src, d, slim, relief, 1)));
        }
        if (PENDING.add(id)) { // ensuite : dessinée en arrière-plan, l'ancienne reste affichée en attendant
            CharacterData c = d.copy(); // l'écran de création modifie l'original pendant ce temps
            c.bodyTex = d.bodyTex; c.underwearColor = d.underwearColor;
            int age = session;
            PAINTER.execute(() -> {
                NativeImage[] img = null;
                try { img = SkinTexture.levels(paint(null, c, slim, relief, near ? 2 : 1)); } catch (Throwable t) { com.mojang.logging.LogUtils.getLogger().warn("Texture de personnage impossible", t); }
                NativeImage[] done = img;
                Minecraft.getInstance().tell(() -> { // entre deux images : aucune texture en cours d'utilisation n'est libérée
                    PENDING.remove(id);
                    Entry old = CACHE.get(id);
                    if (done != null && age == session && old != null) install(id, key, near, done);
                    else {
                        if (done != null) for (NativeImage i : done) i.close();
                        else if (old != null) { old.key = key; old.fine = true; } // ne pas réessayer sans fin
                    }
                });
            });
        }
        return e.tinted;
    }

    private static ResourceLocation install(Id id, String key, boolean fine, NativeImage[] levels) {
        Minecraft mc = Minecraft.getInstance();
        Entry old = CACHE.get(id);
        ResourceLocation rl = new ResourceLocation("persomanager", "tinted_skin/" + (counter++));
        mc.getTextureManager().register(rl, new SkinTexture(levels));
        for (NativeImage i : levels) i.close();
        CACHE.put(id, new Entry(key, rl, fine));
        if (old != null) mc.getTextureManager().release(old.tinted);
        return rl;
    }

    /** Dessine la texture entière ; {@code q} : finesse du visage (1 = 256x256, 2 = 512x512). Une seule à la fois, sur n'importe quel fil. */
    static synchronized NativeImage paint(NativeImage src, CharacterData d, boolean slim, BodyShape relief, int q) {
        NativeImage img;
        if (d.headMode == 0) {
            img = to64(src);
            if (d.hairColor != -1) recolorHair(img, d.hairColor);
            BodyBase.apply(img, d.base == 1, d.female(), slim, -1);
            if (d.skinColor != 0xFFFFFF) recolor(img, d.skinColor);
        } else {
            img = new NativeImage(64, 64, true);
            img.fillRect(0, 0, 64, 64, 0);
            int tone = d.skinColor == 0xFFFFFF ? DEFAULT_TONE : d.skinColor;
            FaceBuilder.paint(img, d, tone);
            BodyBase.UNDERWEAR = BodyBase.BRA = d.underwearColor >= 0 ? d.underwearColor : BodyBase.DEFAULT_UW;
            BodyBase.apply(img, d.base == 1, d.female(), slim, tone);
            BodyBase.UNDERWEAR = BodyBase.BRA = BodyBase.DEFAULT_UW;
            if (!d.bodyTex.isEmpty()) pasteBody(img, d.bodyTex, tone);
            NativeImage hd = FaceHD.upscale(img, d, tone, q);
            img.close();
            img = hd;
        }

        NativeImage out = img;
        BodyPaint.relief(relief, slim, img.getWidth() / 64, (x, y, light) -> {
            int c = out.getPixelRGBA(x, y);
            out.setPixelRGBA(x, y, (c & 0xFF000000) | (clamp(((c >> 16) & 255) / 255f * light) << 16) | (clamp(((c >> 8) & 255) / 255f * light) << 8) | clamp((c & 255) / 255f * light));
        });
        return img;
    }

    /** Libère les textures des personnages qu'on n'a pas vus depuis une minute. */
    private static void sweep(long now) {
        if (now < nextSweep) return;
        nextSweep = now + 10_000;
        Minecraft.getInstance().tell(() -> drop(e -> now - e.getValue().used > 60_000));
    }

    /** Libère les vignettes de l'écran de création (elles ne servent qu'à lui). */
    static void clearPreviews() { Minecraft.getInstance().tell(() -> drop(e -> e.getKey().player.getMostSignificantBits() == HeadPreview.SLOTS)); }

    private static void drop(java.util.function.Predicate<Map.Entry<Id, Entry>> old) {
        CACHE.entrySet().removeIf(e -> {
            if (!old.test(e)) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue().tinted);
            return true;
        });
    }

    private static float step(float v) { return Math.round(v * MUSCLE_STEPS) / (float) MUSCLE_STEPS; }

    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Entry e : CACHE.values()) mc.getTextureManager().release(e.tinted);
        CACHE.clear();
        session++;
    }

    /** Reprend tout le corps (tronc, bras, jambes et leurs couches) d'une texture 64x64, la peau visible passée au teint du visage. */
    private static void pasteBody(NativeImage img, String tex, int tone) {
        try (var in = Minecraft.getInstance().getResourceManager().open(new ResourceLocation(tex));
             NativeImage src = NativeImage.read(in)) {
            if (src.getWidth() != 64 || src.getHeight() != 64) return;
            float tr = ((tone >> 16) & 255) / 255f, tg = ((tone >> 8) & 255) / 255f, tb = (tone & 255) / 255f;
            float ref = 0.62f;
            for (int y = 16; y < 64; y++) for (int x = 0; x < 64; x++) {
                int c = src.getPixelRGBA(x, y);
                float r = (c & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = ((c >> 16) & 255) / 255f;
                if ((c >>> 24) > 16 && isSkin(r, g, b)) {
                    float k = lum(r, g, b) / ref;
                    c = (c & 0xFF000000) | (clamp(tb * k) << 16) | (clamp(tg * k) << 8) | clamp(tr * k);
                }
                img.setPixelRGBA(x, y, c);
            }
        } catch (Exception ignored) {
            // texture absente : on garde le corps généré
        }
    }

    /** Anciens skins 64x32 : on recopie dans une texture 64x64. */
    private static NativeImage to64(NativeImage src) {
        if (src.getHeight() * 2 != src.getWidth()) return src;
        NativeImage n = new NativeImage(src.getWidth(), src.getWidth(), true);
        n.fillRect(0, 0, n.getWidth(), n.getHeight(), 0);
        for (int y = 0; y < src.getHeight(); y++) for (int x = 0; x < src.getWidth(); x++) n.setPixelRGBA(x, y, src.getPixelRGBA(x, y));
        src.close();
        return n;
    }

    private static NativeImage download(ResourceLocation skin) {
        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin, null);
        if (tex == null) return null;
        RenderSystem.bindTexture(tex.getId());
        int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (w <= 0 || h <= 0) return null;
        NativeImage img = new NativeImage(w, h, false);
        img.downloadTexture(0, false);
        return img;
    }

    /** Détecte les pixels de peau (teintes chair) et les remplace par la couleur choisie en gardant les ombres. */
    private static void recolor(NativeImage img, int color) {
        float tr = ((color >> 16) & 255) / 255f, tg = ((color >> 8) & 255) / 255f, tb = (color & 255) / 255f;
        int w = img.getWidth(), h = img.getHeight();
        boolean[] skin = new boolean[w * h];
        double lumSum = 0;
        int n = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = img.getPixelRGBA(x, y); // ABGR
            if ((c >>> 24) < 16) continue;
            float r = (c & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = ((c >> 16) & 255) / 255f;
            if (isSkin(r, g, b)) {
                skin[y * w + x] = true;
                lumSum += lum(r, g, b);
                n++;
            }
        }
        if (n == 0) return;
        float ref = (float) (lumSum / n);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!skin[y * w + x]) continue;
            int c = img.getPixelRGBA(x, y);
            float r = (c & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = ((c >> 16) & 255) / 255f;
            float k = lum(r, g, b) / ref; // garde le relief/ombrage du skin d'origine
            int nr = clamp(tr * k), ng = clamp(tg * k), nb = clamp(tb * k);
            img.setPixelRGBA(x, y, (c & 0xFF000000) | (nb << 16) | (ng << 8) | nr);
        }
    }

    /**
     * Cheveux = pixels non "chair" du dessus et du haut de la tête (dos complet, côtés sur 4 rangées,
     * front sur 2) et de toute la couche chapeau. Recolorés en gardant les mèches et ombres.
     */
    private static void recolorHair(NativeImage img, int color) {
        int s = img.getWidth() / 64;
        int[][] zones = {{8, 0, 8, 8}, {24, 8, 8, 8}, {0, 8, 8, 4}, {16, 8, 8, 4}, {8, 8, 8, 2}, {32, 0, 32, 16}};
        List<int[]> px = new ArrayList<>();
        double lumSum = 0;
        for (int[] z : zones)
            for (int y = z[1] * s; y < (z[1] + z[3]) * s; y++) for (int x = z[0] * s; x < (z[0] + z[2]) * s; x++) {
                int c = img.getPixelRGBA(x, y);
                if ((c >>> 24) < 16) continue;
                float r = (c & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = ((c >> 16) & 255) / 255f;
                if (isSkin(r, g, b)) continue;
                px.add(new int[]{x, y});
                lumSum += lum(r, g, b);
            }
        if (px.isEmpty()) return;
        float ref = Math.max(0.05f, (float) (lumSum / px.size()));
        float tr = ((color >> 16) & 255) / 255f, tg = ((color >> 8) & 255) / 255f, tb = (color & 255) / 255f;
        for (int[] p : px) {
            int c = img.getPixelRGBA(p[0], p[1]);
            float r = (c & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = ((c >> 16) & 255) / 255f;
            float k = 0.55f + 0.45f * Math.min(1.8f, lum(r, g, b) / ref); // relief adouci
            img.setPixelRGBA(p[0], p[1], (c & 0xFF000000) | (clamp(tb * k) << 16) | (clamp(tg * k) << 8) | clamp(tr * k));
        }
    }

    static boolean isSkin(float r, float g, float b) {
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max < 0.2f || max != r) return false;       // trop sombre, ou rouge pas dominant
        float sat = (max - min) / max;
        if (sat < 0.12f || sat > 0.75f) return false;    // gris ou couleurs vives (vêtements)
        float hue = 60f * (g - b) / (max - min);          // rouge dominant -> -60..60
        return hue >= 8f && hue <= 50f && g >= b;        // orangé/chair
    }

    private static float lum(float r, float g, float b) { return 0.299f * r + 0.587f * g + 0.114f * b; }
    private static int clamp(float v) { return Math.max(0, Math.min(255, Math.round(v * 255))); }
}
