package com.minephone.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Pictogrammes et icônes d'applis du téléphone : planches lisses, en deux finesses selon la taille à l'écran. */
public final class Icons {
    private static final ResourceLocation GLYPHS = tex("phone_icons"), GLYPHS_S = tex("phone_icons_small"),
            APPS = tex("app_icons"), APPS_S = tex("app_icons_small");
    private static final Map<String, Integer> GLYPH = index("clock person people keypad phone hangup video message camera photo search plus close check right left down up trash compose pencil gear wifi bluetooth plane signal bell bell_off moon sun wallpaper access lock unlock sim bag game grid star heart heart_fill comment send bookmark bookmark_fill home pin nav car walk mic mic_off speaker speaker_off flip bolt play pause next prev music mail doc link coin card transfer refresh info globe text calendar list flame ghost hourglass smile eye eye_off key reply download upload more flag briefcase building backspace keyboard vibrate contrast expand torch arrow_out arrow_in minus qr trophy cart gift alert droplet filter stop record pinned cloud rain snow storm fuel stop_sign "), APP = index("messages phone internet camera photos settings store calculator lumi torch torch_on notes minechats minegram ytmusic mail creditcraft minetravail minebusiness youtube serpent aligne4 ultimo croixronds fusion envol calendrier chrome sante meteo gps boussole ants tiktok default minecine ");

    /** Applis dont l'icône a sa propre image (planche pleine) : app_&lt;nom&gt;.png et app_&lt;nom&gt;_small.png. */
    private static final java.util.Set<String> SEULES = java.util.Set.of("urgences", "immobilier", "police", "taxi", "livraison", "auto", "journal", "bugs", "conso", "sonnette");

    private Icons() {}

    private static ResourceLocation tex(String n) {
        return new ResourceLocation("multimedia", "textures/gui/" + n + ".png");
    }

    private static Map<String, Integer> index(String names) {
        Map<String, Integer> m = new HashMap<>();
        for (String s : names.trim().split(" ")) m.put(s, m.size());
        return m;
    }

    private static float pixels(GuiGraphics g, float size) {
        return (float) (size * Math.abs(g.pose().last().pose().m00()) * Minecraft.getInstance().getWindow().getGuiScale());
    }

    private static void blit(GuiGraphics g, ResourceLocation t, int cell, int cols, int i, float x, float y, float size, int color) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / cell, size / cell, 1);
        g.blit(t, 0, 0, i % cols * cell, i / cols * cell, cell, cell, cell * cols, cell * cols);
        g.pose().popPose();
        g.setColor(1, 1, 1, 1);
    }

    /** Pictogramme teinté, centré en (cx, cy). */
    public static void draw(GuiGraphics g, String name, float cx, float cy, float size, int color) {
        Integer i = GLYPH.get(name);
        if (i == null || color >>> 24 == 0) return;
        boolean small = pixels(g, size) < 36;
        blit(g, small ? GLYPHS_S : GLYPHS, small ? 28 : 64, 12, i, cx - size / 2, cy - size / 2, size, color);
    }

    /** Icône d'appli ; false si elle n'a pas de dessin. */
    static boolean app(GuiGraphics g, String id, float x, float y, float size) {
        Integer i = APP.get(id);
        boolean small = pixels(g, size) < 52;
        if (SEULES.contains(id)) {
            blit(g, tex("app_" + id + (small ? "_small" : "")), small ? 40 : 96, 1, 0, x, y, size, 0xFFFFFFFF);
            return true;
        }
        if (i == null) return false;
        blit(g, small ? APPS_S : APPS, small ? 40 : 96, 6, i, x, y, size, 0xFFFFFFFF);
        return true;
    }
}
