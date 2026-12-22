package com.cinematv.client.gui;

import com.cinematv.CinemaTV;
import com.cinematv.cinema.Snack;
import com.cinematv.client.cinema.CinemaClient;
import com.cinematv.compat.Eco;
import com.cinematv.shop.CineShop;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minephone.client.ClientCine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.TreeSet;

/** Achat sur place dans un cinéma : places (séance puis plan de salle) et snacks, en espèces ou par carte. */
public class CineShopScreen extends Screen {
    private final BlockPos pos;
    private boolean seatsTab;
    private CompoundTag show;
    private final TreeSet<Integer> picked = new TreeSet<>();
    private Snack snack;
    private EditBox pin;
    private Button cash, card;
    private int scroll, lx, ly, lw, lh, ticks;

    public CineShopScreen(BlockPos pos) {
        super(Component.literal("Cinéma"));
        this.pos = pos;
    }

    private net.minecraft.world.level.block.entity.BlockEntity be() {
        return minecraft.level.getBlockEntity(pos);
    }

    @Override
    protected void init() {
        var be = be();
        if (!CineShop.is(be)) {
            onClose();
            return;
        }
        if (ticks == 0) {
            ClientCine.request();
            seatsTab = CineShop.tickets(be);
        }
        lw = Math.min(width - 20, 340);
        lx = width / 2 - lw / 2;
        ly = 58;
        lh = height - ly - 62;
        if (CineShop.tickets(be) && CineShop.snacks(be)) {
            addRenderableWidget(Button.builder(Component.literal("Places"), b -> tab(true)).bounds(width / 2 - 82, 34, 80, 18).build()).active = !seatsTab;
            addRenderableWidget(Button.builder(Component.literal("Snacks"), b -> tab(false)).bounds(width / 2 + 2, 34, 80, 18).build()).active = seatsTab;
        }
        int by = height - 52;
        cash = addRenderableWidget(Button.builder(Component.literal("Espèces"), b -> pay(false)).bounds(width / 2 - 155, by, 100, 20).build());
        pin = new EditBox(font, width / 2 - 45, by, 50, 20, Component.literal("Code"));
        pin.setMaxLength(4);
        pin.setHint(Component.literal("Code"));
        pin.setFilter(v -> v.matches("\\d{0,4}"));
        pin.setFormatter((v, i) -> net.minecraft.util.FormattedCharSequence.forward("•".repeat(v.length()), net.minecraft.network.chat.Style.EMPTY));
        addRenderableWidget(pin);
        card = addRenderableWidget(Button.builder(Component.literal("Payer par carte"), b -> pay(true)).bounds(width / 2 + 10, by, 145, 20).build());
        if (seatsTab) addRenderableWidget(Button.builder(Component.literal("Imprimer mes réservations"), b -> {
            JsonObject j = order();
            j.addProperty("print", true);
            CinemaClient.send(pos, j);
        }).bounds(width / 2 - 155, height - 26, 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal(show != null ? "‹ Séances" : "Fermer"), b -> {
            if (show == null) onClose();
            else {
                show = null;
                rebuildWidgets();
            }
        }).bounds(width / 2 + 55, height - 26, 100, 20).build());
        update();
    }

    private void tab(boolean seats) {
        seatsTab = seats;
        show = null;
        snack = null;
        scroll = 0;
        rebuildWidgets();
    }

    private JsonObject order() {
        JsonObject j = new JsonObject();
        j.addProperty("a", "shop");
        return j;
    }

    private long total() {
        if (!seatsTab) return snack == null ? 0 : CineShop.price(be(), snack);
        if (show == null) return 0;
        long p = CineShop.seatPrice(be());
        return picked.size() * (p >= 0 ? p : show.getLong("price"));
    }

    private boolean ready() {
        return seatsTab ? show != null && !picked.isEmpty() : snack != null;
    }

    private void update() {
        cash.active = ready();
        cash.setMessage(Component.literal(ready() ? "Espèces · " + Eco.format(total()) : "Espèces"));
        card.active = ready() && pin.getValue().length() == 4;
    }

    private void pay(boolean byCard) {
        if (!ready()) return;
        JsonObject j = order();
        if (byCard) j.addProperty("pin", pin.getValue());
        if (seatsTab) {
            j.addProperty("room", show.getString("room"));
            j.addProperty("show", show.getInt("show"));
            j.addProperty("at", show.getLong("at"));
            JsonArray a = new JsonArray();
            picked.forEach(a::add);
            j.add("seats", a);
        } else j.addProperty("snack", snack.ordinal());
        CinemaClient.send(pos, j);
        pin.setValue("");
        if (seatsTab) onClose();
    }

    @Override
    public void tick() {
        ticks++;
        pin.tick();
        if (!CineShop.is(be())) {
            onClose();
            return;
        }
        if (show != null) {
            CompoundTag s = ClientCine.show(CineShop.company(be()), show.getString("room"), show.getInt("show"), show.getLong("at"));
            if (s == null) {
                show = null;
                rebuildWidgets();
            } else {
                show = s;
                picked.removeIf(i -> ClientCine.taken(s, i));
            }
        }
        update();
    }

    private List<CompoundTag> shows() {
        return ClientCine.shows(CineShop.company(be()));
    }

    /** Place sous la souris, ou -1. */
    private int seatAt(double mx, double my) {
        int cols = show.getInt("cols"), rows = show.getInt("rows");
        int s = seatSize(), x0 = width / 2 - cols * s / 2, y0 = ly + 26;
        int c = (int) Math.floor((mx - x0) / s), r = (int) Math.floor((my - y0) / s);
        return c >= 0 && c < cols && r >= 0 && r < rows ? r * cols + c : -1;
    }

    private int seatSize() {
        return Math.max(8, Math.min(22, Math.min((lw - 30) / show.getInt("cols"), (lh - 44) / show.getInt("rows"))));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (mx >= lx && mx < lx + lw && my >= ly && my < ly + lh) {
            if (!seatsTab) {
                int i = (int) ((my - ly) / 44) * 2 + (mx >= lx + lw / 2.0 ? 1 : 0);
                List<Snack> l = menu();
                if (i < l.size()) snack = l.get(i);
            } else if (show == null) {
                int i = (int) ((my - ly + scroll) / 30);
                List<CompoundTag> l = shows();
                if (i < l.size() && l.get(i).getIntArray("taken").length < l.get(i).getInt("rows") * l.get(i).getInt("cols")) {
                    show = l.get(i);
                    picked.clear();
                    rebuildWidgets();
                }
            } else {
                int i = seatAt(mx, my);
                if (i >= 0 && !ClientCine.taken(show, i) && !picked.remove(i) && picked.size() < 6) picked.add(i);
            }
            update();
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    private List<Snack> menu() {
        return java.util.Arrays.stream(Snack.ALL).filter(s -> CineShop.price(be(), s) > 0).toList();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        scroll = Math.max(0, Math.min(Math.max(0, shows().size() * 30 - lh), scroll - (int) (d * 15)));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Look.backdrop(g, width, height, false);
        var be = be();
        Look.header(g, font, width, CineShop.name(be), seatsTab ? show == null ? "Séances en heure réelle" : show.getString("film") + " · "
                + ClientCine.day(show.getLong("at")) + " à " + ClientCine.hour(show.getLong("at")) : "Snacks", Look.GOLD);
        Look.inset(g, lx - 4, ly - 4, lx + lw + 4, ly + lh + 2, 5, 0xFF1A1513);
        g.enableScissor(lx, ly, lx + lw, ly + lh);
        if (!seatsTab) snacks(g, mx, my);
        else if (show == null) list(g, mx, my);
        else plan(g, mx, my);
        g.disableScissor();
        super.render(g, mx, my, pt);
    }

    private void snacks(GuiGraphics g, int mx, int my) {
        List<Snack> l = menu();
        if (l.isEmpty()) g.drawCenteredString(font, "Rien à vendre pour le moment", width / 2, ly + 20, Look.MUTED);
        for (int i = 0; i < l.size(); i++) {
            Snack s = l.get(i);
            int cw = lw / 2, x = lx + i % 2 * cw, y = ly + i / 2 * 44;
            boolean hov = mx >= x && mx < x + cw - 4 && my >= y && my < y + 40;
            Look.round(g, x, y, x + cw - 4, y + 40, 5, s == snack ? 0xFF6B4A14 : hov ? 0xFF332925 : 0xFF261E1B);
            g.pose().pushPose();
            g.pose().translate(x + 4, y + 4, 0);
            g.pose().scale(2, 2, 1);
            g.renderItem(new ItemStack(CinemaTV.SNACKS.get(s).get()), 0, 0);
            g.pose().popPose();
            g.drawString(font, ShopScreen.Clip.fit(font, s.label, cw - 48), x + 40, y + 9, 0xFFF6EFE8, false);
            g.drawString(font, Eco.format(CineShop.price(be(), s)), x + 40, y + 23, Look.GOLD, false);
        }
    }

    private void list(GuiGraphics g, int mx, int my) {
        List<CompoundTag> l = shows();
        if (l.isEmpty()) g.drawCenteredString(font, CineShop.company(be()).isEmpty() ? "Point de vente relié à aucune entreprise" : "Aucune séance en vente", width / 2, ly + 20, Look.MUTED);
        long fixed = CineShop.seatPrice(be());
        for (int i = 0; i < l.size(); i++) {
            CompoundTag s = l.get(i);
            int y = ly + i * 30 - scroll, left = s.getInt("rows") * s.getInt("cols") - s.getIntArray("taken").length;
            boolean hov = mx >= lx && mx < lx + lw && my >= Math.max(ly, y) && my < y + 27;
            Look.round(g, lx, y, lx + lw, y + 27, 5, hov && left > 0 ? 0xFF332925 : 0xFF261E1B);
            g.drawString(font, ClientCine.hour(s.getLong("at")), lx + 8, y + 4, Look.GOLD, false);
            g.drawString(font, ShopScreen.Clip.fit(font, ClientCine.day(s.getLong("at")), 64), lx + 8, y + 15, 0xFFB3A69C, false);
            g.drawString(font, ShopScreen.Clip.fit(font, s.getString("film"), lw - 160), lx + 78, y + 4, 0xFFF6EFE8, false);
            g.drawString(font, ShopScreen.Clip.fit(font, s.getString("hall") + " · " + ClientCine.length(s.getLong("dur")), lw - 160), lx + 78, y + 15, 0xFFB3A69C, false);
            String p = Eco.format(fixed >= 0 ? fixed : s.getLong("price")), n = left == 0 ? "Complet" : left + " pl.";
            g.drawString(font, p, lx + lw - 8 - font.width(p), y + 4, 0xFFF6EFE8, false);
            g.drawString(font, n, lx + lw - 8 - font.width(n), y + 15, left == 0 ? Look.ERROR : 0xFFB3A69C, false);
        }
    }

    private void plan(GuiGraphics g, int mx, int my) {
        int cols = show.getInt("cols"), rows = show.getInt("rows"), s = seatSize(), x0 = width / 2 - cols * s / 2, y0 = ly + 26, over = seatAt(mx, my);
        g.fill(x0, ly + 4, x0 + cols * s, ly + 6, 0xFFF6EFE8);
        g.fillGradient(x0, ly + 6, x0 + cols * s, ly + 22, 0x50FFF3DC, 0x00FFF3DC);
        g.drawCenteredString(font, "ÉCRAN", width / 2, ly + 10, 0xFFB3A69C);
        for (int i = 0; i < rows * cols; i++) {
            int x = x0 + i % cols * s, y = y0 + i / cols * s;
            boolean taken = ClientCine.taken(show, i);
            Look.round(g, x + 1, y + 1, x + s - 1, y + s - 1, s / 4, picked.contains(i) ? Look.GOLD : taken ? 0xFF2A2220 : i == over ? 0xFF8A766C : 0xFF5A4C46);
        }
        for (int r = 0; r < rows; r++) g.drawString(font, String.valueOf((char) ('A' + r)), x0 - 12, y0 + r * s + s / 2 - 4, 0xFFB3A69C, false);
        String t = picked.isEmpty() ? "Choisis tes places (6 au plus)" : "Places " + String.join(", ", picked.stream().map(i -> ClientCine.seat(i, cols)).toList());
        g.drawCenteredString(font, t, width / 2, ly + lh - 12, 0xFFF6EFE8);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
