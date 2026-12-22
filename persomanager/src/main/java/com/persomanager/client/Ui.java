package com.persomanager.client;

import com.minephone.client.Hd;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.minephone.skills.client.HudDraw.*;

/** Composants des écrans de PersoManager, au style des menus, du HUD et des inventaires ({@code HudDraw}, police Outfit). */
final class Ui {
    private Ui() {}

    static final int ACCENT = OR, TEXT = BLANC, MUTED = GRIS, ERROR = ROUGE, FAINT = 0xFF6F7686;
    /** Rayon des panneaux, des boutons et des cases. */
    static final float PANEL_R = 9, BTN_R = 5.5f, CELL_R = 5;

    static Font font() { return Hd.menu(); }

    /** Fond de l'écran : le monde assombri. */
    static void backdrop(GuiGraphics g, int w, int h) { g.fillGradient(0, 0, w, h, 0xC4090C12, 0xE6090C12); }

    static void panel(GuiGraphics g, float x, float y, float w, float h) { plate(g, x, y, w, h, PANEL_R, 0.97f); }

    /** Encart clair dans un panneau. */
    static void card(GuiGraphics g, float x, float y, float w, float h, boolean hover) {
        round(g, x, y, w, h, CELL_R + 1, hover ? 0x2CFFFFFF : 0x16FFFFFF, hover ? 0x20FFFFFF : 0x0EFFFFFF);
    }

    /** Champ de saisie. */
    static void field(GuiGraphics g, float x, float y, float w, float h, boolean focus) {
        round(g, x - 0.5f, y - 0.5f, w + 1, h + 1, BTN_R + 0.5f, focus ? 0xC0E3AE4F : 0x30FFFFFF);
        round(g, x, y, w, h, BTN_R, 0xFF07090D);
    }

    /** Case : dorée si choisie, plus claire sous la souris. */
    static void cell(GuiGraphics g, float x, float y, float w, float h, boolean sel, boolean hover) {
        if (sel) chosen(g, x + 0.5f, y + 0.5f, w - 1, h - 1, CELL_R);
        else round(g, x, y, w, h, CELL_R, hover ? 0x3AFFFFFF : 0x1CFFFFFF, hover ? 0x2CFFFFFF : 0x12FFFFFF);
    }

    static void separator(GuiGraphics g, float x, float y, float w) { round(g, x, y, w, 0.8f, 0.4f, 0x20FFFFFF); }

    /** « Aucun » : cercle barré. */
    static void none(GuiGraphics g, float cx, float cy, float r) {
        ring(g, cx, cy, r, 1.1f, 1, MUTED);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-45));
        round(g, -r, -0.55f, r * 2, 1.1f, 0.5f, MUTED);
        g.pose().popPose();
    }

    /** Lumière derrière le personnage, comme dans l'inventaire : des cheveux ou une peau sombres se détachent aussi. */
    static void stage(GuiGraphics g, float x, float y, float w, float h, float feet, float size) {
        float cx = x + w / 2;
        round(g, x, y, w, h, 7, 0xFF4A4D58, 0xFF1B1F29);
        g.enableScissor(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
        glow(g, cx, feet - size * 1.05f, w * 0.52f, size * 1.1f, 0x90F2DDB8);
        glow(g, cx, feet, size * 0.6f, size * 0.13f, 0xB0000000);
        g.disableScissor();
    }

    /** Personnage dans son cadre (découpe active) : tourné ou zoomé, il n'est coupé par rien, et rien ne passe derrière lui ensuite. */
    static void entity(GuiGraphics g, int x, int y, int scale, org.joml.Quaternionf pose, org.joml.Quaternionf cam, net.minecraft.world.entity.LivingEntity e) {
        clearDepth(g);
        net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventory(g, x, y, scale, pose, cam, e);
        clearDepth(g);
    }

    /** Remet la profondeur à zéro dans la découpe en cours. */
    private static void clearDepth(GuiGraphics g) {
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        com.mojang.blaze3d.systems.RenderSystem.clear(256, net.minecraft.client.Minecraft.ON_OSX);
    }

    /** Raccourcit un texte avec « … » pour qu'il tienne dans {@code w} pixels. */
    static String fit(Font font, String s, int w) {
        if (w <= 0) return "";
        if (font.width(s) <= w) return s;
        return font.plainSubstrByWidth(s, Math.max(0, w - font.width("…"))) + "…";
    }

    /** Plus grande taille, entre {@code min} et {@code max}, où ces textes tiennent côte à côte dans {@code room} (la police change de taille par paliers). */
    static float shrink(float room, float max, float min, String... texts) {
        for (float k = max; k > min; k -= 0.05f) {
            float w = 0;
            for (String t : texts) w += width(t, k);
            if (w <= room) return k;
        }
        return min;
    }

    /** Texte sur une ligne, raccourci à la largeur {@code w}. */
    static void line(GuiGraphics g, String s, float x, float y, float w, float scale, int color, float align) {
        Font f = font();
        text(g, width(s, scale) <= w ? s : fit(f, s, (int) (w / Math.max(0.01f, width("0", scale) / f.width("0")))), x, y, scale, color, align);
    }

    /** Petit intitulé gris au-dessus d'un réglage. */
    static void label(GuiGraphics g, String s, float x, float y, float w) { line(g, s, x, y, w, 0.85f, MUTED, 0); }

    enum Style { NORMAL, ACCENT, TAB, CHIP, GHOST }

    /** Bouton. {@code selected} : onglet ou puce active. */
    static class Btn extends AbstractButton {
        private final Runnable action;
        private final Style style;
        private final BooleanSupplier selected;
        /** Taille du texte imposée (même taille pour toute une rangée) ; 0 = selon la place. */
        private float scale;

        Btn(int x, int y, int w, int h, String text, Style style, BooleanSupplier selected, Runnable action) {
            super(x, y, w, h, Component.literal(text));
            this.action = action;
            this.style = style;
            this.selected = selected == null ? () -> false : selected;
        }

        Btn scale(float s) { scale = s; return this; }

        @Override public void onPress() { action.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hov = isHoveredOrFocused() && active, sel = selected.getAsBoolean();
            float x = getX(), y = getY(), w = width, h = height, ty = y + (h - 7.5f) / 2;
            String s = getMessage().getString();
            int color = !active ? FAINT : hov ? 0xFFFFFFFF : BLANC;
            switch (style) {
                case ACCENT -> {
                    if (active) {
                        round(g, x - 1.5f, y - 1, w + 3, h + 3.5f, BTN_R + 1.5f, hov ? 0x50E3AE4F : 0x2CE3AE4F);
                        round(g, x, y, w, h, BTN_R, hov ? 0xFFFFD489 : OR_HAUT, hov ? 0xFFEDB658 : OR_BAS);
                        color = ENCRE;
                    } else round(g, x, y, w, h, BTN_R, 0x12FFFFFF);
                }
                case TAB -> {
                    if (sel || hov) round(g, x + 4, y, w - 8, h, BTN_R + 0.5f, sel ? 0x24FFFFFF : 0x16FFFFFF);
                    if (sel) round(g, x + 8.5f, y + h / 2 - 4, 2.4f, 8, 1.2f, OR_HAUT, OR_BAS);
                    float t = shrink(w - 20, 1, 0.75f, s);
                    line(g, s, x + (sel ? 15 : 10), ty + (1 - t) * 3.5f, w - 20, t, sel ? 0xFFFFFFFF : hov ? BLANC : 0xFFC9CCD3, 0);
                    return;
                }
                case CHIP -> {
                    if (sel) chosen(g, x + 0.5f, y + 0.5f, w - 1, h - 1, BTN_R);
                    else round(g, x, y, w, h, BTN_R, hov ? 0x34FFFFFF : 0x1AFFFFFF);
                    if (sel) color = OR_HAUT;
                }
                case GHOST -> {
                    round(g, x, y, w, h, BTN_R, !active ? 0x08FFFFFF : hov ? 0x2AFFFFFF : 0x10FFFFFF);
                    if (active && !hov) color = 0xFFC9CCD3;
                }
                default -> round(g, x, y, w, h, BTN_R, !active ? 0x0AFFFFFF : hov ? 0x38FFFFFF : 0x20FFFFFF);
            }
            float k = scale > 0 ? scale : shrink(w - 4, 1, 0.75f, s); // un peu plus petit avant d'être coupé
            line(g, s, x + w / 2, ty + (1 - k) * 3.5f, w - 4, k, color, 0.5f);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** Curseur : libellé à gauche, valeur dorée à droite, bouton rond. */
    static class Slider extends AbstractSliderButton {
        private final String label;
        private final float min, max;
        private final Consumer<Float> onChange;
        private final Function<Float, String> fmt;

        Slider(int x, int y, int w, String label, float min, float max, float value, Consumer<Float> onChange, Function<Float, String> fmt) {
            super(x, y, w, 22, Component.empty(), (Mth.clamp(value, min, max) - min) / (max - min));
            this.label = label; this.min = min; this.max = max; this.onChange = onChange; this.fmt = fmt;
        }

        float real() { return min + (float) value * (max - min); }

        void set(float v) { value = (Mth.clamp(v, min, max) - min) / (max - min); }

        @Override protected void updateMessage() {}
        @Override protected void applyValue() { onChange.accept(real()); }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            float x = getX(), y = getY(), w = width, ty = y + 14, kx = x + 4 + (float) value * (w - 8);
            boolean hov = isHoveredOrFocused();
            String v = fmt.apply(real());
            line(g, label, x, y, w - width(v, 1) - 6, 1, hov ? 0xFFFFFFFF : 0xFFC9CCD3, 0);
            text(g, v, x + w, y, 1, OR, 1);
            round(g, x, ty, w, 3, 1.5f, 0x2CFFFFFF);
            round(g, x, ty, kx - x, 3, 1.5f, OR_HAUT, OR_BAS);
            if (hov) disc(g, kx, ty + 1.5f, 6, 0x30E3AE4F);
            disc(g, kx, ty + 1.5f, 4, hov ? 0xFFFFFFFF : BLANC);
        }
    }
}
