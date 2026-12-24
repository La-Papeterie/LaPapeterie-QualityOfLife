package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.*;

/** iMessage : conversations, bulles, photos et liens. */
public class MessagesApp extends App {
    private String page = "list";
    private long copyId = -1;
    private String conv = "";
    private long viewPid;
    private int scroll;
    private boolean menu;
    private final TextField input = new TextField("iMessage").emoji();
    private final TextField to = new TextField("Numéro ou nom").digits(10);

    public MessagesApp() {
        input.onEnter = v -> send();
        to.digits = false;
        to.maxLen = 32;
        to.onEnter = v -> {
            String n = resolve(v);
            if (n != null) openConv(n);
        };
    }

    private final com.minephone.client.Groups.Picker picker = new com.minephone.client.Groups.Picker();
    private final com.minephone.client.Groups.Manager manager = new com.minephone.client.Groups.Manager();

    @Override
    public void open(String arg) {
        if (arg.startsWith("card:")) {
            // Fiche contact à partager : on choisit la conversation, elle y est envoyée.
            pendingCard = arg.substring(5);
            page = "pickConv";
            scroll = 0;
            return;
        }
        if (arg.startsWith("conv:")) openConv(arg.substring(5));
        if (com.minephone.client.Groups.is(arg)) openConv(arg);
    }

    /** Fiche contact (numéro|nom) en attente d'envoi. */
    private String pendingCard;

    private void sendCard(String dest, String card) {
        CompoundTag t = ClientPhone.action("send_msg");
        t.putString("to", dest);
        t.putString("type", "contact");
        t.putString("text", card);
        Net.toServer(t);
    }

    private void openConv(String num) {
        conv = num;
        page = "conv";
        scroll = 0;
        menu = false;
        ClientPhone.viewing = num;
        os.focused = input;
        if (!com.minephone.client.GpsShare.pending.isEmpty()) input.value = com.minephone.client.GpsShare.take();
        if (pendingCard != null) {
            sendCard(num, pendingCard);
            pendingCard = null;
        }
        PhoneScreen.MessagesUnread.markSeen(num);
    }

    @Override
    public void tick() {
        if (page.equals("conv") && os.focused == input && !input.value.isBlank()) ClientPhone.sendTyping("msg", conv);
    }

    @Override
    public void close() {
        ClientPhone.viewing = "";
    }

    private static String resolve(String v) {
        String d = v.replaceAll("\\D", "");
        if (d.length() == 10) return d;
        for (String k : ClientPhone.contacts.getAllKeys())
            if (ClientPhone.contacts.getString(k).equalsIgnoreCase(v.trim())) return k;
        return null;
    }

    private void send() {
        String txt = input.value.trim();
        if (txt.isEmpty() || conv.isEmpty()) return;
        if (!ClientPhone.online()) {
            ClientPhone.notify("messages", "Messages", "Pas de réseau : message non envoyé");
            return;
        }
        CompoundTag t = ClientPhone.action("send_msg");
        t.putString("to", conv);
        boolean link = txt.matches("(?i)^(https?://|www\\.)\\S+$") || txt.matches("(?i)^\\S+\\.(com|fr|net|org|io|tv|be|gg)(/\\S*)?$");
        t.putString("type", link ? "link" : "text");
        t.putString("text", txt);
        Net.toServer(t);
        input.value = "";
        scroll = 0;
    }

    @Override
    public boolean back() {
        if (page.equals("ginfo")) {
            page = "conv";
            os.focused = null;
            return true;
        }
        if (page.equals("group")) {
            page = "new";
            os.focused = null;
            return true;
        }
        pendingCard = null;
        if (page.equals("photo") || page.equals("pick") || page.equals("pickContact")) {
            page = "conv";
            return true;
        }
        if (!page.equals("list")) {
            page = "list";
            ClientPhone.viewing = "";
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (page.equals("ginfo")) {
            manager.scroll(d);
            return true;
        }
        scroll = Math.max(0, scroll + (int) (d * 12 * (page.equals("conv") ? 1 : -1)));
        return true;
    }

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        if (!page.equals("conv") && !page.equals("list")) return false;
        scroll = Math.max(0, scroll + (int) Math.round(page.equals("conv") ? dy : -dy));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        mouseX = mx;
        mouseY = my;
        switch (page) {
            case "conv" -> renderConv(g);
            case "new" -> renderNew(g);
            case "group" -> {
                navBar(g, "Nouveau groupe", "Retour", () -> page = "new", null, null);
                picker.render(os, g, "msg", x, y + TOP + 20, w, h - TOP - 20, new ArrayList<>(ClientPhone.contacts.getAllKeys()),
                        ClientPhone::name, Ui.BLUE, () -> page = "list");
            }
            case "ginfo" -> {
                navBar(g, "Infos du groupe", "Retour", () -> page = "conv", null, null);
                manager.render(os, g, "msg", x, y + TOP + 20, w, h - TOP - 20, ClientPhone.number,
                        new ArrayList<>(ClientPhone.contacts.getAllKeys()), ClientPhone::name, Ui.BLUE, () -> page = "list");
            }
            case "pick" -> renderPick(g);
            case "pickContact" -> renderPickContact(g, false);
            case "pickConv" -> renderPickContact(g, true);
            case "photo" -> renderPhoto(g);
            default -> renderList(g);
        }
    }

    // ----- Liste -----

    private static final int LINE = 32;

    private void renderList(GuiGraphics g) {
        Map<String, CompoundTag> last = new LinkedHashMap<>();
        for (CompoundTag m : ClientPhone.msgs) {
            String other = com.minephone.client.Groups.is(m.getString("t")) ? m.getString("t")
                    : m.getString("f").equals(ClientPhone.number) ? m.getString("t") : m.getString("f");
            last.remove(other);
            last.put(other, m);
        }
        List<Map.Entry<String, CompoundTag>> convs = new ArrayList<>(last.entrySet());
        convs.sort((a, b) -> Long.compare(b.getValue().getLong("id"), a.getValue().getLong("id")));
        int top = y + TOP + 28;
        os.pushClip(g, x, top, x + w, y + h);
        int ry = top - scroll;
        for (var e : convs) {
            String num = e.getKey();
            CompoundTag m = e.getValue();
            boolean unread = !m.getString("f").equals(ClientPhone.number)
                    && m.getLong("id") > PhoneScreen.MessagesUnread.seenOf(num, ClientPhone.settings().getLong("seenMsgs"));
            if (ry > top - LINE && ry < y + h) {
                if (unread) Ui.circle(g, x + 5, ry + 16, 2, Ui.BLUE);
                contactAvatar(g, num, ClientPhone.name(num), x + 10, ry + 5, 22);
                int dw = Ui.smallRight(g, Ui.when(m.getLong("ts")), x + w - 7, ry + 7, unread ? Ui.BLUE : Ui.sub());
                String n = ClientPhone.name(num);
                Ui.fit(g, font.width(n) > (w - 54 - dw) * 1.5f ? Ui.cut(font, n, (int) ((w - 54 - dw) * 1.45f)) : n, x + 38, ry + 6, w - 50 - dw, 1f, Ui.fg(), false);
                Ui.small(g, preview(m), x + 38, ry + 18, w - 46, unread ? Ui.fg() : Ui.sub());
                g.fill(x + 38, ry + LINE - 1, x + w, ry + LINE, Ui.sep());
            }
            os.hit(x, ry, w, LINE, () -> openConv(num));
            ry += LINE;
        }
        if (convs.isEmpty()) empty(g, "message", "Aucune conversation", "Touche le crayon pour écrire à un contact.", y + h / 2);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, convs.size() * LINE + 14 - (y + h - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        largeTitle(g, "Messages", y + TOP + 7);
        titleButton(g, "compose", 0, () -> {
            page = "new";
            to.value = "";
            os.focused = to;
        });
        if (!ClientPhone.online()) {
            Ui.roundRect(g, x + 14, y + h - 30, w - 28, 16, 8, Ui.RED);
            Ui.fit(g, ClientPhone.hasSim() ? "Hors réseau" : "Insère une carte SIM", x + w / 2f, y + h - 25, w - 36, Ui.SMALL, 0xFFFFFFFF, true);
        }
    }

    public static String preview(CompoundTag m) {
        String p = switch (m.getString("ty")) {
            case "photo" -> "Photo";
            case "contact" -> "Fiche contact : " + m.getString("tx").replaceFirst("^\\d+\\|", "");
            case "items" -> com.minephone.client.gui.ItemList.preview();
            case "link" -> m.getString("tx");
            default -> m.getString("tx");
        };
        return (m.getString("f").equals(ClientPhone.number) ? "Vous : " : "") + p;
    }

    /** Avatar d'un numéro : la photo choisie pour ce contact, sinon l'initiale. */
    static void contactAvatar(GuiGraphics g, String num, String name, int ax, int ay, int s) {
        contactAvatar(g, num, name, ax, ay, s, Ui.bg());
    }

    /** Avatar d'un contact, coins masqués avec la couleur du fond {@code mask}. */
    public static void contactAvatar(GuiGraphics g, String num, String name, int ax, int ay, int s, int mask) {
        long pid = ClientPhone.contactPics.getLong(num);
        var ph = pid > 0 ? com.minephone.client.PhotoCache.get(pid) : null;
        if (ph == null) {
            avatar(g, name, ax, ay, s);
            return;
        }
        int side = Math.min(ph.w(), ph.h());
        g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
        Ui.cornerMask(g, ax, ay, s, s, s / 2, mask);
    }

    /** Avatar du propriétaire du téléphone : sa photo de profil (Réglages), sinon l'initiale. */
    static void ownerAvatar(GuiGraphics g, String name, int ax, int ay, int s, int mask) {
        long pid = ClientPhone.phoneTag().getLong("ownerPfp");
        var ph = pid > 0 ? com.minephone.client.PhotoCache.get(pid) : null;
        if (ph == null) {
            avatar(g, name, ax, ay, s);
            return;
        }
        int side = Math.min(ph.w(), ph.h());
        g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
        Ui.cornerMask(g, ax, ay, s, s, s / 2, mask);
    }

    static void avatar(GuiGraphics g, String name, int ax, int ay, int s) {
        int hash = Math.abs(name.hashCode());
        int[] cols = {0xFF8E8E93, 0xFF5E5CE6, 0xFF30B0C7, 0xFFFF9F0A, 0xFF34C759, 0xFFFF375F};
        Ui.roundRectV(g, ax, ay, s, s, s / 2, Ui.shade(cols[hash % cols.length], 1.2f), cols[hash % cols.length]);
        String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        if (Character.isDigit(ini.charAt(0))) ini = "#";
        float k = Math.max(0.75f, s / 22f);
        if (ini.equals("#")) Icons.draw(g, "person", ax + s / 2f, ay + s / 2f, s * 0.62f, 0xFFFFFFFF);
        else Ui.scaled(g, ini, ax + s / 2f + 0.4f, ay + s / 2f - 3.5f * k, k, 0xFFFFFFFF, true);
    }

    // ----- Nouveau -----

    private void renderNew(GuiGraphics g) {
        navBar(g, "Nouveau message", "Retour", () -> page = "list", null, null);
        int fy = y + TOP + 25;
        Ui.text(g, "À :", x + 8, fy + 4, Ui.sub());
        to.render(os, g, x + 24, fy, w - 30, 16, Ui.card());
        int ry = fy + 22;
        actionRow(g, ry, 0, "people", "Nouveau groupe", Ui.BLUE, () -> {
            picker.reset();
            page = "group";
            os.focused = picker.name;
        });
        ry += ROW + 6;
        int found = 0;
        String q = to.value.toLowerCase();
        for (String k : ClientPhone.contacts.getAllKeys()) {
            String n = ClientPhone.contacts.getString(k);
            if (!q.isEmpty() && !n.toLowerCase().contains(q) && !k.contains(q)) continue;
            personRow(g, k, n, ry, () -> openConv(k));
            found++;
            ry += 24;
            if (ry > y + h - 58) break;
        }
        if (found == 0 && resolve(to.value) == null)
            empty(g, "people", ClientPhone.contacts.isEmpty() ? "Aucun contact" : "Aucun résultat", "Tape un numéro à 10 chiffres pour écrire à quelqu'un d'autre.", y + h / 2 + 10);
        String n = resolve(to.value);
        if (n != null) button(g, "Écrire à " + ClientPhone.name(n), x + 10, y + h - 34, w - 20, 18, Ui.BLUE, () -> openConv(n));
    }

    /** Ligne d'une personne : photo, nom, numéro. */
    private void personRow(GuiGraphics g, String num, String n, int ry, Runnable click) {
        contactAvatar(g, num, n, x + 10, ry + 2, 19);
        Ui.label(g, n, x + 35, ry + 4, w - 44, Ui.fg());
        Ui.small(g, com.minephone.item.SimCardItem.format(num), x + 35, ry + 13, w - 44, Ui.sub());
        g.fill(x + 35, ry + 23, x + w, ry + 24, Ui.sep());
        os.hit(x, ry, w, 24, click);
    }

    // ----- Conversation -----

    private record Item(CompoundTag m, int hgt, List<String> lines, int bw, int bh, List<com.minephone.client.gui.ItemList.Group> groups) {}
    private int mouseX, mouseY;

    private void renderConv(GuiGraphics g) {
        ClientPhone.viewing = conv;
        int maxW = w * 3 / 4;
        List<Item> items = new ArrayList<>();
        int total = 0;
        for (CompoundTag m : ClientPhone.msgs) {
            boolean grpConv = com.minephone.client.Groups.is(conv);
            boolean mine = m.getString("f").equals(ClientPhone.number) && m.getString("t").equals(conv);
            boolean theirs = grpConv ? m.getString("t").equals(conv) && !mine
                    : m.getString("f").equals(conv) && m.getString("t").equals(ClientPhone.number);
            if (!mine && !theirs) continue;
            if (m.getString("ty").equals("photo")) {
                var p = PhotoCache.get(m.getLong("p"));
                int bw = maxW, bh = p == null ? maxW * 9 / 16 : Math.min(maxW * p.h() / Math.max(1, p.w()), maxW * 4 / 3);
                if (p != null && p.h() > p.w()) bw = bh * p.w() / p.h();
                items.add(new Item(m, bh + 6, null, bw, bh, null));
                total += bh + 6;
            } else if (m.getString("ty").equals("contact")) {
                items.add(new Item(m, 44, null, Math.min(maxW + 20, w - 16), 40, null));
                total += 44;
            } else if (m.getString("ty").equals("items")) {
                var groups = com.minephone.client.gui.ItemList.parse(m.getString("tx"));
                int bw = w - 16, bh = com.minephone.client.gui.ItemList.height(font, groups, bw - 12) + 8;
                items.add(new Item(m, bh + 4, null, bw, bh, groups));
                total += bh + 4;
            } else {
                List<String> lines = new ArrayList<>(Ui.wrap(font, m.getString("tx"), maxW - 12));
                if (theirs && grpConv) lines.add(0, "§l" + Ui.clip(font, ClientPhone.name(m.getString("f")), maxW - 12));
                if (com.minephone.client.GpsShare.parse(m.getString("tx")) != null) lines.add("§nY aller avec le GPS");
                int bw = 0;
                for (String l : lines) bw = Math.max(bw, font.width(l));
                int bh = lines.size() * 10 + 8;
                items.add(new Item(m, bh + 4, lines, bw + 14, bh, null));
                total += bh + 4;
            }
        }
        if (!items.isEmpty() && items.get(items.size() - 1).m().getLong("id") > 0) PhoneScreen.MessagesUnread.markSeen(conv);
        // « Envoyé » / « Lu » sous mon dernier message, et bulle « ••• » si l'autre écrit.
        CompoundTag lastMsg = items.isEmpty() ? null : items.get(items.size() - 1).m();
        boolean showStatus = lastMsg != null && lastMsg.getString("f").equals(ClientPhone.number);
        boolean typing = ClientPhone.isTyping("msg", conv);
        if (showStatus) total += 10;
        if (typing) total += 20;
        int top = y + TOP + 19, bottom = y + h - 30;
        int view = bottom - top;
        scroll = Math.max(0, Math.min(scroll, total - view + 10));
        com.minephone.client.gui.ItemList.Entry hovered = null;
        os.pushClip(g, x, top, x + w, bottom);
        // scroll = 0 : derniers messages en bas ; plus on remonte, plus on voit les anciens.
        int cy = total + 10 <= view ? top + 6 : bottom - 4 - total + scroll;
        for (Item it : items) {
            CompoundTag m = it.m();
            boolean mine = m.getString("f").equals(ClientPhone.number);
            int bx = mine ? x + w - it.bw() - 6 : x + 6;
            String ty = m.getString("ty");
            if (ty.equals("items")) {
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
                var h = com.minephone.client.gui.ItemList.render(g, font, it.groups(), bx + 6, cy + 5, it.bw() - 12,
                        mouseX, mouseY, Ui.BLUE, Ui.fg());
                if (h != null && mouseY >= top && mouseY < bottom) hovered = h;
            } else if (ty.equals("contact")) {
                String[] cd = m.getString("tx").split("\\|", 2);
                String cnum = cd[0], cname = cd.length > 1 ? cd[1] : cd[0];
                boolean known = ClientPhone.contacts.contains(cnum);
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 9, Ui.field());
                contactAvatar(g, cnum, cname, bx + 6, cy + 4, 19, Ui.field());
                Ui.label(g, cname, bx + 30, cy + 6, it.bw() - 36, Ui.fg());
                Ui.small(g, com.minephone.item.SimCardItem.format(cnum), bx + 30, cy + 15, it.bw() - 36, Ui.sub());
                g.fill(bx, cy + 26, bx + it.bw(), cy + 27, Ui.sep());
                Ui.fit(g, known ? "Voir la fiche" : "Ajouter aux contacts", bx + it.bw() / 2f, cy + 30, it.bw() - 8, Ui.SMALL, Ui.BLUE, true);
                String card = m.getString("tx");
                os.hit(bx, cy, it.bw(), it.bh(), () -> os.launch("phone", "card:" + card));
            } else if (ty.equals("photo")) {
                var p = PhotoCache.get(m.getLong("p"));
                if (p != null) g.blit(p.tex(), bx, cy, it.bw(), it.bh(), 0, 0, p.w(), p.h(), p.w(), p.h());
                else {
                    Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 9, Ui.field());
                    spinner(g, bx + it.bw() / 2f, cy + it.bh() / 2f, 6, Ui.GRAY);
                }
                Ui.cornerMask(g, bx, cy, it.bw(), it.bh(), 9, Ui.bg());
                long pid = m.getLong("p");
                os.hit(bx, cy, it.bw(), it.bh(), () -> {
                    viewPid = pid;
                    page = "photo";
                });
                os.rhit(bx, cy, it.bw(), it.bh(), () -> ClientPhone.keepPhotoMenu(os, pid));
            } else {
                int col = mine ? Ui.BLUE : Ui.field();
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, col);
                int tc = mine ? 0xFFFFFFFF : Ui.fg();
                int ly = cy + 4;
                for (String l : it.lines()) {
                    String s = ty.equals("link") ? "§n" + l : l;
                    g.drawString(font, s, bx + 7, ly, ty.equals("link") && !mine ? Ui.BLUE : tc, false);
                    ly += 10;
                }
                String txt = m.getString("tx");
                long mid = m.getLong("id");
                if (com.minephone.client.GpsShare.parse(txt) != null) {
                    os.hit(bx, cy, it.bw(), it.bh(), () -> com.minephone.client.GpsShare.go(os, txt));
                } else if (ty.equals("link")) {
                    os.hit(bx, cy, it.bw(), it.bh(), () -> os.launch("internet", txt));
                } else {
                    // Toucher une bulle : bouton « Copier » (presse-papiers).
                    os.hit(bx, cy, it.bw(), it.bh(), () -> copyId = copyId == mid ? -1 : mid);
                }
                if (copyId == mid) {
                    String lbl = "Copier";
                    int pw = (int) (font.width(lbl) * Ui.snap(g, Ui.SMALL)) + 12;
                    int px = mine ? Math.max(x + 2, bx - pw - 4) : Math.min(x + w - pw - 2, bx + it.bw() + 4);
                    {
                        Ui.roundRect(g, px, cy + it.bh() / 2 - 7, pw, 14, 7, 0xF03A3A3C);
                        Ui.scaled(g, lbl, px + pw / 2f, cy + it.bh() / 2 - 3, Ui.SMALL, 0xFFFFFFFF, true);
                        os.hit(px, cy + it.bh() / 2 - 7, pw, 14, () -> {
                            net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(txt);
                            ClientPhone.notify("messages", "iMessage", "Texte copié");
                            copyId = -1;
                        });
                    }
                }
            }
            cy += it.hgt();
        }
        if (showStatus) {
            CompoundTag rd = ClientPhone.reads.getCompound(conv);
            boolean read = rd.getLong("id") >= lastMsg.getLong("id");
            String st = read ? "Lu à " + Ui.time(rd.getLong("ts")) : "Envoyé";
            Ui.smallRight(g, st, x + w - 8, cy - 1, Ui.sub());
            cy += 10;
        }
        if (typing) {
            int bw = 30;
            Ui.roundRect(g, x + 6, cy, bw, 16, 8, Ui.field());
            long t = System.currentTimeMillis() / 250;
            for (int i = 0; i < 3; i++) {
                int dy = (t % 3) == i ? -1 : 0;
                Ui.circle(g, x + 14 + i * 7, cy + 8 + dy, 2, Ui.GRAY);
            }
            cy += 20;
        }
        if (items.isEmpty() && !typing) empty(g, "message", "Nouvelle conversation", "Écris ton premier message.", (top + bottom) / 2);
        os.popClip(g);
        com.minephone.client.gui.ItemList.tooltip(g, font, hovered, mouseX, mouseY);
        // Barre de navigation
        if (com.minephone.client.Groups.is(conv)) {
            navBar(g, ClientPhone.name(conv), "", this::back, "@info", () -> {
                manager.open("msg", conv);
                page = "ginfo";
            });
            Icons.draw(g, "phone", x + w - 30, y + TOP + 9, 11, Ui.BLUE);
            os.hit(x + w - 38, y + TOP, 16, 18, () -> com.minephone.client.Groups.call("msg", conv));
        }
        else navBar(g, ClientPhone.name(conv), "", this::back, "@phone", () -> {
            com.minephone.client.gui.apps.PhoneApp.call(conv);
        });
        // Saisie
        g.fill(x, bottom, x + w, y + h, Ui.bg());
        Ui.circle(g, x + 13, bottom + 11, 8, menu ? Ui.BLUE : Ui.field());
        Icons.draw(g, "plus", x + 13, bottom + 11, 10, menu ? 0xFFFFFFFF : Ui.sub());
        os.hit(x + 4, bottom + 3, 16, 16, () -> menu = !menu);
        input.render(os, g, x + 24, bottom + 3, w - 50, 16, Ui.card());
        Ui.circle(g, x + w - 14, bottom + 11, 8, input.value.isBlank() ? Ui.GRAY : Ui.BLUE);
        Icons.draw(g, "send", x + w - 14.5f, bottom + 11.5f, 10, 0xFFFFFFFF);
        os.hit(x + w - 22, bottom + 3, 16, 16, this::send);
        if (menu) {
            int my0 = bottom - 64;
            Ui.roundRect(g, x + 5, my0 - 1, 112, 62, 10, 0x28000000);
            Ui.roundRect(g, x + 6, my0, 110, 60, 9, Ui.card());
            String[][] opts = {{"camera", "Appareil photo"}, {"photo", "Photos"}, {"person", "Contact"}};
            for (int i = 0; i < 3; i++) {
                Icons.draw(g, opts[i][0], x + 18, my0 + 10 + i * 20, 11, Ui.BLUE);
                Ui.small(g, opts[i][1], x + 30, my0 + 7 + i * 20, 82, Ui.fg());
                if (i > 0) g.fill(x + 30, my0 + i * 20, x + 116, my0 + i * 20 + 1, Ui.sep());
            }
            os.hit(x + 6, my0 + 40, 110, 20, () -> {
                menu = false;
                page = "pickContact";
                scroll = 0;
            });
            os.hit(x + 6, my0, 110, 20, () -> {
                menu = false;
                CompoundTag ctx = new CompoundTag();
                ctx.putString("kind", "msg");
                ctx.putString("to", conv);
                CameraMode.enter(ctx);
            });
            os.hit(x + 6, my0 + 20, 110, 20, () -> {
                menu = false;
                page = "pick";
                scroll = 0;
            });
        }
    }

    // ----- Fiche contact : choisir le contact (à envoyer) ou la conversation (où l'envoyer) -----

    private void renderPickContact(GuiGraphics g, boolean conversation) {
        navBar(g, conversation ? "Envoyer la fiche à…" : "Partager un contact", "Annuler", () -> {
            page = conversation ? "list" : "conv";
            pendingCard = null;
        }, null, null);
        int top = y + TOP + 22;
        os.pushClip(g, x, top, x + w, y + h - 6);
        int ry = top - scroll;
        List<String> keys = new ArrayList<>(ClientPhone.contacts.getAllKeys());
        keys.sort((a, b) -> ClientPhone.contacts.getString(a).compareToIgnoreCase(ClientPhone.contacts.getString(b)));
        if (conversation && pendingCard != null) keys.removeIf(k -> pendingCard.startsWith(k + "|"));
        for (String k : keys) {
            String n = ClientPhone.contacts.getString(k);
            personRow(g, k, n, ry, () -> {
                if (conversation) openConv(k);
                else {
                    sendCard(conv, k + "|" + n);
                    page = "conv";
                }
            });
            ry += 24;
        }
        if (keys.isEmpty()) empty(g, "people", "Aucun contact", null, y + h / 2);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, keys.size() * 24 + 10 - (y + h - top)));
    }

    // ----- Choisir une photo -----

    private void renderPick(GuiGraphics g) {
        navBar(g, "Choisir une photo", "Annuler", () -> page = "conv", null, null);
        PhotosApp.grid(this, os, g, x, y + TOP + 20, w, h - TOP - 30, scroll, pid -> {
            CompoundTag t = ClientPhone.action("send_msg");
            t.putString("to", conv);
            t.putString("type", "photo");
            t.putLong("pid", pid);
            Net.toServer(t);
            page = "conv";
            scroll = 0;
        });
    }

    private void renderPhoto(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        PhotosApp.fit(g, viewPid, x, y + TOP + 20, w, h - TOP - 40);
        long vp = viewPid;
        os.rhit(x, y + TOP + 20, w, h - TOP - 40, () -> ClientPhone.keepPhotoMenu(os, vp));
        Ui.fit(g, "Clic droit : enregistrer la photo", x + w / 2f, y + h - 18, w - 16, Ui.SMALL, 0xFF8E8E93, true);
        Icons.draw(g, "left", x + 8, y + TOP + 8, 10, 0xFFFFFFFF);
        Ui.small(g, "Retour", x + 15, y + TOP + 5, 50, 0xFFFFFFFF);
        os.hit(x, y + TOP, 60, 16, () -> page = "conv");
    }

    @Override
    public boolean lightStatus() {
        return page.equals("photo") || Ui.dark();
    }
}
