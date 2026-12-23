package com.electricity.client;

import com.electricity.block.LampBlockEntity;
import com.electricity.item.Bulb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Réglage d'un luminaire : marche, ampoule, intensité, blanc ou couleur. */
public final class LampScreen extends Board {
    static final int[] SWATCHES = {0xFF3B30, 0xFF8A1E, 0xFFD60A, 0x34E05A, 0x22D3EE, 0x2F6BFF, 0xA24BFF, 0xFF4FB0};
    private final BlockPos pos;
    private CompoundTag wait;
    private long sent;
    private Boolean colors;

    LampScreen(BlockPos pos) {
        super("gui.electricity.lamp", 300, 216);
        this.pos = pos;
    }

    private static String tr(String k, Object... a) { return I18n.get("gui.electricity." + k, a); }

    private void set(CompoundTag t) {
        t.putLong("pos", pos.asLong());
        ElectricityClient.send("lamp", t);
    }

    /** Valeur d'un curseur : envoyée au plus 8 fois par seconde, et au relâchement. */
    private void later(String k, int v) {
        if (wait == null) wait = new CompoundTag();
        if (k.equals("rgb")) wait.remove("k");
        if (k.equals("k")) wait.remove("rgb");
        wait.putInt(k, v);
        if (System.currentTimeMillis() - sent > 125) dropped();
    }

    @Override
    protected void dropped() {
        if (wait == null) return;
        sent = System.currentTimeMillis();
        set(wait);
        wait = null;
    }

    private static CompoundTag one(String k, boolean v) {
        CompoundTag t = new CompoundTag();
        t.putBoolean(k, v);
        return t;
    }

    private static CompoundTag one(String k, String v) {
        CompoundTag t = new CompoundTag();
        t.putString(k, v);
        return t;
    }

    @Override
    protected void paint(GuiGraphics g, float mx, float my) {
        if (!(Minecraft.getInstance().level.getBlockEntity(pos) instanceof LampBlockEntity l)) {
            onClose();
            return;
        }
        if (colors == null) colors = l.colored;
        Paint.round(g, 0, 0, 300, 216, 12, 0xF51B1E24);
        // Aperçu
        Paint.round(g, 8, 8, 104, 200, 9, 0xFF23272F);
        int c = l.color();
        if (l.lit()) for (int i = 6; i > 0; i--) Paint.round(g, 60 - i * 7.5F, 62 - i * 7.5F, i * 15, i * 15, i * 7.5F, (int) (20 * l.power() + 4) << 24 | c);
        g.pose().pushPose();
        g.pose().translate(20, 22, 0);
        g.pose().scale(5, 5, 1);
        g.renderItem(l.getBlockState().getBlock().asItem().getDefaultInstance(), 0, 0);
        g.pose().popPose();
        Paint.fit(g, l.bulb == Bulb.NONE ? tr("no_bulb") : I18n.get("item.electricity." + l.bulb.id), 60, 116, 0.8F, 94, INK, 1);
        Paint.fit(g, l.bulb == Bulb.NONE ? tr("screw") : String.format("%d V   %.0f W", l.volts, l.live() ? l.watts() : 0), 60, 127, 0.78F, 94, SOFT, 1);
        if (l.bulb.smart) Paint.fit(g, l.box == 0 ? tr("wifi_off") : tr("wifi_on"), 60, 138, 0.72F, 94, l.box == 0 ? SOFT : GOOD, 1);
        if (l.cinema != null) Paint.fit(g, tr("cinema", Math.round(l.dim * 100)), 60, 149, 0.72F, 94, ACCENT, 1);
        if (l.bulb != Bulb.NONE && !l.style().strip()) button(g, tr("unscrew"), 16, 184, 88, 16, FIELD, in(mx, my, 16, 184, 88, 16), () -> set(one("op", "out")));

        float x = 122, w = 170;
        field(g, "name", l.name, l.getBlockState().getBlock().getName().getString(), x, 10, w - 38, 17, 24, s -> set(one("name", s)));
        toggle(g, x + w - 29, 10.5F, l.on, () -> set(one("on", !l.on)));
        String state = l.bulb == Bulb.NONE ? tr("no_bulb") : l.volts < 160 ? tr("no_power") : l.on ? tr("lit") : tr("unlit");
        Paint.fit(g, state, x + 2, 32, 0.82F, w - 4, l.volts < 160 ? WARN : SOFT, 0);
        if (!l.bulb.smart) {
            Paint.fit(g, l.bulb == Bulb.NONE ? tr("hint_bulb") : tr("hint_halogen", l.bulb.kelvin), x + 2, 70, 0.85F, w - 4, SOFT, 0);
            if (l.bulb != Bulb.NONE) Paint.fit(g, tr("hint_led"), x + 2, 82, 0.85F, w - 4, SOFT, 0);
            return;
        }
        int bri = wait != null && wait.contains("bri") ? wait.getInt("bri") : l.bri;
        Paint.text(g, tr("brightness"), x + 2, 45, 0.82F, SOFT, 0);
        Paint.text(g, bri + " %", x + w, 45, 0.82F, INK, 2);
        slider(g, x, 55, w, (bri - 1) / 99F, v -> later("bri", Math.round(1 + v * 99)), c);
        // Fondus
        for (int i = 0; i < 2; i++) {
            String key = i == 0 ? "fi" : "fo";
            int v = wait != null && wait.contains(key) ? wait.getInt(key) : i == 0 ? l.fadeIn : l.fadeOut;
            float bx = x + i * (w / 2 + 3), bw = w / 2 - 3;
            Paint.text(g, tr(i == 0 ? "fade_in" : "fade_out"), bx + 2, 181, 0.78F, SOFT, 0);
            Paint.text(g, seconds(v), bx + bw, 181, 0.78F, INK, 2);
            slider(g, bx, 191, bw, (float) Math.sqrt(v / (float) LampBlockEntity.MAX_FADE), s -> later(key, fade(s)));
        }
        // Blanc ou couleur
        for (int i = 0; i < 2; i++) {
            boolean sel = colors == (i == 1);
            float bx = x + i * w / 2;
            boolean col = i == 1;
            Paint.round(g, bx + 1, 73, w / 2 - 2, 15, 5, sel ? ACCENT : FIELD);
            Paint.text(g, tr(i == 0 ? "white" : "color"), bx + w / 4, 76.5F, 0.85F, sel ? INK : SOFT, 1);
            hit(bx, 73, w / 2, 15, () -> colors = col);
        }
        if (!colors) {
            int k = wait != null && wait.contains("k") ? wait.getInt("k") : l.kelvin;
            Paint.text(g, k + " K", x + w / 2, 96, 1.1F, INK, 1);
            slider(g, x, 112, w, (k - LampBlockEntity.MIN_K) / (float) (LampBlockEntity.MAX_K - LampBlockEntity.MIN_K), v -> later("k", Math.round((LampBlockEntity.MIN_K + v * (LampBlockEntity.MAX_K - LampBlockEntity.MIN_K)) / 50) * 50), Bulb.white(2000), Bulb.white(2700), Bulb.white(4000), Bulb.white(6500));
            int[] ks = {2200, 2700, 4000, 6500};
            for (int i = 0; i < 4; i++) {
                int kk = ks[i];
                float bx = x + i * w / 4;
                Paint.round(g, bx + 1, 132, w / 4 - 2, 24, 6, 0xFF000000 | Bulb.white(kk));
                Paint.text(g, tr("white." + i), bx + w / 8, 139.5F, 0.72F, 0xFF20242B, 1);
                hit(bx, 132, w / 4, 24, () -> { later("k", kk); dropped(); });
            }
        } else {
            float r = 38, cx = x + r + 2, cy = 134;
            Paint.image(g, "wheel", cx - r, cy - r, 2 * r, 2 * r, 0xFFFFFFFF);
            int rgb = wait != null && wait.contains("rgb") ? wait.getInt("rgb") : l.rgb;
            float[] h = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
            float px = cx + (float) Math.cos(h[0] * 2 * Math.PI) * h[1] * r, py = cy + (float) Math.sin(h[0] * 2 * Math.PI) * h[1] * r;
            Paint.round(g, px - 5, py - 5, 10, 10, 5, 0xFFFFFFFF);
            Paint.round(g, px - 3.6F, py - 3.6F, 7.2F, 7.2F, 3.6F, 0xFF000000 | rgb);
            slide(cx - r, cy - r, 2 * r, 2 * r, p -> later("rgb", wheel(p)));
            for (int i = 0; i < 8; i++) {
                int s = SWATCHES[i];
                float bx = x + 88 + i % 4 * 21, by = 112 + i / 4 * 22;
                Paint.round(g, bx, by, 18, 18, 9, 0xFF000000 | s);
                hit(bx, by, 18, 18, () -> { later("rgb", s); dropped(); });
            }
        }
    }

    /** Curseur (0..1) vers une durée en ticks : précis sur les fondus courts, 20 s au bout. */
    public static int fade(float v) { return Math.round(LampBlockEntity.MAX_FADE * v * v / 2) * 2; }

    public static String seconds(int ticks) { return ticks == 0 ? I18n.get("gui.electricity.instant") : I18n.get("gui.electricity.seconds", String.format(ticks < 200 ? "%.1f" : "%.0f", ticks / 20F)); }

    /** Couleur sous un point de la roue (0..1 dans son carré). */
    public static int wheel(float[] p) {
        double dx = p[0] * 2 - 1, dy = p[1] * 2 - 1;
        return java.awt.Color.HSBtoRGB((float) (Math.atan2(dy, dx) / (2 * Math.PI)), (float) Math.min(1, Math.hypot(dx, dy)), 1) & 0xFFFFFF;
    }
}
