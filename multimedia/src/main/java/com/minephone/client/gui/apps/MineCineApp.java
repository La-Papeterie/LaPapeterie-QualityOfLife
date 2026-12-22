package com.minephone.client.gui.apps;

import com.minephone.client.ClientCine;
import com.minephone.client.ClientEco;
import com.minephone.client.Gps;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.List;
import java.util.TreeSet;

/** Mineciné : choisir un cinéma, une séance et ses places, payer, et retrouver ses billets. Les heures sont réelles. */
public class MineCineApp extends App {
    private static final int BG = 0xFF14100F, CARD = 0xFF231C1A, LINE = 0xFF3A302C, GOLD = 0xFFF2B33D, INK = 0xFF1B1412,
            TEXT = 0xFFF6EFE8, SOFT = 0xFFB3A69C, RED = 0xFFE5604D, FREE = 0xFF5A4C46;
    private static final int MAX = 6;

    private String tab = "cine", company = "", day = "";
    /** Séance ouverte sur son plan de salle (null : liste des séances). */
    private CompoundTag show;
    private final TreeSet<Integer> picked = new TreeSet<>();
    private int scroll, ticks;
    /** Billet ouvert en grand (code), et annulation à confirmer. */
    private String ticket = "";
    private boolean confirm;
    private long sentAt;

    @Override
    public void open(String arg) {
        ClientCine.request();
        ClientEco.request();
        if ("tickets".equals(arg)) tab = "tickets";
    }

    @Override
    public void tick() {
        if (++ticks % 200 == 0) ClientCine.request(); // places prises par les autres
    }

    @Override
    public boolean back() {
        scroll = 0;
        confirm = false;
        if (!ticket.isEmpty()) ticket = "";
        else if (show != null) show = null;
        else if (!company.isEmpty() && tab.equals("cine")) company = "";
        else return false;
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean lightStatus() {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, BG);
        int top = y + TOP + 22, bottom = y + h - TABS;
        if (!ClientCine.loaded) {
            loading(g, "Chargement…", y + h / 2, SOFT);
            return;
        }
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 6 - scroll;
        cy = tab.equals("tickets") ? (ticket.isEmpty() ? tickets(g, cy) : ticketView(g, cy))
                : show != null ? seats(g, cy) : company.isEmpty() ? cinemas(g, cy) : program(g, cy);
        int content = cy + scroll - top + 6;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom - top)));
        head(g);
        int ty = y + h - TABS;
        tabBar(g, new String[][]{{"cine", "video", "Séances"}, {"tickets", "card", "Mes billets"}}, tab, GOLD, t -> {
            tab = t;
            scroll = 0;
            ticket = "";
        });
        g.fill(x, ty, x + w, ty + 1, LINE);
    }

    private void head(GuiGraphics g) {
        boolean root = tab.equals("tickets") ? ticket.isEmpty() : company.isEmpty() && show == null;
        if (root) {
            Ui.scaled(g, "§lmine§6§lciné", x + 9, y + TOP + 5, 1.25f, TEXT, false);
        } else {
            Icons.draw(g, "left", x + 11, y + TOP + 10, 11, GOLD);
            CompoundTag c = ClientCine.cinema(company);
            String t = !ticket.isEmpty() ? "Billet" : show != null ? show.getString("film") : c == null ? "" : c.getString("name");
            Ui.fit(g, "§l" + t, x + 20, y + TOP + 6, w - 28, 1f, TEXT, false);
            os.hit(x, y + TOP, w, 20, this::back);
        }
    }

    private int note(GuiGraphics g, String s, int cy) {
        for (String l : Ui.wrap(font, s, (int) ((w - 20) / Ui.snap(g, Ui.SMALL)))) {
            Ui.fit(g, l, x + 10, cy, w - 18, Ui.SMALL, SOFT, false);
            cy += 9;
        }
        return cy;
    }

    // ------------------------------------------------------------ cinémas

    private int cinemas(GuiGraphics g, int cy) {
        if (ClientCine.cinemas.isEmpty()) {
            empty(g, "video", "Aucun cinéma ouvert", "Un cinéma apparaît ici dès qu'il met une séance en vente depuis son logiciel de gestion.", cy + 60);
            return cy + 120;
        }
        for (CompoundTag c : ClientCine.cinemas) {
            String id = c.getString("id");
            List<CompoundTag> shows = ClientCine.shows(id);
            Ui.roundRect(g, x + 7, cy, w - 14, 48, 9, CARD);
            Ui.label(g, "§l" + c.getString("name"), x + 14, cy + 7, w - 30, TEXT);
            String addr = c.getCompound("addr").getString("label");
            Ui.small(g, addr.isEmpty() ? "Adresse non renseignée" : addr, x + 14, cy + 19, w - 30, SOFT);
            if (shows.isEmpty()) Ui.small(g, "Pas de séance à venir", x + 14, cy + 34, w - 30, SOFT);
            else {
                CompoundTag s = shows.get(0);
                int tw = pill(g, ClientCine.hour(s.getLong("at")), x + 14, cy + 32, GOLD, INK);
                Ui.small(g, s.getString("film"), x + 19 + tw, cy + 34, w - 40 - tw, TEXT);
            }
            os.hit(x + 7, cy, w - 14, 48, () -> {
                company = id;
                day = "";
                scroll = 0;
            });
            cy += 54;
        }
        return cy;
    }

    private int pill(GuiGraphics g, String s, int px, int py, int bg, int fg) {
        int pw = (int) (font.width(s) * Ui.snap(g, Ui.SMALL)) + 8;
        Ui.roundRect(g, px, py, pw, 11, 5, bg);
        Ui.scaled(g, s, px + 4, py + 2.5f, Ui.SMALL, fg, false);
        return pw;
    }

    // ------------------------------------------------------------ programme

    private int program(GuiGraphics g, int cy) {
        CompoundTag c = ClientCine.cinema(company);
        if (c == null) {
            company = "";
            return cy;
        }
        CompoundTag a = c.getCompound("addr");
        if (!a.isEmpty()) {
            Ui.small(g, a.getString("label"), x + 10, cy + 3, w - 74, SOFT);
            Ui.pill(g, "Itinéraire", x + w - 60, cy, 52, 13, CARD, GOLD);
            os.hit(x + w - 60, cy, 52, 13, () -> {
                Gps.start(a.getInt("x"), a.getInt("y"), a.getInt("z"), c.getString("name"));
                os.launch("gps", "");
            });
            cy += 19;
        }
        List<CompoundTag> shows = ClientCine.shows(company);
        if (shows.isEmpty()) {
            empty(g, "calendar", "Pas de séance", "Aucune séance en vente pour le moment", cy + 50);
            return cy + 100;
        }
        List<String> days = shows.stream().map(s -> ClientCine.day(s.getLong("at"))).distinct().toList();
        if (!days.contains(day)) day = days.get(0);
        // Jours : retour à la ligne si besoin
        int px = x + 8;
        for (String d : days) {
            int pw = (int) (font.width(d) * Ui.snap(g, Ui.SMALL)) + 10;
            if (px + pw > x + w - 6) {
                px = x + 8;
                cy += 15;
            }
            boolean on = d.equals(day);
            pill(g, d, px, cy, on ? GOLD : CARD, on ? INK : TEXT);
            os.hit(px, cy - 1, pw, 13, () -> {
                day = d;
                scroll = 0;
            });
            px += pw + 1;
        }
        cy += 18;
        cy = note(g, "Horaires en heure réelle", cy) + 4;
        for (CompoundTag s : shows) {
            if (!ClientCine.day(s.getLong("at")).equals(day)) continue;
            int left = s.getInt("rows") * s.getInt("cols") - s.getIntArray("taken").length;
            Ui.roundRect(g, x + 7, cy, w - 14, 46, 9, CARD);
            poster(g, s.getString("film"), x + 12, cy + 5, 25, 36);
            Ui.label(g, "§l" + s.getString("film"), x + 43, cy + 6, w - 56, TEXT);
            Ui.small(g, s.getString("hall") + " · " + ClientCine.length(s.getLong("dur")), x + 43, cy + 18, w - 56, SOFT);
            int tw = pill(g, ClientCine.hour(s.getLong("at")), x + 43, cy + 29, GOLD, INK);
            Ui.small(g, left == 0 ? "Complet" : left + (left > 1 ? " places" : " place"), x + 48 + tw, cy + 31, w - 100 - tw, left == 0 ? RED : left < 6 ? GOLD : SOFT);
            Ui.smallRight(g, money(s.getLong("price")), x + w - 13, cy + 31, TEXT);
            if (left > 0) os.hit(x + 7, cy, w - 14, 46, () -> {
                show = s;
                picked.clear();
                scroll = 0;
            });
            cy += 52;
        }
        return cy;
    }

    private static String money(long cents) {
        return cents == 0 ? "Gratuit" : ClientEco.money(cents);
    }

    private void poster(GuiGraphics g, String film, int px, int py, int pw, int ph) {
        Ui.roundRectV(g, px, py, pw, ph, 4, ClientCine.poster(film, false), ClientCine.poster(film, true));
        Ui.scaled(g, "§l" + film.substring(0, 1).toUpperCase(), px + pw / 2f, py + ph / 2f - 7, 1.6f, 0xE0FFFFFF, true);
    }

    // ------------------------------------------------------------ places

    private int seats(GuiGraphics g, int cy) {
        CompoundTag s = ClientCine.show(company, show.getString("room"), show.getInt("show"), show.getLong("at"));
        if (s == null) { // séance commencée ou retirée de la vente
            show = null;
            return cy;
        }
        show = s;
        int rows = s.getInt("rows"), cols = s.getInt("cols");
        picked.removeIf(i -> ClientCine.taken(s, i));
        Ui.small(g, ClientCine.day(s.getLong("at")) + " à " + ClientCine.hour(s.getLong("at")) + " · " + s.getString("hall"), x + 10, cy, w - 20, GOLD);
        cy += 14;
        // L'écran, puis les rangées
        Ui.round(g, x + 18, cy, w - 36, 3, 1.5f, TEXT, TEXT);
        g.fillGradient(x + 22, cy + 3, x + w - 22, cy + 13, 0x40FFF3DC, 0x00FFF3DC);
        Ui.fit(g, "Écran", x + w / 2f, cy + 6, 60, 0.7f, SOFT, true);
        cy += 20;
        float step = Math.min(15f, (w - 30) / (float) cols), size = step - Math.max(1.5f, step * 0.18f);
        float x0 = x + (w - step * cols) / 2f + 3;
        for (int r = 0; r < rows; r++) {
            Ui.scaled(g, String.valueOf((char) ('A' + r)), x + 5, cy + size / 2 - 3, 0.7f, SOFT, false);
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                boolean taken = ClientCine.taken(s, i), sel = picked.contains(i);
                float sx = x0 + c * step;
                int col = sel ? GOLD : taken ? 0xFF2A2220 : FREE;
                Ui.round(g, sx, cy, size, size, size * 0.3f, col, col);
                if (!taken) os.hit((int) sx, cy, (int) step, (int) step, () -> {
                    if (!picked.remove(i) && picked.size() < MAX) picked.add(i);
                });
            }
            cy += (int) Math.ceil(step);
        }
        cy += 6;
        legend(g, x + 14, cy, FREE, "Libre");
        legend(g, x + 14 + (w - 28) / 3, cy, 0xFF2A2220, "Prise");
        legend(g, x + 14 + 2 * (w - 28) / 3, cy, GOLD, "La tienne");
        cy += 16;
        long total = s.getLong("price") * picked.size();
        StringBuilder names = new StringBuilder();
        for (int i : picked) names.append(names.length() == 0 ? "" : ", ").append(ClientCine.seat(i, cols));
        Ui.small(g, picked.isEmpty() ? "Touche tes places (" + MAX + " au plus)" : (picked.size() > 1 ? "Places " : "Place ") + names, x + 10, cy, w - 20, TEXT);
        cy += 12;
        boolean poor = total > ClientEco.balance(), wait = System.currentTimeMillis() - sentAt < 1500;
        boolean ok = !picked.isEmpty() && !poor && !wait;
        Ui.pill(g, picked.isEmpty() ? "Choisis une place" : poor ? "Solde insuffisant" : total == 0 ? "Réserver" : "Payer " + ClientEco.money(total),
                x + 8, cy, w - 16, 20, ok ? GOLD : CARD, ok ? INK : SOFT);
        if (ok) os.hit(x + 8, cy, w - 16, 20, () -> {
            sentAt = System.currentTimeMillis();
            CompoundTag t = new CompoundTag();
            t.putString("room", s.getString("room"));
            t.putInt("show", s.getInt("show"));
            t.putLong("at", s.getLong("at"));
            t.putIntArray("seats", picked.stream().mapToInt(Integer::intValue).toArray());
            ClientCine.send("cine_book", t);
            picked.clear();
            show = null;
            tab = "tickets";
            scroll = 0;
        });
        return cy + 26;
    }

    private void legend(GuiGraphics g, int lx, int ly, int color, String s) {
        Ui.round(g, lx, ly, 7, 7, 2, color, color);
        Ui.scaled(g, s, lx + 10, ly + 0.5f, 0.7f, SOFT, false);
    }

    // ------------------------------------------------------------ billets

    private int tickets(GuiGraphics g, int cy) {
        if (ClientCine.mine.isEmpty()) {
            empty(g, "card", "Aucun billet", "Tes réservations arrivent ici", cy + 60);
            return cy + 110;
        }
        for (CompoundTag t : ClientCine.mine) {
            Ui.roundRect(g, x + 7, cy, w - 14, 44, 9, CARD);
            poster(g, t.getString("film"), x + 12, cy + 5, 23, 34);
            Ui.label(g, "§l" + t.getString("film"), x + 41, cy + 6, w - 54, TEXT);
            Ui.small(g, ClientCine.day(t.getLong("at")) + " à " + ClientCine.hour(t.getLong("at")), x + 41, cy + 18, w - 54, GOLD);
            Ui.small(g, t.getString("cinema") + " · place " + t.getString("seat"), x + 41, cy + 29, w - 54, SOFT);
            String code = t.getString("code");
            os.hit(x + 7, cy, w - 14, 44, () -> {
                ticket = code;
                confirm = false;
                scroll = 0;
            });
            cy += 50;
        }
        return cy;
    }

    private int ticketView(GuiGraphics g, int cy) {
        CompoundTag t = ClientCine.mine.stream().filter(m -> m.getString("code").equals(ticket)).findFirst().orElse(null);
        if (t == null) {
            ticket = "";
            return cy;
        }
        int bx = x + 10, bw = w - 20, bh = 116;
        Ui.roundRect(g, bx, cy, bw, bh, 9, 0xFFF6EFE8);
        g.fill(bx, cy + 64, bx + bw, cy + 65, 0xFFD6CBC0);
        Ui.circle(g, bx, cy + 64, 5, BG);
        Ui.circle(g, bx + bw, cy + 64, 5, BG);
        Ui.label(g, "§l" + t.getString("film"), bx + 9, cy + 9, bw - 18, INK);
        Ui.small(g, t.getString("cinema") + " · " + t.getString("hall"), bx + 9, cy + 21, bw - 18, 0xFF6E625A);
        Ui.fit(g, "§l" + ClientCine.hour(t.getLong("at")), bx + 9, cy + 35, bw / 2 - 10, 1.4f, INK, false);
        Ui.small(g, ClientCine.day(t.getLong("at")), bx + 9, cy + 51, bw / 2 - 6, 0xFF6E625A);
        Ui.smallRight(g, "Place", bx + bw - 9, cy + 51, 0xFF6E625A);
        String seat = "§l" + t.getString("seat");
        Ui.scaled(g, seat, bx + bw - 9 - font.width(seat) * 1.4f, cy + 35, 1.4f, INK, false);
        // Code-barres décoratif tiré du numéro
        java.util.Random rnd = new java.util.Random(ticket.hashCode());
        for (int px = bx + 12; px < bx + bw - 12; ) {
            int bar = 1 + rnd.nextInt(3);
            g.fill(px, cy + 73, Math.min(px + bar, bx + bw - 12), cy + 97, INK);
            px += bar + 1 + rnd.nextInt(2);
        }
        Ui.fit(g, ticket, x + w / 2f, cy + 102, bw, 0.8f, INK, true);
        cy += bh + 8;
        cy = note(g, "Au contrôle, fais un clic droit sur le scanner : ta place est reconnue. Tu peux aussi imprimer ton billet au distributeur du cinéma.", cy) + 6;
        long left = t.getLong("at") - ClientCine.now();
        if (left > 15 * 60_000L) {
            Ui.pill(g, confirm ? "Confirmer l'annulation" : "Annuler et me faire rembourser", x + 8, cy, w - 16, 18, confirm ? RED : CARD, confirm ? 0xFFFFFFFF : RED);
            os.hit(x + 8, cy, w - 16, 18, () -> {
                if (!confirm) {
                    confirm = true;
                    return;
                }
                CompoundTag c = new CompoundTag();
                c.putString("code", ticket);
                ClientCine.send("cine_cancel", c);
                ticket = "";
                confirm = false;
            });
            cy += 22;
            cy = note(g, "Possible jusqu'à 15 min avant la séance.", cy);
        }
        return cy + 6;
    }
}
