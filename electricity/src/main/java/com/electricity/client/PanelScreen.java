package com.electricity.client;

import com.electricity.ElectricityMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Tableau ouvert : disjoncteurs à gauche, détail du circuit choisi et ses appareils à droite. */
public final class PanelScreen extends Board {
    private static final float X = 240, W = 176;
    private static final int[] RATINGS = {10, 16, 20, 32};
    final long pos;
    private CompoundTag t;
    private int circuit, scroll;
    /** Appareil en cours de déplacement vers un autre circuit (0 : aucun). */
    private long moving;

    PanelScreen(CompoundTag t) {
        super("block.electricity.electric_panel", 418, 236);
        this.t = t;
        pos = t.getLong("pos");
        for (int i = 0; i < 12; i++) if (devices(i).size() > 0) {
            circuit = i;
            break;
        }
    }

    void update(CompoundTag t) { this.t = t; }

    private static String tr(String k, Object... a) { return I18n.get("gui.electricity." + k, a); }

    private CompoundTag breaker(int i) { return i < 0 ? t.getCompound("main") : t.getList("circuits", Tag.TAG_COMPOUND).getCompound(i); }

    private List<CompoundTag> devices(int c) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag x : t.getList("devices", Tag.TAG_COMPOUND)) if (((CompoundTag) x).getInt("c") == c) out.add((CompoundTag) x);
        return out;
    }

    private void send(String op, int c, CompoundTag more) {
        more.putLong("pos", pos);
        more.putString("op", op);
        more.putInt("c", c);
        ElectricityClient.send("panel", more);
    }

    private void send(String op, int c) { send(op, c, new CompoundTag()); }

    private static CompoundTag with(String k, Tag v) {
        CompoundTag t = new CompoundTag();
        t.put(k, v);
        return t;
    }

    private static CompoundTag with(String v) { return with("v", net.minecraft.nbt.StringTag.valueOf(v)); }

    static String watts(double w) { return w >= 9950 ? String.format("%.1f kW", w / 1000) : String.format("%,d W", Math.round(w)); }

    private String title(int i) {
        String n = breaker(i).getString("n");
        return n.isEmpty() ? "C" + (i + 1) : n;
    }

    @Override
    protected void paint(GuiGraphics g, float mx, float my) {
        Paint.image(g, "panel", 0, 0, 228, 236, 0xFFFFFFFF);
        CompoundTag main = breaker(-1);
        boolean on = main.getBoolean("on");
        Paint.image(g, on ? "main_on" : "main_off", 14, 17, 50, 58, 0xFFFFFFFF);
        Paint.text(g, main.getInt("a") + " A", 39, 53.5F, 0.72F, 0xFF33363C, 1);
        if (main.getBoolean("tr")) lamp(g, 57, 34, BAD);
        hit(14, 17, 50, 58, () -> send("toggle", -1));

        // Compteur
        Paint.image(g, "meter", 76, 19, 100, 54, 0xFFFFFFFF);
        double load = 0;
        for (Tag x : t.getList("devices", Tag.TAG_COMPOUND)) load += ((CompoundTag) x).getDouble("w");
        Paint.text(g, String.format("%,.2f", t.getDouble("wh") / 1000), 156, 28, 1.15F, 0xFF1A2018, 2);
        Paint.text(g, "kWh", 86, 30.5F, 0.72F, 0xFF1A2018, 0);
        Paint.text(g, String.format("%.0f V", t.getDouble("volts")), 86, 43, 0.82F, 0xFF1A2018, 0);
        Paint.text(g, watts(load), 156, 43, 0.82F, 0xFF1A2018, 2);

        for (int i = 0; i < 12; i++) {
            float x = 14 + 34.5F * (i % 6), y = 84 + 74 * (i / 6);
            CompoundTag b = breaker(i);
            boolean up = b.getBoolean("on"), hover = in(mx, my, x - 3, y - 2, 33, 72);
            if (i == circuit) Paint.round(g, x - 3.5F, y - 2.5F, 34, 73, 5, 0xFF000000 | GridView.CIRCUIT[i]);
            else if (hover || moving != 0) Paint.round(g, x - 3, y - 2, 33, 72, 5, moving != 0 && System.currentTimeMillis() / 400 % 2 == 0 ? 0x903D8BFF : 0x50FFFFFF);
            Paint.image(g, up ? "breaker_on" : "breaker_off", x, y, 27, 60, 0xFFFFFFFF);
            Paint.text(g, "C" + b.getInt("a"), x + 13.5F, y + 37.4F, 0.66F, 0xFF33363C, 1);
            if (b.getBoolean("tr")) lamp(g, x + 22.5F, y + 17, BAD);
            else if (up && b.getDouble("i") > 0.05) lamp(g, x + 22.5F, y + 17, b.getDouble("i") > b.getInt("a") ? WARN : GOOD);
            Paint.round(g, x - 1.5F, y + 60.5F, 30, 9, 2, 0xFFF4F4F0);
            Paint.fit(g, title(i), x + 13.5F, y + 61.6F, 0.68F, 28, 0xFF2A2D33, 1);
            int c = i;
            hit(x - 3, y - 2, 33, 72, () -> {
                if (moving != 0) {
                    CompoundTag m = new CompoundTag();
                    m.putLong("p", moving);
                    send("assign", c, m);
                    moving = 0;
                }
                circuit = c;
                scroll = 0;
            });
            // La manette seule coupe ou enclenche.
            if (moving == 0) hit(x + 3, y + 20, 21, 17, () -> {
                circuit = c;
                send("toggle", c);
            });
        }
        supply(g, load);
        detail(g, mx, my);
    }

    private static void lamp(GuiGraphics g, float x, float y, int c) {
        Paint.round(g, x - 3.6F, y - 3.6F, 7.2F, 7.2F, 3.6F, c & 0x50FFFFFF);
        Paint.round(g, x - 1.9F, y - 1.9F, 3.8F, 3.8F, 1.9F, c);
    }

    /** Production et réserve du réseau. */
    private void supply(GuiGraphics g, double load) {
        Paint.round(g, X, 0, W, 56, 9, CARD);
        double demand = t.getDouble("demand"), supply = t.getDouble("supply"), volts = t.getDouble("netVolts");
        Paint.text(g, tr("supply"), X + 9, 6, 0.8F, SOFT, 0);
        Paint.text(g, String.format("%.0f V", volts), X + W - 9, 5, 1, volts < 1 ? SOFT : volts < 200 ? BAD : volts < 220 ? WARN : GOOD, 2);
        Paint.text(g, watts(Math.min(demand, supply)) + " / " + watts(supply), X + 9, 17, 1.05F, INK, 0);
        float k = supply <= 0 ? 0 : (float) Math.min(1, demand / supply);
        Paint.round(g, X + 9, 30, W - 18, 5, 2.5F, FIELD);
        if (k > 0) Paint.round(g, X + 9, 30, Math.max(5, (W - 18) * k), 5, 2.5F, k > 0.98F ? BAD : k > 0.8F ? WARN : GOOD);
        double sun = 0, spin = 0, bat = 0, stored = 0;
        int n = 0;
        for (Tag x : t.getList("sources", Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) x;
            switch (s.getString("kind")) {
                case "SOLAR" -> sun += s.getDouble("w");
                case "DYNAMO" -> spin += s.getDouble("w");
                default -> {
                    bat += s.getDouble("w");
                    stored += s.getDouble("max");
                    n++;
                }
            }
        }
        String line = n == 0 ? tr("sources", watts(sun), watts(spin)) : tr("sources_battery", watts(sun), watts(spin), Math.round(stored / n / 100), bat < -1 ? "+" : bat > 1 ? "−" : "", watts(Math.abs(bat)));
        Paint.fit(g, t.getList("sources", Tag.TAG_COMPOUND).isEmpty() ? tr("no_source") : line, X + 9, 41, 0.8F, W - 18, SOFT, 0);
    }

    private void detail(GuiGraphics g, float mx, float my) {
        float y = 62;
        Paint.round(g, X, y, W, 236 - y, 9, CARD);
        CompoundTag b = breaker(circuit);
        Paint.round(g, X + 9, y + 12, 5, 11, 2.5F, 0xFF000000 | GridView.CIRCUIT[circuit]);
        field(g, "name" + circuit, b.getString("n"), "C" + (circuit + 1), X + 19, y + 9, W - 66, 17, 18, s -> send("name", circuit, with(s)));
        toggle(g, X + W - 38, y + 9.5F, b.getBoolean("on"), () -> send("toggle", circuit));
        // Calibre
        for (int i = 0; i < 4; i++) {
            int a = RATINGS[i];
            float x = X + 9 + i * (W - 18) / 4;
            boolean sel = b.getInt("a") == a;
            Paint.round(g, x + 1, y + 32, (W - 18) / 4 - 2, 15, 5, sel ? ACCENT : FIELD);
            Paint.text(g, a + " A", x + (W - 18) / 8, y + 35.5F, 0.9F, sel ? INK : SOFT, 1);
            hit(x, y + 32, (W - 18) / 4, 15, () -> send("amps", circuit, with("v", net.minecraft.nbt.IntTag.valueOf(a))));
        }
        double amps = b.getDouble("i");
        float k = (float) Math.min(1, amps / b.getInt("a"));
        Paint.round(g, X + 9, y + 52, W - 18, 4, 2, FIELD);
        if (k > 0.01F) Paint.round(g, X + 9, y + 52, Math.max(4, (W - 18) * k), 4, 2, k >= 1 ? BAD : k > 0.8F ? WARN : GOOD);
        String state = b.getBoolean("tr") ? tr("tripped") : !b.getBoolean("on") ? tr("off") : tr("load", String.format("%.1f", amps), b.getInt("a"));
        Paint.fit(g, moving != 0 ? tr("choose") : state, X + 9, y + 59, 0.8F, W - 18, moving != 0 ? ACCENT : b.getBoolean("tr") ? BAD : SOFT, 0);

        List<CompoundTag> list = devices(circuit);
        float top = y + 71;
        int rows = 5;
        scroll = Math.max(0, Math.min(scroll, list.size() - rows));
        if (list.isEmpty()) Paint.fit(g, tr("empty"), X + W / 2, top + 38, 0.85F, W - 24, SOFT, 1);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            CompoundTag d = list.get(i + scroll);
            float ry = top + i * 20;
            long p = d.getLong("p");
            boolean mine = moving == p, live = d.getBoolean("live");
            Paint.round(g, X + 6, ry, W - 12, 18.5F, 6, mine ? 0xFF27406B : in(mx, my, X + 6, ry, W - 12, 18.5F) ? 0xFF343A44 : FIELD);
            icon(g, d.getString("id"), X + 9, ry + 1.4F);
            String name = d.getString("name");
            Paint.fit(g, name.isEmpty() ? I18n.get(d.getString("id")) : name, X + 28, ry + 2.4F, 0.85F, 88, INK, 0);
            Paint.fit(g, tr("device", d.getInt("dist"), Math.round(d.getDouble("v"))), X + 28, ry + 10.6F, 0.66F, 88, SOFT, 0);
            Paint.text(g, live ? watts(d.getDouble("w")) : tr("dead"), X + W - 24, ry + 5.6F, 0.82F, live ? INK : BAD, 2);
            Paint.text(g, "»", X + W - 14, ry + 4.8F, 1, mine ? ACCENT : SOFT, 1);
            hit(X + 6, ry, W - 12, 18.5F, () -> moving = mine ? 0 : p);
        }
        if (list.size() > rows) Paint.round(g, X + W - 4.5F, top + 98F * scroll / list.size(), 2, 98F * rows / list.size(), 1, SOFT);
    }

    /** Icône d'un bloc d'après son nom de traduction. */
    static void icon(GuiGraphics g, String id, float x, float y) {
        String[] p = id.split("\\.");
        if (p.length < 3) return;
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(p[1], p[2])));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    @Override protected void wheel(float mx, float my, int dir) { scroll += dir; }

    @Override
    public void removed() {
        send("close", -1);
        super.removed();
    }
}
