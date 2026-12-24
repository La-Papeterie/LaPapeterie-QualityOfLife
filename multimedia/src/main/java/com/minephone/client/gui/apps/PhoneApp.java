package com.minephone.client.gui.apps;

import com.minephone.Secours;
import com.minephone.client.ClientPhone;
import com.minephone.client.ClientUrgences;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.item.SimCardItem;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/** Téléphone : récents, contacts (ajout/suppression), clavier. */
public class PhoneApp extends App {
    private String tab = "keypad";
    private String page = "";
    private String detail = "";
    private boolean fromRecents;
    private String dial = "";
    private int scroll, dscroll;
    private final TextField name = new TextField("Nom");
    private final TextField num = new TextField("Numéro (10 chiffres)").digits(10);
    private final TextField addr = new TextField("Adresse (rechercher dans le GPS)");
    /** Adresse choisie pour le contact en cours d'édition (null = aucune). */
    private CompoundTag addrSel;

    /** Prépare le formulaire pour un contact (adresse existante comprise). */
    private void loadAddr(String n) {
        CompoundTag a = ClientPhone.contactAddr.getCompound(n);
        addrSel = a.contains("label") ? a.copy() : null;
        addr.value = addrSel == null ? "" : addrSel.getString("label");
    }

    public static void call(String n) {
        call(n, false);
    }

    /** Appel audio ou FaceTime. */
    public static void call(String n, boolean ft) {
        if (!Secours.service(n).isEmpty()) {
            ClientUrgences.appelle(n, "");
            return;
        }
        if (!ClientPhone.online()) {
            ClientPhone.notify("phone", "Téléphone", ClientPhone.hasSim() ? "Pas de réseau" : "Aucune carte SIM");
            return;
        }
        CompoundTag t = ClientPhone.action("call");
        t.putString("to", n);
        t.putBoolean("ft", ft);
        Net.toServer(t);
    }

    @Override
    public void open(String arg) {
        ClientPhone.settings().putLong("seenCalls", System.currentTimeMillis());
        ClientPhone.saveSettings();
        if (!ClientPhone.calls.isEmpty()) tab = "recents";
        if (arg.startsWith("card:")) {
            // Fiche contact reçue par message : la fiche si le numéro est connu, sinon l'ajout prérempli.
            String[] cd = arg.substring(5).split("\\|", 2);
            if (cd[0].length() != 10) return;
            detail = cd[0];
            fromRecents = false;
            tab = "contacts";
            if (ClientPhone.contacts.contains(detail)) page = "detail";
            else {
                num.value = cd[0];
                name.value = cd.length > 1 ? cd[1] : "";
                loadAddr("");
                page = "add";
            }
        }
    }

    @Override
    public boolean back() {
        if (page.equals("pic")) {
            page = "detail";
            return true;
        }
        if (!page.isEmpty()) {
            page = "";
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (page.equals("detail")) dscroll = Math.max(0, dscroll - (int) (d * 14));
        else scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean chr(char c) {
        if (tab.equals("keypad") && page.isEmpty() && (Character.isDigit(c)) && dial.length() < 10) {
            dial += c;
            return true;
        }
        return false;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (tab.equals("keypad") && page.isEmpty()) {
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE && !dial.isEmpty()) {
                dial = dial.substring(0, dial.length() - 1);
                return true;
            }
            if ((key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) && (dial.length() == 10 || !Secours.service(dial).isEmpty())) {
                if (dial.length() == 10) call(dial);
                else os.launch("urgences", dial);
                return true;
            }
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (page.equals("add")) {
            renderAdd(g);
            return;
        }
        if (page.equals("detail")) {
            renderDetail(g);
            return;
        }
        if (page.equals("pic")) {
            renderPic(g);
            return;
        }
        switch (tab) {
            case "recents" -> renderRecents(g);
            case "contacts" -> renderContacts(g);
            default -> renderKeypad(g);
        }
        tabBar(g, new String[][]{{"recents", "clock", "Récents"}, {"contacts", "person", "Contacts"}, {"keypad", "keypad", "Clavier"}}, tab, t -> {
            tab = t;
            scroll = 0;
        });
    }

    private void openDetail(String n, boolean recents) {
        detail = n;
        fromRecents = recents;
        dscroll = 0;
        page = "detail";
    }

    private void renderKeypad(GuiGraphics g) {
        String shown = SimCardItem.format(dial.length() == 10 ? dial : "").isEmpty() ? dial : SimCardItem.format(dial);
        Ui.fit(g, shown, x + w / 2f, y + TOP + 20, w - 16, 1.7f, Ui.fg(), true);
        if (dial.length() == 10 && ClientPhone.contacts.contains(dial))
            Ui.fit(g, ClientPhone.contacts.getString(dial), x + w / 2f, y + TOP + 40, w - 20, Ui.SMALL, Ui.sub(), true);
        else if (!dial.isEmpty()) {
            Ui.fit(g, "Ajouter aux contacts", x + w / 2f, y + TOP + 40, w - 20, Ui.SMALL, Ui.BLUE, true);
            os.hit(x + w / 4, y + TOP + 36, w / 2, 14, () -> {
                num.value = dial;
                name.value = "";
                loadAddr(""); page = "add";
                os.focused = name;
            });
        }
        int bs = Math.min(w / 5, 30), gap = bs / 3;
        int kx = x + (w - bs * 3 - gap * 2) / 2, ky = y + TOP + 56;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        for (int i = 0; i < 12; i++) {
            int bx = kx + (i % 3) * (bs + gap), by = ky + (i / 3) * (bs + gap / 2);
            String k = keys[i];
            Ui.circle(g, bx + bs / 2, by + bs / 2, bs / 2, Ui.field());
            Ui.scaled(g, k, bx + bs / 2f, by + bs / 2f - (LETTERS[i].isEmpty() ? 6 : 8), 1.5f, Ui.fg(), true);
            Ui.scaled(g, LETTERS[i], bx + bs / 2f, by + bs / 2f + 6, 0.5f, Ui.sub(), true);
            os.hit(bx, by, bs, bs, () -> {
                if (Character.isDigit(k.charAt(0)) && dial.length() < 10) dial += k;
            });
        }
        int cy = ky + 4 * (bs + gap / 2) + 2;
        Ui.circle(g, x + w / 2, cy + bs / 2, bs / 2, Ui.GREEN);
        Icons.draw(g, "phone", x + w / 2f, cy + bs / 2f, bs * 0.55f, 0xFFFFFFFF);
        os.hit(x + w / 2 - bs / 2, cy, bs, bs, () -> {
            if (dial.length() == 10) call(dial);
            else if (!Secours.service(dial).isEmpty()) os.launch("urgences", dial);
            else ClientPhone.notify("phone", "Téléphone", "Un numéro compte 10 chiffres");
        });
        if (!dial.isEmpty()) {
            Icons.draw(g, "backspace", x + w / 2f + bs + gap, cy + bs / 2f, 16, Ui.GRAY);
            os.hit(x + w / 2 + bs / 2 + gap / 2, cy, bs, bs, () -> dial = dial.substring(0, dial.length() - 1));
        }
        Ui.fit(g, "Mon numéro : " + (ClientPhone.number.isEmpty() ? "—" : SimCardItem.format(ClientPhone.number)),
                x + w / 2f, y + TOP + 4, w - 16, Ui.SMALL, Ui.sub(), true);
    }

    private static final String[] LETTERS = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "+", ""};

    private void renderRecents(GuiGraphics g) {
        int top = y + TOP + 28, bottom = y + h - TABS;
        largeTitle(g, "Récents", y + TOP + 7);
        os.pushClip(g, x, top, x + w, bottom);
        int ry = top + 2 - scroll;
        List<CompoundTag> calls = new ArrayList<>(ClientPhone.calls);
        java.util.Collections.reverse(calls);
        for (CompoundTag c : calls) {
            boolean out = c.getString("f").equals(ClientPhone.number);
            String other = out ? c.getString("t") : c.getString("f");
            boolean missed = !out && c.getString("st").equals("missed");
            if (ry > top - 28 && ry < bottom) {
                MessagesApp.contactAvatar(g, other, ClientPhone.name(other), x + 8, ry + 4, 20);
                int dw = Ui.smallRight(g, Ui.when(c.getLong("ts")), x + w - 8, ry + 6, Ui.sub());
                Ui.label(g, ClientPhone.name(other), x + 34, ry + 6, w - 46 - dw, missed ? Ui.RED : Ui.fg());
                String sub = (out ? "Sortant" : "Entrant") + (c.getString("st").equals("ok") ? " · " + Ui.duration(c.getInt("dur") * 1000L)
                        : c.getString("st").equals("busy") ? " · occupé" : c.getString("st").equals("declined") ? " · refusé" : " · manqué");
                Icons.draw(g, out ? "arrow_out" : "arrow_in", x + 37, ry + 18.5f, 7, missed ? Ui.RED : Ui.sub());
                Ui.small(g, sub, x + 43, ry + 16, w - 80, Ui.sub());
                Icons.draw(g, "phone", x + w - 13, ry + 18.5f, 9, Ui.BLUE);
                g.fill(x + 34, ry + 27, x + w, ry + 28, Ui.sep());
            }
            os.hit(x, ry, w, 28, () -> openDetail(other, true));
            os.hit(x + w - 24, ry + 12, 24, 15, () -> call(other));
            ry += 28;
        }
        if (calls.isEmpty()) empty(g, "clock", "Aucun appel récent", "Tes appels passés, reçus et manqués s'affichent ici.", y + h / 2 - 10);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, calls.size() * 28 + 6 - (bottom - top)));
    }

    private void renderContacts(GuiGraphics g) {
        largeTitle(g, "Contacts", y + TOP + 7);
        titleButton(g, "plus", 0, () -> {
            num.value = "";
            name.value = "";
            loadAddr("");
            page = "add";
            os.focused = name;
        });
        int top = y + TOP + 28, bottom = y + h - TABS;
        // Ma fiche
        Ui.roundRect(g, x + 6, top, w - 12, 28, 8, Ui.card());
        String me = ClientPhone.phoneTag().getString("owner");
        if (me.isEmpty()) me = net.minecraft.client.Minecraft.getInstance().getUser().getName();
        MessagesApp.ownerAvatar(g, me, x + 11, top + 4, 20, Ui.card());
        Ui.label(g, me, x + 37, top + 6, w - 50, Ui.fg());
        Ui.small(g, "Ma fiche" + (ClientPhone.number.isEmpty() ? "" : " · " + SimCardItem.format(ClientPhone.number)), x + 37, top + 16, w - 48, Ui.sub());
        top += 32;
        os.pushClip(g, x, top, x + w, bottom);
        List<String> keys = new ArrayList<>(ClientPhone.contacts.getAllKeys());
        keys.sort((a, b) -> ClientPhone.contacts.getString(a).compareToIgnoreCase(ClientPhone.contacts.getString(b)));
        int ry = top - scroll;
        for (String k : keys) {
            String n = ClientPhone.contacts.getString(k);
            if (ry > top - 22 && ry < bottom) {
                MessagesApp.contactAvatar(g, k, n, x + 11, ry + 2, 17);
                if (ClientPhone.online.contains(k)) {
                    Ui.circle(g, x + 26, ry + 17, 4, Ui.bg());
                    Ui.circle(g, x + 26, ry + 17, 3, Ui.GREEN);
                }
                Ui.label(g, n, x + 35, ry + 8, w - 46, Ui.fg());
                g.fill(x + 35, ry + 21, x + w, ry + 22, Ui.sep());
            }
            os.hit(x, ry, w, 22, () -> openDetail(k, false));
            ry += 22;
        }
        if (keys.isEmpty()) empty(g, "people", "Aucun contact", "Touche + pour en ajouter un.", y + h / 2);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, keys.size() * 22 + 4 - (bottom - top)));
    }

    private void renderAdd(GuiGraphics g) {
        navBar(g, ClientPhone.contacts.contains(num.value) ? "Modifier" : "Nouveau contact", "Annuler", () -> page = "", "OK", this::saveContact);
        int fy = y + TOP + 30;
        if (name.value.isBlank()) {
            Ui.circle(g, x + w / 2, fy + 14, 18, 0xFF9A9AA0);
            Icons.draw(g, "person", x + w / 2f, fy + 14, 22, 0xFFFFFFFF);
        } else MessagesApp.contactAvatar(g, num.value, name.value, x + w / 2 - 18, fy - 4, 36);
        fy += 40;
        name.render(os, g, x + 8, fy, w - 16, 18, Ui.card());
        num.render(os, g, x + 8, fy + 24, w - 16, 18, Ui.card());
        name.onEnter = v -> os.focused = num;
        num.onEnter = v -> os.focused = addr;
        addr.maxLen = 48;
        addr.onEnter = v -> saveContact();
        // Adresse : recherche parmi les lieux et adresses du GPS, ou position actuelle
        int ay = fy + 48;
        addr.render(os, g, x + 8, ay, w - 16, 18, Ui.card());
        if (addrSel != null && !addr.value.equals(addrSel.getString("label"))) addrSel = null;
        int sy = ay + 22;
        if (addrSel != null) {
            Icons.draw(g, "pin", x + 13, sy + 5, 9, Ui.GREEN);
            Ui.small(g, addrSel.getInt("x") + ", " + addrSel.getInt("y") + ", " + addrSel.getInt("z"), x + 20, sy + 2, w - 60, Ui.GREEN);
            Ui.smallRight(g, "Retirer", x + w - 10, sy + 2, Ui.RED);
            os.hit(x + w - 50, sy - 2, 46, 14, () -> {
                addrSel = null;
                addr.value = "";
            });
            sy += 12;
        } else {
            String q = addr.value.trim().toLowerCase();
            int shown = 0;
            if (!q.isEmpty()) for (CompoundTag pl : com.minephone.client.Gps.PLACES) {
                if (shown >= 4) break;
                String where = com.minephone.client.Roads.addressPlace(pl);
                String lab = pl.getString("name") + (where.isEmpty() ? "" : ", " + where);
                if (!(lab + " " + pl.getString("cat")).toLowerCase().contains(q)) continue;
                int ry = sy + shown * 20;
                Ui.roundRect(g, x + 8, ry, w - 16, 18, 4, Ui.card());
                Ui.small(g, pl.getString("name"), x + 13, ry + 2, w - 26, Ui.fg());
                Ui.fit(g, where.isEmpty() ? pl.getString("cat") : where, x + 13, ry + 10, w - 26, 0.65f, Ui.sub(), false);
                CompoundTag p = pl;
                os.hit(x + 8, ry, w - 16, 18, () -> {
                    addrSel = new CompoundTag();
                    addrSel.putString("label", lab);
                    addrSel.putInt("x", p.getInt("x"));
                    addrSel.putInt("y", p.getInt("y"));
                    addrSel.putInt("z", p.getInt("z"));
                    addr.value = lab;
                    os.focused = null;
                });
                shown++;
            }
            sy += shown * 20;
            button(g, "Ma position actuelle", x + 8, sy, w - 16, 16, Ui.GRAY, () -> {
                var pl = net.minecraft.client.Minecraft.getInstance().player;
                if (pl == null) return;
                addrSel = new CompoundTag();
                String lab = addr.value.isBlank() ? "Domicile" : addr.value.trim();
                addrSel.putString("label", lab);
                addrSel.putInt("x", pl.getBlockX());
                addrSel.putInt("y", pl.getBlockY());
                addrSel.putInt("z", pl.getBlockZ());
                addr.value = lab;
            });
            sy += 18;
        }
        if (!ClientPhone.online()) Ui.fit(g, "Nécessite une SIM active", x + w / 2f, sy + 6, w - 16, Ui.SMALL, Ui.RED, true);
    }

    private void saveContact() {
        if (num.value.length() != 10 || name.value.isBlank()) {
            ClientPhone.notify("phone", "Contacts", "Nom et numéro à 10 chiffres requis");
            return;
        }
        CompoundTag t = ClientPhone.action("contact_set");
        t.putString("num", num.value);
        t.putString("name", name.value.trim());
        if (addrSel != null) t.put("addr", addrSel.copy());
        Net.toServer(t);
        page = "";
        tab = "contacts";
        os.focused = null;
    }

    /** Choix de la photo du contact dans la galerie. */
    private void renderPic(GuiGraphics g) {
        boolean has = ClientPhone.contactPics.getLong(detail) > 0;
        navBar(g, "Photo du contact", "Retour", () -> page = "detail", has ? "Retirer" : null, () -> setPic(0));
        PhotosApp.grid(this, os, g, x, y + TOP + 22, w, h - TOP - 24, scroll, this::setPic);
        if (ClientPhone.gallery.length == 0) empty(g, "photo", "Galerie vide", "Prends d'abord une photo avec l'appareil photo.", y + h / 2);
    }

    private void setPic(long pid) {
        CompoundTag t = ClientPhone.action("contact_pic");
        t.putString("num", detail);
        t.putLong("pid", pid);
        Net.toServer(t);
        if (pid > 0) ClientPhone.contactPics.putLong(detail, pid);
        else ClientPhone.contactPics.remove(detail);
        page = "detail";
    }

    private void renderDetail(GuiGraphics g) {
        boolean known = ClientPhone.contacts.contains(detail);
        // Fiche façon iPhone : « Modifier » en haut à droite pour un contact connu.
        navBar(g, "", fromRecents ? "Récents" : "Contacts", () -> page = "", known ? "Modifier" : null, () -> {
            num.value = detail;
            name.value = ClientPhone.name(detail);
            loadAddr(detail);
            page = "add";
            os.focused = name;
        });
        String n = known ? ClientPhone.name(detail) : SimCardItem.format(detail);
        int top = y + TOP + 19, s = dscroll;
        os.pushClip(g, x, top, x + w, y + h);
        int cy = top + 10 - s;
        MessagesApp.contactAvatar(g, detail, n, x + w / 2 - 22, cy, 44);
        if (known) {
            // Toucher la photo : en choisir une dans la galerie
            Ui.circle(g, x + w / 2 + 16, cy + 38, 8, Ui.bg());
            Ui.circle(g, x + w / 2 + 16, cy + 38, 7, Ui.BLUE);
            Icons.draw(g, "pencil", x + w / 2f + 16, cy + 38, 8, 0xFFFFFFFF);
            os.hit(x + w / 2 - 22, cy, 46, 46, () -> {
                scroll = 0;
                page = "pic";
            });
        }
        Ui.fit(g, n, x + w / 2f, cy + 50, w - 16, 1.4f, Ui.fg(), true);
        Ui.fit(g, known ? SimCardItem.format(detail) : "Numéro inconnu", x + w / 2f, cy + 65, w - 16, Ui.SMALL, Ui.sub(), true);
        cy += 78;
        int bw = (w - 20) / 3;
        tile(g, "message", "Message", x + 6, cy, bw, 32, Ui.card(), Ui.BLUE, () -> os.launch("messages", "conv:" + detail));
        tile(g, "phone", "Appeler", x + 10 + bw, cy, bw, 32, Ui.card(), Ui.BLUE, () -> call(detail));
        tile(g, "video", "FaceTime", x + 14 + bw * 2, cy, bw, 32, Ui.card(), Ui.BLUE, () -> call(detail, true));
        cy += 40;
        // Adresse : la toucher lance le GPS vers elle
        CompoundTag ad = ClientPhone.contactAddr.getCompound(detail);
        if (known && ad.contains("label")) {
            Ui.roundRect(g, x + 6, cy, w - 12, 28, 8, Ui.card());
            Ui.small(g, "Adresse", x + 14, cy + 6, w - 50, Ui.sub());
            Ui.label(g, ad.getString("label"), x + 14, cy + 16, w - 48, Ui.BLUE);
            Icons.draw(g, "nav", x + w - 18, cy + 14, 12, Ui.BLUE);
            os.hit(x + 6, cy, w - 12, 28, () -> {
                com.minephone.client.Gps.start(ad.getInt("x"), ad.getInt("y"), ad.getInt("z"), ClientPhone.name(detail) + " — " + ad.getString("label"));
                os.launch("gps", "");
            });
            cy += 36;
        }
        // Fiche entreprise (colonie, metier, grade...) fournie par un autre mod
        var card = ClientPhone.cards.getCompound(detail).getList("f", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (!card.isEmpty()) {
            sectionTitle(g, "Fiche entreprise", cy);
            cy += 10;
            Ui.roundRect(g, x + 6, cy, w - 12, card.size() * 13 + 6, 8, Ui.card());
            for (int i = 0; i < card.size(); i++) {
                var f = card.getCompound(i);
                int ly = cy + 6 + i * 13;
                float k = Ui.snap(g, Ui.SMALL);
                int kw = (int) (font.width(f.getString("k")) * k);
                Ui.small(g, f.getString("k"), x + 14, ly, w / 2, Ui.sub());
                Ui.smallRight(g, Ui.clip(font, f.getString("v"), (int) ((w - 36 - kw) / k)), x + w - 14, ly, Ui.fg());
            }
            cy += card.size() * 13 + 14;
        }
        if (known) {
            String shareName = ClientPhone.name(detail);
            actionRow(g, cy, s, "send", "Partager la fiche", Ui.BLUE, () -> os.launch("messages", "card:" + detail + "|" + shareName));
            cy += ROW + 8;
            actionRow(g, cy, s, "trash", "Supprimer le contact", Ui.RED, () -> {
                CompoundTag t = ClientPhone.action("contact_del");
                t.putString("num", detail);
                Net.toServer(t);
                page = "";
            });
        } else actionRow(g, cy, s, "plus", "Ajouter aux contacts", Ui.BLUE, () -> {
            num.value = detail;
            name.value = "";
            loadAddr("");
            page = "add";
            os.focused = name;
        });
        cy += ROW + 14;
        os.popClip(g);
        dscroll = Math.max(0, Math.min(dscroll, cy + s - (y + h)));
    }
}
