package com.persomanager.client;

import net.minecraft.client.Minecraft;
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

/** Petits composants "plats" pour l'éditeur de personnage. */
final class Ui {
    private Ui() {}

    static final int BG = 0xF00E1015, PANEL = 0xE0181B22, CARD = 0xFF20242D, BORDER = 0xFF2E3440;
    static final int ACCENT = 0xFFE3AE4F, ACCENT_DARK = 0xFFB8862F, TEXT = 0xFFF2F2F2, MUTED = 0xFF8C93A3, ERROR = 0xFFFF6B6B;

    static void frame(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, border);
        g.fill(x, y, x + 1, y + h, border);
        g.fill(x + w - 1, y, x + w, y + h, border);
    }

    /** Raccourcit un texte avec « … » pour qu'il tienne dans {@code w} pixels. */
    static String fit(Font font, String s, int w) {
        if (w <= 0) return "";
        if (font.width(s) <= w) return s;
        return font.plainSubstrByWidth(s, Math.max(0, w - font.width("…"))) + "…";
    }

    static void label(GuiGraphics g, String s, int x, int y) {
        g.drawString(Minecraft.getInstance().font, s.toUpperCase(), x, y, MUTED, false);
    }

    static void title(GuiGraphics g, String s, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(Minecraft.getInstance().font, s, 0, 0, color, true);
        g.pose().popPose();
    }

    enum Style { NORMAL, ACCENT, TAB, CHIP, GHOST }

    /** Bouton plat. {@code selected} : onglet ou puce active. */
    static class Btn extends AbstractButton {
        private final Runnable action;
        private final Style style;
        private final BooleanSupplier selected;

        Btn(int x, int y, int w, int h, String text, Style style, BooleanSupplier selected, Runnable action) {
            super(x, y, w, h, Component.literal(text));
            this.action = action;
            this.style = style;
            this.selected = selected == null ? () -> false : selected;
        }

        @Override public void onPress() { action.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            Font font = Minecraft.getInstance().font;
            boolean hov = isHoveredOrFocused() && active, sel = selected.getAsBoolean();
            int x = getX(), y = getY(), w = width, h = height;
            int textColor = active ? TEXT : MUTED;
            switch (style) {
                case ACCENT -> {
                    g.fill(x, y, x + w, y + h, hov ? 0xFFF0C26A : ACCENT);
                    g.fill(x, y + h - 2, x + w, y + h, ACCENT_DARK);
                    textColor = 0xFF1A1408;
                }
                case TAB -> {
                    if (sel) {
                        g.fill(x, y, x + w, y + h, 0x40E3AE4F);
                        g.fill(x, y, x + 2, y + h, ACCENT);
                    } else if (hov) g.fill(x, y, x + w, y + h, 0x20FFFFFF);
                    textColor = sel ? ACCENT : hov ? TEXT : 0xFFB9BFCC;
                    g.drawString(font, fit(font, getMessage().getString(), w - 14), x + 10, y + (h - 8) / 2, textColor, false);
                    return;
                }
                case CHIP -> {
                    frame(g, x, y, w, h, sel ? 0x50E3AE4F : hov ? 0xFF2A2F3A : CARD, sel ? ACCENT : BORDER);
                    textColor = sel ? ACCENT : textColor;
                }
                case GHOST -> frame(g, x, y, w, h, hov ? 0xFF2A2F3A : 0x00000000, hov ? MUTED : BORDER);
                default -> frame(g, x, y, w, h, hov ? 0xFF2C323E : CARD, hov ? MUTED : BORDER);
            }
            g.drawCenteredString(font, fit(font, getMessage().getString(), w - 6), x + w / 2, y + (h - 8) / 2, textColor);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** Curseur plat : libellé à gauche, valeur à droite, piste dorée. */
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
            Font font = Minecraft.getInstance().font;
            int x = getX(), y = getY(), w = width;
            String v = fmt.apply(real());
            g.drawString(font, fit(font, label, w - font.width(v) - 6), x, y, isHoveredOrFocused() ? TEXT : 0xFFC9CED8, false);
            g.drawString(font, v, x + w - font.width(v), y, ACCENT, false);
            int ty = y + 14;
            g.fill(x, ty, x + w, ty + 3, BORDER);
            int kx = x + (int) (value * (w - 6));
            g.fill(x, ty, kx + 3, ty + 3, ACCENT_DARK);
            g.fill(kx, ty - 3, kx + 6, ty + 6, isHoveredOrFocused() ? 0xFFFFFFFF : ACCENT);
        }
    }
}
