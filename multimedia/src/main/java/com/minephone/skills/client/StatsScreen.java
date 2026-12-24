package com.minephone.skills.client;

import com.minephone.client.Faces;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import com.minephone.skills.AdminStats;
import com.minephone.skills.ServerSkills;
import com.minephone.skills.Skill;
import com.minephone.skills.SkillData;
import com.mojang.authlib.GameProfile;
import fr.lapapeterie.qualityoflife.Musculature;
import fr.lapapeterie.qualityoflife.Musculature.Zone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Menu de {@code /stats <joueur>} : un curseur et une valeur à taper par stat. Rien ne change avant « Enregistrer ». */
public class StatsScreen extends Screen {
    private static final int W = 468, H = 325, TOP = 40, ROW = 27, SIDE = 112, COL = 166, GAP = 6;
    private static final int BG = 0xF0151820, CARD = 0xFF1E222D, TRACK = 0xFF353B4A, TEXT = 0xFFF2F4F8, MUTED = 0xFF98A1B3,
            BLUE = 0xFF3D82F6, GREEN = 0xFF34B26B, ORANGE = 0xFFF39A3D;

    private static final class Row {
        final String key, label;
        final int color, x, y;
        int saved, value;
        /** Choisie par « Tout à 0 / au maximum » : envoyée même si elle s'affiche pareil (0,4 % s'affiche 0). */
        boolean forced;
        EditBox box;

        Row(String key, String label, int color, int x, int y) {
            this.key = key;
            this.label = label;
            this.color = color;
            this.x = x;
            this.y = y;
        }

        boolean changed() {
            return forced || value != saved;
        }
    }

    private record Button(int x, int y, int w, int h, String label, int color, boolean on, Runnable run) {}

    private final UUID id;
    private final List<Row> rows = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private String pseudo = "", name = "";
    private boolean online, dayReset;
    private CompoundTag day = new CompoundTag();
    private long savedAt;
    private Row drag;
    private boolean turning;
    private float yaw = 20;
    private RemotePlayer model;
    private int px, py;

    private StatsScreen(UUID id) {
        super(Component.literal("Stats du joueur"));
        this.id = id;
        int c1 = SIDE + GAP * 2, c2 = c1 + COL + GAP, i = 0;
        for (Skill s : Skill.values()) rows.add(new Row(s.key(), s.label, s.color, c1, TOP + 18 + ROW * i++));
        i = 0;
        for (Zone z : Zone.values()) rows.add(new Row(SkillData.key(z), ServerSkills.label(z), ORANGE, c2, TOP + 18 + ROW * i++));
        rows.add(new Row(AdminStats.THIRST, "Hydratation", 0xFF46B5F0, c1, TOP + 18 + ROW * 5 + 20));
        rows.add(new Row(AdminStats.BLADDER, "Envie pressante", 0xFFE6C84B, c1, TOP + 18 + ROW * 6 + 20));
        rows.add(new Row(AdminStats.HYGIENE, "Hygiène", 0xFF46C9C2, c1, TOP + 18 + ROW * 7 + 20));
    }

    /** Ouverture par la commande, ou valeurs relues après un enregistrement (menu resté ouvert). */
    public static void receive(CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        UUID id = t.getUUID("id");
        boolean saved = t.getBoolean("saved"), same = mc.screen instanceof StatsScreen o && o.id.equals(id);
        if (saved && !same) return;
        StatsScreen s = same ? (StatsScreen) mc.screen : new StatsScreen(id);
        s.load(t);
        if (!same) mc.setScreen(s);
    }

    private void load(CompoundTag t) {
        pseudo = t.getString("pseudo");
        name = t.getString("name");
        online = t.getBoolean("online");
        day = t.getCompound("day");
        dayReset = false;
        CompoundTag v = t.getCompound("v");
        for (Row r : rows) {
            r.saved = r.value = v.getInt(r.key);
            r.forced = false;
        }
        if (t.getBoolean("saved")) savedAt = System.currentTimeMillis();
    }

    @Override
    protected void init() {
        px = (width - W) / 2;
        py = (height - H) / 2;
        for (Row r : rows) {
            EditBox b = new EditBox(font, px + r.x + COL - 36, py + r.y - 1, 28, 13, Component.literal(r.label));
            b.setMaxLength(3);
            b.setFilter(s -> s.matches("\\d{0,3}"));
            b.setValue(String.valueOf(r.value));
            b.setResponder(s -> {
                if (b.isFocused() && !s.isEmpty()) set(r, Integer.parseInt(s));
            });
            r.box = addWidget(b);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void set(Row r, int v) {
        r.value = Mth.clamp(v, 0, 100);
        r.forced = false;
    }

    /** Compétences et muscles seulement : à 0, l'hydratation blesserait le joueur. */
    private void all(int v) {
        for (Row r : rows)
            if (!r.key.equals(AdminStats.THIRST) && !r.key.equals(AdminStats.BLADDER) && !r.key.equals(AdminStats.HYGIENE)) {
                r.value = v;
                r.forced = true;
            }
    }

    private void cancel() {
        for (Row r : rows) {
            r.value = r.saved;
            r.forced = false;
        }
        dayReset = false;
    }

    private int changes() {
        int n = dayReset ? 1 : 0;
        for (Row r : rows) if (r.changed()) n++;
        return n;
    }

    private void save() {
        CompoundTag t = new CompoundTag(), v = new CompoundTag();
        for (Row r : rows) if (r.changed()) v.putInt(r.key, r.value);
        t.putString("a", "stats_set");
        t.putUUID("id", id);
        t.put("v", v);
        t.putBoolean("day_reset", dayReset);
        Net.toServer(t);
    }

    // ------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        buttons.clear();
        g.pose().pushPose();
        g.pose().translate(px, py, 0);
        Ui.roundRect(g, 0, 0, W, H, 10, BG);
        boolean rp = !name.isEmpty() && !name.equals(pseudo);
        g.drawString(font, "§l" + Ui.cut(font, rp ? name : pseudo, 200), 12, 9, TEXT, false);
        g.drawString(font, (rp ? pseudo + " · " : "") + (online ? "en ligne" : "déconnecté"), 12, 22, online ? GREEN : MUTED, false);
        button(W - 188, 10, 72, 18, "Tout à 0", TRACK, true, () -> all(0));
        button(W - 110, 10, 100, 18, "Tout au maximum", TRACK, true, () -> all(100));

        int c1 = SIDE + GAP * 2, c2 = c1 + COL + GAP, bottom = H - 32;
        Ui.roundRect(g, GAP, TOP, SIDE, bottom - TOP, 7, CARD);
        Ui.roundRect(g, c1, TOP, COL, 18 + ROW * 5, 7, CARD);
        g.drawString(font, "Compétences (niveau)", c1 + 8, TOP + 5, MUTED, false);
        Ui.roundRect(g, c1, TOP + 20 + ROW * 5, COL, bottom - TOP - 20 - ROW * 5, 7, CARD);
        g.drawString(font, "Besoins (%)", c1 + 8, TOP + 25 + ROW * 5, MUTED, false);
        Ui.roundRect(g, c2, TOP, COL, 18 + ROW * 6, 7, CARD);
        g.drawString(font, "Muscles (%)", c2 + 8, TOP + 5, MUTED, false);

        int y = TOP + 20 + ROW * 6;
        Ui.roundRect(g, c2, y, COL, bottom - y, 7, CARD);
        g.drawString(font, "Limite de sport du jour", c2 + 8, y + 5, MUTED, false);
        int most = 0;
        if (!dayReset) for (String k : day.getAllKeys()) most = Math.max(most, day.getInt(k));
        button(c2 + 78, y + 17, COL - 86, 14, "Remettre à 0", TRACK, most > 0, () -> dayReset = true);
        g.drawString(font, dayReset ? "Remise à 0" : most == 0 ? "Rien fait" : most + " % max", c2 + 8, y + 20, TEXT, false);

        for (Row r : rows) row(g, r);
        int n = changes();
        button(W - 252, H - 25, 140, 18, "Annuler les changements", TRACK, n > 0, this::cancel);
        button(W - 106, H - 25, 96, 18, n > 0 ? "Enregistrer (" + n + ")" : "Enregistrer", GREEN, n > 0, this::save);
        if (n == 0 && System.currentTimeMillis() - savedAt < 4000) g.drawString(font, "Enregistré", 12, H - 20, GREEN, false);
        else if (n > 0) g.drawString(font, "Changements non enregistrés", 12, H - 20, ORANGE, false);
        for (Button b : buttons) {
            boolean over = b.on && Ui.in(mx - px, my - py, b.x, b.y, b.w, b.h);
            Ui.roundRect(g, b.x, b.y, b.w, b.h, 5, !b.on ? 0xFF262B37 : over ? Ui.shade(b.color, 1.25f) : b.color);
            g.drawString(font, b.label, b.x + (b.w - font.width(b.label)) / 2, b.y + (b.h - 8) / 2, b.on ? TEXT : 0xFF646D7F, false);
        }
        g.pose().popPose();
        for (Row r : rows) {
            if (!r.box.isFocused() && !r.box.getValue().equals(String.valueOf(r.value))) r.box.setValue(String.valueOf(r.value));
            r.box.render(g, mx, my, pt);
        }
        preview(g);
    }

    private void row(GuiGraphics g, Row r) {
        g.drawString(font, r.label, r.x + 8, r.y + 2, r.changed() ? r.color : TEXT, false);
        int done = dayReset ? 0 : day.getInt(r.key);
        if (r.changed()) right(g, r.forced && r.value == r.saved ? "" : "avant " + r.saved, r);
        else if (done > 0) right(g, "jour " + done + " %", r);
        int tx = r.x + 8, ty = r.y + 16, tw = COL - 16, at = Math.round(tw * r.value / 100f);
        Ui.roundRect(g, tx, ty, tw, 4, 2, TRACK);
        if (at > 2) Ui.roundRect(g, tx, ty, at, 4, 2, r.color);
        Ui.circle(g, tx + at, ty + 2, 4, drag == r ? 0xFFFFFFFF : 0xFFDCE1EA);
    }

    private void right(GuiGraphics g, String s, Row r) {
        g.drawString(font, s, r.x + COL - 41 - font.width(s), r.y + 2, MUTED, false);
    }

    private void button(int x, int y, int w, int h, String label, int color, boolean on, Runnable run) {
        buttons.add(new Button(x, y, w, h, label, color, on, run));
    }

    /** Personnage avec les muscles choisis : ils ne sont posés que le temps de le dessiner. */
    private void preview(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getConnection() == null) return;
        Faces.head(id); // demande l'apparence si elle est inconnue
        if (model == null || model.level() != mc.level) {
            var info = mc.getConnection().getPlayerInfo(id);
            model = new RemotePlayer(mc.level, info != null ? info.getProfile() : new GameProfile(id, pseudo)) {
                @Override
                public boolean isVehicle() {
                    return true; // pas de pseudo au-dessus de la tête
                }
            };
        }
        model.setPos(mc.player.position()); // loin de la caméra, le corps serait dessiné sans muscles
        model.tickCount = mc.player.tickCount;
        model.yBodyRot = model.yBodyRotO = 180 + yaw;
        model.setYRot(180 + yaw);
        model.yRotO = model.yHeadRot = model.yHeadRotO = 180 + yaw;
        model.setXRot(0);
        Zone[] zones = Zone.values();
        float[] real = new float[zones.length], chosen = new float[zones.length];
        for (int i = 0; i < zones.length; i++) {
            real[i] = Musculature.client(id, zones[i]);
            for (Row r : rows) if (r.key.equals(SkillData.key(zones[i]))) chosen[i] = r.value / 100f;
        }
        int x = px + GAP, y = py + TOP, h = H - 32 - TOP;
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI), cam = new Quaternionf().rotateX((float) Math.toRadians(-8));
        pose.mul(cam);
        g.enableScissor(x + 1, y + 1, x + SIDE - 1, y + h - 1);
        Musculature.setClient(id, chosen);
        try {
            InventoryScreen.renderEntityInInventory(g, x + SIDE / 2, y + h - 24, 92, pose, cam, model);
        } finally {
            Musculature.setClient(id, real);
            g.disableScissor();
        }
        g.drawCenteredString(font, "glisser : tourner", x + SIDE / 2, y + h - 12, MUTED);
    }

    // ------------------------------------------------ souris

    private void slide(double mx) {
        set(drag, (int) Math.round((mx - px - drag.x - 8) / (COL - 16) * 100));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double x = mx - px, y = my - py;
        for (Row r : rows) if (r.box.isMouseOver(mx, my)) return super.mouseClicked(mx, my, b);
        setFocused(null);
        if (b != 0) return true;
        for (Button q : buttons)
            if (q.on && Ui.in(x, y, q.x, q.y, q.w, q.h)) {
                q.run.run();
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
                return true;
            }
        for (Row r : rows)
            if (Ui.in(x, y, r.x + 3, r.y + 12, COL - 6, 12)) {
                drag = r;
                slide(mx);
                return true;
            }
        turning = Ui.in(x, y, GAP, TOP, SIDE, H - 32 - TOP);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag != null) slide(mx);
        else if (turning) yaw += (float) dx * 1.5f;
        else return super.mouseDragged(mx, my, b, dx, dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        drag = null;
        turning = false;
        return super.mouseReleased(mx, my, b);
    }
}
