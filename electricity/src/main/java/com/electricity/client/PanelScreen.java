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

/** Tableau ouvert : disjoncteurs à gauche ; à droite le logement et son compteur, puis le circuit choisi ou les réglages du compteur. */
public final class PanelScreen extends Board {
    private static final float X = 240, W = 176;
    private static final int[] RATINGS = {10, 16, 20, 32};
    final long pos;
    private CompoundTag t;
    private int circuit, scroll;
    /** Appareil en cours de déplacement vers un autre circuit (0 : aucun). */
    private long moving;
    /** Réglages du compteur à la place du circuit. */
    private boolean meter;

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

    static String tr(String k, Object... a) { return I18n.get("gui.electricity." + k, a); }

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
        double load = t.getDouble("load");
        hit(76, 19, 100, 54, () -> meter = !meter);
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
                meter = false;
            });
            // La manette seule coupe ou enclenche.
            if (moving == 0) hit(x + 3, y + 20, 21, 17, () -> {
                circuit = c;
                send("toggle", c);
            });
        }
        home(g, mx, my, load);
        if (meter) settings(g, mx, my);
        else detail(g, mx, my);
    }

    private static void lamp(GuiGraphics g, float x, float y, int c) {
        Paint.round(g, x - 3.6F, y - 3.6F, 7.2F, 7.2F, 3.6F, c & 0x50FFFFFF);
        Paint.round(g, x - 1.9F, y - 1.9F, 3.8F, 3.8F, 1.9F, c);
    }

    /** Le logement : nom, puissance consommée sur la puissance souscrite, consommation depuis le relevé. */
    private void home(GuiGraphics g, float mx, float my, double load) {
        Paint.round(g, X, 0, W, 56, 9, CARD);
        field(g, "title", t.getString("name"), tr("home"), X + 6, 5, W - 66, 15, 32, s -> send("title", -1, with(s)));
        button(g, tr(meter ? "circuits" : "meter"), X + W - 56, 5, 50, 15, meter ? ACCENT : FIELD, in(mx, my, X + W - 56, 5, 50, 15), () -> meter = !meter);
        double max = breaker(-1).getInt("a") * 230.0;
        float k = (float) Math.min(1, load / max);
        Paint.text(g, watts(load) + " / " + watts(max), X + 9, 24, 0.95F, INK, 0);
        Paint.round(g, X + 9, 35, W - 18, 4, 2, FIELD);
        if (k > 0.01F) Paint.round(g, X + 9, 35, Math.max(4, (W - 18) * k), 4, 2, k > 0.98F ? BAD : k > 0.8F ? WARN : GOOD);
        String cut = t.getString("cut"), line = !cut.isEmpty() ? tr("cut_" + cut) : t.getDouble("volts") < 1 ? tr("no_supply", side(t.getInt("in")))
                : tr("used", kwh(t.getDouble("used")), euros(t.getDouble("used") / 1000 * t.getInt("price")));
        Paint.fit(g, line, X + 9, 43.5F, 0.8F, W - 18, cut.isEmpty() && t.getDouble("volts") >= 1 ? SOFT : BAD, 0);
    }

    static String kwh(double wh) { return String.format("%,.1f kWh", wh / 1000); }

    static String euros(double cents) { return String.format("%,.2f €", cents / 100); }

    /** Côtés d'un masque : « haut », « nord »… */
    static String side(int mask) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) if ((mask & 1 << d.ordinal()) != 0) return tr("side_" + d.getName());
        return tr("side_any");
    }

    /** Nombre écrit par un joueur ; -1 si ce n'en est pas un. */
    static double number(String s) {
        try {
            double v = Double.parseDouble(s.replaceAll("[^0-9,.]", "").replace(',', '.'));
            return Double.isFinite(v) ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static CompoundTag with(double v) { return with("v", net.minecraft.nbt.DoubleTag.valueOf(v)); }

    private void settings(GuiGraphics g, float mx, float my) {
        float y = 62, w = W - 18, x = X + 9;
        boolean mine = t.getBoolean("manage");
        Paint.round(g, X, y, W, 236 - y, 9, CARD);
        Paint.fit(g, tr(mine ? "subscribed" : "locked"), x, y + 8, 0.8F, w, mine ? SOFT : WARN, 0);
        int amps = breaker(-1).getInt("a");
        int[] kva = com.electricity.grid.Panel.ABONNEMENTS;
        for (int i = 0; i < kva.length; i++) {
            int v = kva[i];
            float cw = w / kva.length;
            boolean sel = Math.round(v * 1000 / 230.0) == amps;
            Paint.round(g, x + i * cw + 1, y + 19, cw - 2, 15, 5, sel ? ACCENT : FIELD);
            Paint.text(g, "" + v, x + (i + 0.5F) * cw, y + 22.5F, 0.9F, sel ? INK : SOFT, 1);
            if (mine) hit(x + i * cw, y + 19, cw, 15, () -> send("limit", -1, with((double) v)));
        }
        double quota = t.getDouble("quota"), used = t.getDouble("used");
        row(g, "price", String.format("%.2f €", t.getInt("price") / 100.0), y + 41, mine, v -> send("price", -1, with(Math.round(v * 100))));
        row(g, "quota", quota > 0 ? String.format("%.0f kWh", quota / 1000) : tr("none"), y + 60, mine, v -> send("quota", -1, with(v)));
        if (quota > 0) {
            float k = (float) Math.min(1, used / quota);
            Paint.round(g, x, y + 79, w, 4, 2, FIELD);
            Paint.round(g, x, y + 79, Math.max(4, w * k), 4, 2, k >= 1 ? BAD : k > 0.8F ? WARN : GOOD);
        }
        Paint.fit(g, tr("used", kwh(used), euros(used / 1000 * t.getInt("price"))), x, y + 90, 0.8F, w - 66, INK, 0);
        if (mine) button(g, tr("reading"), x + w - 62, y + 86, 62, 15, FIELD, in(mx, my, x + w - 62, y + 86, 62, 15), () -> send("index", -1));
        arrival(g, t, x, y + 108, w, v -> send("arrival", -1, with("v", net.minecraft.nbt.IntTag.valueOf(v))));
        String up = t.getString("up");
        Paint.fit(g, up.isEmpty() ? tr("fed_direct") : tr("fed_by", up), x, y + 156, 0.8F, w, SOFT, 0);
    }

    private void row(GuiGraphics g, String id, String now, float y, boolean edit, java.util.function.DoubleConsumer set) {
        Paint.fit(g, tr(id), X + 9, y + 3.5F, 0.85F, 96, SOFT, 0);
        if (edit) field(g, id, now, "0", X + W - 70, y, 61, 15, 10, s -> {
            double v = s.isEmpty() ? 0 : number(s);
            if (v >= 0) set.accept(v);
        });
        else Paint.text(g, now, X + W - 9, y + 3.5F, 0.9F, INK, 2);
    }

    /** Choix du côté de l'arrivée ; le départ est de tous les autres côtés. */
    void arrival(GuiGraphics g, CompoundTag t, float x, float y, float w, java.util.function.IntConsumer set) { arrival(this, g, t, x, y, w, set); }

    static void arrival(Board b, GuiGraphics g, CompoundTag t, float x, float y, float w, java.util.function.IntConsumer set) {
        Paint.fit(g, tr("arrival"), x, y, 0.8F, w, SOFT, 0);
        int in = t.getInt("in"), faces = t.getInt("faces"), n = Integer.bitCount(faces), i = 0;
        for (int d : new int[]{1, 0, 2, 3, 4, 5}) {
            if ((faces & 1 << d) == 0) continue;
            float cw = w / n, cx = x + i++ * cw;
            boolean sel = (in & 1 << d) != 0;
            Paint.round(g, cx + 1, y + 11, cw - 2, 15, 5, sel ? ACCENT : FIELD);
            Paint.fit(g, side(1 << d), cx + cw / 2, y + 14.5F, 0.8F, cw - 4, sel ? INK : SOFT, 1);
            b.hit(cx, y + 11, cw, 15, () -> set.accept(d));
        }
        Paint.fit(g, tr(in == 0 ? "arrival_old" : "departure"), x, y + 31, 0.7F, w, in == 0 ? WARN : SOFT, 0);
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
