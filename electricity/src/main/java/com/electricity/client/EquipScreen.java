package com.electricity.client;

import com.electricity.grid.Panel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Poste électrique ou tableau général : nom, disjoncteur général, puissance, arrivée et ce qu'il alimente. */
final class EquipScreen extends Board {
    private static final int ROWS = 7;
    final long pos;
    private CompoundTag t;
    private int scroll;

    EquipScreen(CompoundTag t) {
        super(t.getString("kind").equals("POSTE") ? "block.electricity.substation" : "block.electricity.main_switchboard", 384, 212);
        this.t = t;
        pos = t.getLong("pos");
    }

    void update(CompoundTag t) { this.t = t; }

    private static String tr(String k, Object... a) { return PanelScreen.tr(k, a); }

    private void send(String op, Tag v) {
        CompoundTag m = new CompoundTag();
        m.putLong("pos", pos);
        m.putString("op", op);
        m.putInt("c", -1);
        if (v != null) m.put("v", v);
        ElectricityClient.send("panel", m);
    }

    @Override
    protected void paint(GuiGraphics g, float mx, float my) {
        boolean poste = t.getString("kind").equals("POSTE"), on = t.getCompound("main").getBoolean("on"), tripped = t.getCompound("main").getBoolean("tr");
        CompoundTag main = t.getCompound("main");
        float w = 196, x = 12;
        Paint.round(g, 0, 0, 220, 212, 11, CARD);
        BlockPos p = BlockPos.of(pos);
        Paint.fit(g, title.getString(), x, 10, 1.15F, w, INK, 0);
        Paint.text(g, p.getX() + ", " + p.getY() + ", " + p.getZ(), x, 23, 0.8F, SOFT, 0);
        field(g, "title", t.getString("name"), tr(poste ? "name_post" : "name_board"), x, 35, w, 17, 32, s -> send("title", StringTag.valueOf(s)));

        double load = t.getDouble("load"), max = t.getDouble("avail"), volts = t.getDouble("volts");
        Paint.text(g, PanelScreen.watts(load), x, 60, 1.7F, INK, 0);
        Paint.text(g, "/ " + tr("available", PanelScreen.watts(max)), x + Paint.width(PanelScreen.watts(load), 1.7F) + 5, 67, 0.9F, SOFT, 0);
        Paint.text(g, Math.round(volts) + " V", x + w, 60, 1.1F, volts < 1 ? SOFT : volts < 200 ? BAD : GOOD, 2);
        float k = max <= 0 ? 0 : (float) Math.min(1, load / max);
        Paint.round(g, x, 80, w, 5, 2.5F, FIELD);
        if (k > 0.01F) Paint.round(g, x, 80, Math.max(5, w * k), 5, 2.5F, k > 0.98F ? BAD : k > 0.8F ? WARN : GOOD);
        String up = t.getString("up");
        String state = tripped ? tr("equip_tripped") : !on ? tr("equip_off") : volts < 1 ? tr(t.getBoolean("fed") ? "no_power_grid" : "no_supply")
                : up.isEmpty() ? tr("total", PanelScreen.kwh(t.getDouble("wh"))) : tr("fed_by", up) + " · " + PanelScreen.kwh(t.getDouble("wh"));
        Paint.fit(g, state, x, 90, 0.8F, w, tripped || !on || volts < 1 ? BAD : SOFT, 0);

        button(g, tr(on ? "cut_power" : "restore_power"), x, 103, w, 20, on ? 0xFFB3322A : 0xFF23894B, in(mx, my, x, 103, w, 20), () -> send("toggle", null));

        int[] ratings = poste ? Panel.POSTE_RATINGS : Panel.TGBT_RATINGS;
        Paint.text(g, tr("main_rating", PanelScreen.watts(main.getInt("a") * 230.0)), x, 130, 0.8F, SOFT, 0);
        for (int i = 0; i < ratings.length; i++) {
            int a = ratings[i];
            float cw = w / ratings.length;
            boolean sel = a == main.getInt("a");
            Paint.round(g, x + i * cw + 1, 141, cw - 2, 15, 5, sel ? ACCENT : FIELD);
            Paint.fit(g, a + " A", x + (i + 0.5F) * cw, 144.5F, 0.85F, cw - 4, sel ? INK : SOFT, 1);
            if (t.getBoolean("manage")) hit(x + i * cw, 141, cw, 15, () -> send("limit", DoubleTag.valueOf(a)));
        }
        for (int i = 0; i < 2; i++) { // les mêmes marques que sur l'appareil
            float bx = x + i * (w / 2 + 2), bw = w / 2 - 2;
            Paint.round(g, bx, 166, bw, 34, 7, FIELD);
            Paint.text(g, tr(i == 0 ? "in" : "out") + "  " + (i == 1 ? "230 V" : poste ? "48 kV" : "400 V"), bx + 8, 171, 0.9F, i == 0 ? WARN : GOOD, 0);
            Paint.fit(g, tr(i == 0 ? "side_in_short" : "side_out_short"), bx + 8, 185, 0.72F, bw - 14, SOFT, 0);
        }

        // Ce qu'il alimente
        float cx = 228, cw = 156;
        Paint.round(g, cx, 0, cw, 212, 11, CARD);
        ListTag l = t.getList("children", Tag.TAG_COMPOUND);
        Paint.text(g, tr("feeds"), cx + 10, 10, 0.95F, INK, 0);
        Paint.text(g, "" + l.size(), cx + cw - 10, 10, 0.95F, SOFT, 2);
        scroll = Math.max(0, Math.min(scroll, l.size() - ROWS));
        if (l.isEmpty()) Paint.fit(g, tr("feeds_none"), cx + cw / 2, 100, 0.85F, cw - 20, SOFT, 1);
        for (int i = 0; i < ROWS && i + scroll < l.size(); i++) {
            CompoundTag c = l.getCompound(i + scroll);
            float y = 26 + i * 26;
            boolean live = c.getBoolean("live");
            Paint.round(g, cx + 6, y, cw - 12, 23.5F, 6, FIELD);
            Paint.round(g, cx + 12, y + 9, 6, 6, 3, live ? GOOD : BAD);
            Paint.fit(g, c.getString("name"), cx + 24, y + 4, 0.9F, 82, INK, 0);
            Paint.text(g, tr("kind_" + c.getString("kind")), cx + 24, y + 13.5F, 0.7F, SOFT, 0);
            Paint.text(g, live ? PanelScreen.watts(c.getDouble("w")) : tr("dead"), cx + cw - 12, y + 7.5F, 0.85F, live ? INK : BAD, 2);
        }
        if (l.size() > ROWS) Paint.round(g, cx + cw - 4, 26 + 180F * scroll / l.size(), 2, 180F * ROWS / l.size(), 1, SOFT);
    }

    @Override protected void wheel(float mx, float my, int dir) { scroll += dir; }

    @Override
    public void removed() {
        send("close", null);
        super.removed();
    }
}
