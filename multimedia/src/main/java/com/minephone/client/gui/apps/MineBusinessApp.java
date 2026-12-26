package com.minephone.client.gui.apps;

import com.minephone.client.ClientBiz;
import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * MineBusiness : mes entreprises (compte, membres, ventes), demande de création, et validation des demandes
 * pour les admins / agents de la mairie.
 */
public class MineBusinessApp extends App {
    private static final int MAIN = 0xFF1F3A93, LIGHT = 0xFF3D5AC4;
    /** home, request, mod, biz */
    private String page = "home";
    /** Onglet de l'entreprise ouverte : compte, membres, ventes. */
    private String tab = "compte";
    private String bizId = "";
    private int scroll;
    private String error = "";
    private final TextField name = new TextField("Nom de l'entreprise");
    private final TextField act = new TextField("Activité (ex. station-service)");
    private final TextField amount = new TextField("Montant (€)");
    private final TextField member = new TextField("Pseudo du joueur à ajouter");
    private final TextField reason = new TextField("Motif (facultatif)");
    private final TextField addr = new TextField("Adresse (rechercher dans le GPS)");
    private static final String[] TYPES = {"cinema", "club", "energie", "eau", ""}, TYPE_NAMES = {"Cinéma", "Boîte de nuit", "Électricité", "Eau", "Autre"};
    private int type = TYPES.length - 1;
    /** Adresse choisie : label, x, y, z et, pour un lieu du GPS, son identifiant (place). */
    private CompoundTag addrSel;

    @Override
    public void open(String arg) {
        ClientBiz.request();
        ClientEco.request();
        name.maxLen = 32;
        act.maxLen = 48;
        amount.maxLen = 12;
        member.maxLen = 16;
        reason.maxLen = 80;
        addr.maxLen = 48;
    }

    private void go(String p) {
        page = p;
        scroll = 0;
        error = "";
        addr.value = "";
        addrSel = null;
        os.focused = null;
    }

    @Override
    public boolean back() {
        if (page.equals("addr")) {
            go("biz");
            return true;
        }
        if (!page.equals("home")) {
            go("home");
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean lightHome() {
        return Ui.dark();
    }

    @Override
    public boolean lightStatus() {
        return true;
    }

    private int fieldBg() {
        return Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.bg());
        g.fill(x, y, x + w, y + TOP + 24, MAIN);
        Ui.scaled(g, "§lMineBusiness", x + 10, y + TOP + 6, 1.2f, 0xFFFFFFFF, false);
        if (!ClientBiz.loaded) {
            loading(g, "Chargement…", y + h / 2, Ui.sub());
            return;
        }
        int top = y + TOP + 24;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top + 8 - scroll;
        cy = switch (page) {
            case "request" -> request(g, cy);
            case "mod" -> moderation(g, cy);
            case "biz" -> business(g, cy);
            case "addr" -> changeAddress(g, cy);
            default -> home(g, cy);
        };
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
    }

    private int backLink(GuiGraphics g, int cy) {
        Icons.draw(g, "left", x + 12, cy + 3, 10, Ui.BLUE);
        Ui.fit(g, "Retour", x + 19, cy, 60, 1f, Ui.BLUE, false);
        os.hit(x, cy - 3, 60, 14, this::back);
        return cy + 16;
    }

    private int small(GuiGraphics g, String text, int cy) {
        for (String l : Ui.wrap(font, text, (int) ((w - 18) / Ui.snap(g, Ui.SMALL)))) {
            Ui.fit(g, l, x + 8, cy, w - 16, Ui.SMALL, Ui.sub(), false);
            cy += 9;
        }
        return cy;
    }

    // ---------- Accueil ----------

    private int home(GuiGraphics g, int cy) {
        int bw = (w - 24) / 2;
        button(g, ClientBiz.mod ? "Créer" : "Créer une entreprise", x + 8, cy, ClientBiz.mod ? bw : w - 16, 20, LIGHT, () -> {
            go("request");
            os.focused = name;
        });
        if (ClientBiz.mod) {
            int n = ClientBiz.pending.size();
            button(g, "Mairie" + (n > 0 ? " (" + n + ")" : ""), x + 16 + bw, cy, bw, 20, n > 0 ? Ui.ORANGE : 0xFF5A6070, () -> go("mod"));
        }
        cy += 28;
        Ui.text(g, "Mes entreprises", x + 8, cy, Ui.fg());
        cy += 12;
        if (ClientBiz.mine.isEmpty()) {
            cy = small(g, "Aucune entreprise. Fais une demande de création : la mairie l'étudiera.", cy + 2) + 4;
        }
        for (CompoundTag b : ClientBiz.mine) {
            Ui.roundRect(g, x + 6, cy, w - 12, 30, 7, Ui.card());
            Ui.label(g, "§l" + b.getString("name"), x + 12, cy + 6, (int) (w - 30 - font.width(ClientEco.money(b.getLong("bal"))) * Ui.snap(g, Ui.SMALL)), Ui.fg());
            Ui.fit(g, Ui.clip(font, b.getString("act") + (b.getBoolean("boss") ? " · Patron" : " · Membre"), (int) ((w - 24) / Ui.SMALL)), x + 12, cy + 18, w - 20, Ui.SMALL, Ui.sub(), false);
            String m = ClientEco.money(b.getLong("bal"));
            Ui.smallRight(g, m, x + w - 12, cy + 7, 0xFF17A35E);
            String id = b.getString("id");
            os.hit(x + 6, cy, w - 12, 30, () -> {
                bizId = id;
                tab = "compte";
                go("biz");
            });
            cy += 34;
        }
        if (!ClientBiz.reqs.isEmpty()) {
            cy += 4;
            Ui.text(g, "Mes demandes", x + 8, cy, Ui.fg());
            cy += 12;
            for (CompoundTag r : ClientBiz.reqs) {
                boolean refused = r.getString("status").equals("refused");
                Ui.roundRect(g, x + 6, cy, w - 12, 26, 7, Ui.card());
                Ui.label(g, r.getString("name"), x + 12, cy + 5, w - 80, Ui.fg());
                String st = refused ? "Refusée" : "En attente";
                Ui.smallRight(g, st, x + w - 12, cy + 5, refused ? Ui.RED : Ui.ORANGE);
                String sub = refused && !r.getString("reason").isEmpty() ? "Motif : " + r.getString("reason") : r.getString("act");
                Ui.fit(g, Ui.clip(font, sub, (int) ((w - 24) / 0.65f)), x + 12, cy + 16, w - 20, Ui.SMALL, Ui.sub(), false);
                cy += 30;
            }
        }
        return cy;
    }

    // ---------- Demande ----------

    private int request(GuiGraphics g, int cy) {
        cy = backLink(g, cy);
        Ui.scaled(g, "§lCréer une entreprise", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        cy = small(g, "Ta demande est envoyée à la mairie. Une fois acceptée, l'entreprise reçoit son propre compte bancaire.", cy) + 4;
        name.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 24;
        act.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 24;
        segmented(g, TYPE_NAMES, type, x + 8, cy, w - 16, i -> type = i);
        cy += 20;
        if (type < 2) cy = small(g, type == 0 ? "Donne accès au logiciel de gestion de cinéma." : "Donne accès au logiciel de gestion de boîte de nuit.", cy) + 2;
        cy = addressPicker(g, cy) + 6;
        name.onEnter = v -> os.focused = act;
        act.onEnter = v -> os.focused = addr;
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        button(g, "Envoyer la demande", x + 8, cy, w - 16, 20, LIGHT, this::submit);
        return cy + 28;
    }

    private void submit() {
        if (name.value.trim().length() < 2) error = "Nom trop court";
        else if (act.value.trim().length() < 2) error = "Activité obligatoire";
        else if (addrSel == null) error = "Choisis l'adresse";
        else {
            CompoundTag t = addrSel.copy();
            t.putString("name", name.value.trim());
            t.putString("act", act.value.trim());
            t.putString("type", TYPES[type]);
            ClientBiz.send("biz_request", t);
            name.value = "";
            act.value = "";
            go("home");
        }
    }

    /** Champ d'adresse : lieux du GPS qui correspondent, ou position actuelle du joueur. */
    private int addressPicker(GuiGraphics g, int cy) {
        addr.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 22;
        if (addrSel != null && !addr.value.equals(addrSel.getString("label"))) addrSel = null;
        if (addrSel != null) {
            Icons.draw(g, "check", x + 14, cy + 4, 10, Ui.GREEN);
            Ui.small(g, addrSel.getInt("x") + ", " + addrSel.getInt("y") + ", " + addrSel.getInt("z"), x + 22, cy + 1, w - 32, Ui.GREEN);
            return cy + 12;
        }
        String q = addr.value.trim().toLowerCase();
        int shown = 0;
        if (!q.isEmpty()) for (CompoundTag pl : com.minephone.client.Gps.PLACES) {
            if (shown >= 4) break;
            if (pl.getBoolean("biz")) continue;
            String where = com.minephone.client.Roads.addressPlace(pl);
            String label = pl.getString("name") + (where.isEmpty() ? "" : ", " + where);
            if (!(label + " " + pl.getString("cat")).toLowerCase().contains(q)) continue;
            Ui.roundRect(g, x + 8, cy, w - 16, 18, 4, Ui.card());
            Ui.small(g, label, x + 13, cy + 6, w - 26, Ui.fg());
            os.hit(x + 8, cy, w - 16, 18, () -> {
                pick(label, pl.getInt("x"), pl.getInt("y"), pl.getInt("z"));
                addrSel.putLong("place", pl.getLong("id"));
            });
            cy += 20;
            shown++;
        }
        button(g, "Ma position actuelle", x + 8, cy, w - 16, 16, Ui.GRAY, () -> {
            var me = net.minecraft.client.Minecraft.getInstance().player;
            if (me == null) return;
            // Sans texte saisi : la rue la plus proche
            var way = com.minephone.client.Roads.nearest(me.level().dimension().location().toString(), me.getX(), me.getY(), me.getZ(), 24);
            String label = !addr.value.isBlank() ? addr.value.trim() : way == null ? "" : way.label();
            if (label.length() < 2) error = "Écris d'abord l'adresse";
            else {
                error = "";
                pick(label, me.getBlockX(), me.getBlockY(), me.getBlockZ());
            }
        });
        return cy + 18;
    }

    private void pick(String label, int px, int py, int pz) {
        addrSel = new CompoundTag();
        addrSel.putString("label", label);
        addrSel.putInt("x", px);
        addrSel.putInt("y", py);
        addrSel.putInt("z", pz);
        addr.value = label;
        os.focused = null;
    }

    private int changeAddress(GuiGraphics g, int cy) {
        cy = backLink(g, cy);
        Ui.scaled(g, "§lAdresse de l'entreprise", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        cy = small(g, "Elle apparaît dans le GPS de tous les joueurs et sur tes offres MineTravail.", cy) + 4;
        cy = addressPicker(g, cy) + 6;
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        button(g, "Enregistrer", x + 8, cy, w - 16, 20, LIGHT, () -> {
            if (addrSel == null) {
                error = "Choisis l'adresse";
                return;
            }
            CompoundTag t = addrSel.copy();
            t.putString("id", bizId);
            ClientBiz.send("biz_addr", t);
            go("biz");
        });
        return cy + 28;
    }

    // ---------- Mairie ----------

    private int moderation(GuiGraphics g, int cy) {
        cy = backLink(g, cy);
        Ui.scaled(g, "§lDemandes à traiter", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        reason.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 24;
        if (ClientBiz.pending.isEmpty()) empty(g, "building", "Rien à traiter", "Les demandes de création arrivent ici", cy + 50);
        for (CompoundTag r : ClientBiz.pending) {
            Ui.roundRect(g, x + 6, cy, w - 12, 61, 7, Ui.card());
            Ui.label(g, "§l" + r.getString("name"), x + 12, cy + 5, w - 24, Ui.fg());
            Ui.fit(g, Ui.clip(font, r.getString("act"), (int) ((w - 24) / 0.7f)), x + 12, cy + 15, w - 20, Ui.SMALL, Ui.sub(), false);
            Ui.fit(g, Ui.clip(font, "Par " + r.getString("owner"), (int) ((w - 24) / 0.7f)), x + 12, cy + 24, w - 20, Ui.SMALL, Ui.sub(), false);
            String place = r.getString("addr");
            Ui.fit(g, Ui.clip(font, place.isEmpty() ? "Adresse non renseignée" : place, (int) ((w - 24) / 0.7f)), x + 12, cy + 33, w - 20, Ui.SMALL, Ui.sub(), false);
            int bw = (w - 30) / 2;
            String id = r.getString("id");
            button(g, "Accepter", x + 12, cy + 42, bw, 15, Ui.GREEN, () -> decide(id, true));
            button(g, "Refuser", x + 18 + bw, cy + 42, bw, 15, Ui.RED, () -> decide(id, false));
            cy += 65;
        }
        return cy;
    }

    private void decide(String id, boolean ok) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putBoolean("ok", ok);
        t.putString("reason", reason.value.trim());
        ClientBiz.send("biz_decide", t);
        reason.value = "";
    }

    // ---------- Entreprise ----------

    private int business(GuiGraphics g, int cy) {
        CompoundTag b = ClientBiz.find(bizId);
        if (b == null) {
            go("home");
            return cy;
        }
        cy = backLink(g, cy);
        Ui.roundRectV(g, x + 8, cy, w - 16, 54, 10, LIGHT, MAIN);
        Ui.fit(g, Ui.clip(font, b.getString("name"), (int) ((w - 32) / 0.85f)), x + 16, cy + 7, w - 24, Ui.SMALL, 0xFFD6DEFF, false);
        Ui.fit(g, "§l" + ClientEco.money(b.getLong("bal")), x + 16, cy + 20, w - 40, 1.5f, 0xFFFFFFFF, false);
        Ui.fit(g, b.getString("iban").isEmpty() ? b.getString("act") : b.getString("iban"), x + 16, cy + 40, w - 32, Ui.SMALL, 0xFFD6DEFF, false);
        cy += 60;
        String place = b.getString("addr");
        boolean boss = b.getBoolean("boss");
        if (boss || !place.isEmpty()) {
            Ui.roundRect(g, x + 8, cy, w - 16, 18, 6, Ui.card());
            Ui.small(g, place.isEmpty() ? "Adresse à renseigner" : place, x + 14, cy + 6, w - (boss ? 74 : 28), place.isEmpty() ? Ui.ORANGE : Ui.fg());
            if (boss) {
                Ui.smallRight(g, place.isEmpty() ? "Ajouter" : "Modifier", x + w - 14, cy + 6, Ui.BLUE);
                os.hit(x + 8, cy, w - 16, 18, () -> go("addr"));
            }
            cy += 23;
        }
        if (boss && !b.getBoolean("typed") || ClientBiz.mod) {
            // Entreprise créée avant ce choix : le patron le fait une fois ; la mairie peut toujours le corriger
            Ui.small(g, "Type d'entreprise" + (ClientBiz.mod ? "" : " (choix définitif)"), x + 10, cy, w - 20, Ui.sub());
            int cur = java.util.Arrays.asList(TYPES).indexOf(b.getString("type"));
            segmented(g, TYPE_NAMES, b.getBoolean("typed") || cur < TYPES.length - 1 ? cur : -1, x + 8, cy + 9, w - 16, i -> {
                CompoundTag t = new CompoundTag();
                t.putString("id", bizId);
                t.putString("type", TYPES[i]);
                ClientBiz.send("biz_type", t);
            });
            cy += 30;
        }
        String[][] tabs = {{"compte", "Compte"}, {"membres", "Membres"}, {"ventes", "Ventes"}};
        int tw = (w - 16) / 3;
        for (int i = 0; i < 3; i++) {
            String id = tabs[i][0];
            boolean on = tab.equals(id);
            int tx = x + 8 + i * tw;
            Ui.pill(g, tabs[i][1], tx + 1, cy, tw - 2, 16, on ? LIGHT : Ui.card(), on ? 0xFFFFFFFF : Ui.fg());
            os.hit(tx, cy, tw, 16, () -> {
                tab = id;
                error = "";
                os.focused = null;
            });
        }
        cy += 22;
        return switch (tab) {
            case "membres" -> members(g, b, cy);
            case "ventes" -> sales(g, b, cy);
            default -> account(g, b, cy);
        };
    }

    private int account(GuiGraphics g, CompoundTag b, int cy) {
        amount.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 22;
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        int bw = (w - 24) / 2;
        if (b.getBoolean("boss")) {
            button(g, "Vers mon compte", x + 8, cy, bw, 18, 0xFF17A35E, () -> money(b, "biz_withdraw", b.getLong("bal")));
            button(g, "Apport perso", x + 16 + bw, cy, bw, 18, LIGHT, () -> money(b, "biz_deposit", ClientEco.balance()));
        } else {
            button(g, "Apport depuis mon compte", x + 8, cy, w - 16, 18, LIGHT, () -> money(b, "biz_deposit", ClientEco.balance()));
        }
        cy += 24;
        Ui.text(g, "Opérations", x + 8, cy, Ui.fg());
        cy += 12;
        ListTag h = b.getList("hist", Tag.TAG_COMPOUND);
        if (h.isEmpty()) empty(g, "list", "Aucune opération", null, cy + 40);
        for (int i = h.size() - 1; i >= 0 && i >= h.size() - 50; i--) cy = line(g, h.getCompound(i), cy);
        return cy + 12;
    }

    private void money(CompoundTag b, String action, long max) {
        long cents = ClientEco.parse(amount.value);
        if (cents <= 0) error = "Montant invalide";
        else if (cents > max) error = "Solde insuffisant";
        else {
            error = "";
            CompoundTag t = new CompoundTag();
            t.putString("id", b.getString("id"));
            t.putLong("amt", cents);
            ClientBiz.send(action, t);
            amount.value = "";
            os.focused = null;
        }
    }

    private int line(GuiGraphics g, CompoundTag hh, int cy) {
        long amt = hh.getLong("amt");
        Ui.roundRect(g, x + 6, cy, w - 12, 24, 6, Ui.card());
        String ms = (amt > 0 ? "+" : "") + ClientEco.money(amt);
        Ui.label(g, hh.getString("label"), x + 12, cy + 5, (int) (w - 30 - font.width(ms) * Ui.snap(g, Ui.SMALL)), Ui.fg());
        String date = Ui.dateTime(hh.getLong("ts"));
        Ui.fit(g, date, x + 12, cy + 15, w - 20, Ui.SMALL, Ui.sub(), false);
        String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
        Ui.smallRight(g, m, x + w - 12, cy + 5, amt > 0 ? 0xFF17A35E : Ui.fg());
        return cy + 27;
    }

    private int members(GuiGraphics g, CompoundTag b, int cy) {
        boolean boss = b.getBoolean("boss");
        java.util.UUID me = net.minecraft.client.Minecraft.getInstance().player == null ? null
                : net.minecraft.client.Minecraft.getInstance().player.getUUID();
        for (Tag x0 : b.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) x0;
            Ui.roundRect(g, x + 6, cy, w - 12, 20, 6, Ui.card());
            Ui.label(g, m.getString("name"), x + 12, cy + 7, w - 90, Ui.fg());
            java.util.UUID who = m.getUUID("id");
            if (m.getBoolean("boss")) {
                Ui.smallRight(g, "Patron", x + w - 12, cy + 7, Ui.sub());
            } else if (boss || who.equals(me)) {
                String l = boss ? "Retirer" : "Quitter";
                Ui.smallRight(g, l, x + w - 12, cy + 7, Ui.RED);
                os.hit(x + w - 16 - font.width(l), cy, font.width(l) + 10, 20, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("id", b.getString("id"));
                    t.putUUID("who", who);
                    ClientBiz.send("biz_member_remove", t);
                });
            }
            cy += 23;
        }
        if (boss) {
            cy += 6;
            member.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
            member.onEnter = v -> addMember(b);
            cy += 22;
            button(g, "Ajouter le membre", x + 8, cy, w - 16, 18, LIGHT, () -> addMember(b));
            cy += 24;
            cy = small(g, "Le joueur doit être connecté. Les membres peuvent voir le compte et faire des apports ; seul le patron peut retirer.", cy);
        }
        return cy + 8;
    }

    private void addMember(CompoundTag b) {
        if (member.value.trim().isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("id", b.getString("id"));
        t.putString("player", member.value.trim());
        ClientBiz.send("biz_member_add", t);
        member.value = "";
        os.focused = null;
    }

    private int sales(GuiGraphics g, CompoundTag b, int cy) {
        ListTag s = b.getList("sales", Tag.TAG_COMPOUND);
        long total = 0, today = 0;
        long dayStart = System.currentTimeMillis() - 24L * 3600 * 1000;
        int count = 0;
        for (Tag t : s) {
            CompoundTag c = (CompoundTag) t;
            count++;
            total += c.getLong("amt");
            if (c.getLong("ts") > dayStart) today += c.getLong("amt");
        }
        Icons.draw(g, "coin", x + 14, cy + 3, 12, Ui.fg());
        Ui.text(g, "Ventes", x + 23, cy, Ui.fg());
        cy += 12;
        Ui.roundRect(g, x + 6, cy, w - 12, 30, 7, Ui.card());
        Ui.fit(g, "24 h", x + 12, cy + 5, w - 20, Ui.SMALL, Ui.sub(), false);
        Ui.fit(g, ClientEco.money(today), x + 12, cy + 15, w / 2 - 16, 1f, Ui.fg(), false);
        Ui.fit(g, "Total (" + count + (count > 1 ? " ventes)" : " vente)"), x + w / 2, cy + 5, (int) (x + w - 8 - (x + w / 2)), Ui.SMALL, Ui.sub(), false);
        Ui.fit(g, ClientEco.money(total), x + w / 2, cy + 15, w / 2 - 12, 1f, Ui.fg(), false);
        cy += 36;
        if (count == 0) {
            cy = small(g, "Aucune vente. Relie à cette entreprise une caisse, un distributeur, une salle de cinéma ou une station-service.", cy);
        }
        for (int i = s.size() - 1; i >= 0 && i >= s.size() - 50; i--) {
            CompoundTag c = s.getCompound(i);
            CompoundTag l = c.copy();
            String src = c.getString("src").contains(":") ? c.getString("src").substring(c.getString("src").indexOf(':') + 1) : "";
            if (!src.isEmpty()) l.putString("label", src + " · " + c.getString("label"));
            cy = line(g, l, cy);
        }
        return cy + 8;
    }
}
