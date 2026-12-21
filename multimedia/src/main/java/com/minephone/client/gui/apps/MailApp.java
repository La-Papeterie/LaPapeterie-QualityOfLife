package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Appli Mail (MineMail) : connexion / création de compte, réception, envoyés, lecture, rédaction. */
public class MailApp extends App {
    private static final int BLUE = 0xFF0F6CBD;
    private String page = "list";
    private boolean sentBox, create;
    private CompoundTag open;
    private int scroll, readY;
    private final TextField email = new TextField("adresse@minemail.fr"), pass = new TextField("Mot de passe"),
            user = new TextField("prenom.nom"), pass1 = new TextField("Mot de passe (4 min.)"),
            to = new TextField("À"), subj = new TextField("Objet"), body = new TextField("Message").emoji();

    @Override
    public void open(String arg) {
        ClientEco.request();
        email.maxLen = to.maxLen = 50;
        subj.maxLen = 60;
        body.maxLen = 1500;
        user.maxLen = 20;
        pass.secret = pass1.secret = true;
    }

    @Override
    public boolean back() {
        os.focused = null;
        if (!page.equals("list")) {
            page = "list";
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (page.equals("read")) readY = Math.max(0, readY - (int) (d * 14));
        else scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.bg());
        if (!ClientEco.logged()) {
            login(g);
            return;
        }
        switch (page) {
            case "read" -> read(g);
            case "compose" -> compose(g);
            default -> list(g);
        }
    }

    private void login(GuiGraphics g) {
        int cy = y + TOP + 18;
        Apps(g, cy);
        cy += 46;
        Ui.centered(g, create ? "Créer une adresse MineMail" : "Connexion à MineMail", x + w / 2, cy, Ui.fg());
        cy += 16;
        int fb = Ui.field();
        if (!create) {
            email.render(os, g, x + 10, cy, w - 20, 18, fb);
            pass.render(os, g, x + 10, cy + 22, w - 20, 18, fb);
            pass.onEnter = v -> doLogin();
            button(g, "Se connecter", x + 10, cy + 48, w - 20, 18, BLUE, this::doLogin);
            Ui.centered(g, "Créer un compte", x + w / 2, cy + 74, BLUE);
            os.hit(x + 10, cy + 70, w - 20, 14, () -> create = true);
        } else {
            user.render(os, g, x + 10, cy, w - 20, 18, fb);
            Ui.scaled(g, "@minemail.fr", x + w - 12 - font.width("@minemail.fr") * 0.7f, cy + 20, 0.7f, Ui.sub(), false);
            pass1.render(os, g, x + 10, cy + 30, w - 20, 18, fb);
            button(g, "Créer", x + 10, cy + 56, w - 20, 18, BLUE, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("user", user.value.trim());
                t.putString("pass", pass1.value);
                t.putString("role", "");
                ClientEco.send("mail_register", t);
            });
            Ui.centered(g, "J'ai déjà un compte", x + w / 2, cy + 82, BLUE);
            os.hit(x + 10, cy + 78, w - 20, 14, () -> create = false);
            for (String l : Ui.wrap(font, "Les comptes pro (agent, banquier) se créent depuis les sites, sur ordinateur.", (int) ((w - 20) / Ui.snap(g, Ui.SMALL)))) {
                Ui.scaled(g, l, x + 10, cy + 100, Ui.SMALL, Ui.sub(), false);
                cy += 8;
            }
        }
    }

    private void Apps(GuiGraphics g, int cy) {
        com.minephone.client.gui.Apps.drawIcon(g, "mail", x + w / 2 - 18, cy, 36);
    }

    private void doLogin() {
        CompoundTag t = new CompoundTag();
        t.putString("email", email.value.trim());
        t.putString("pass", pass.value);
        ClientEco.send("mail_login", t);
        pass.value = "";
    }

    private void list(GuiGraphics g) {
        int top = y + TOP + 54;
        List<CompoundTag> l = sentBox ? ClientEco.sent : ClientEco.inbox;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top + 2 - scroll;
        for (CompoundTag m : l) {
            boolean unread = !sentBox && !m.getBoolean("read");
            if (unread) Ui.circle(g, x + 6, cy + 9, 2, BLUE);
            String who = sentBox ? "À " + m.getString("to") : m.getString("from");
            String d = Ui.day(m.getLong("ts"));
            String bold = unread || ClientPhone.flag("bold") ? "§l" : "";
            Ui.label(g, bold + who, x + 12, cy + 4, w - 24 - font.width(d), Ui.fg());
            Ui.smallRight(g, d, x + w - 8, cy + 4, Ui.sub());
            Ui.small(g, m.getString("subj"), x + 12, cy + 15, w - 18, Ui.sub());
            g.fill(x + 12, cy + 25, x + w, cy + 26, Ui.sep());
            os.hit(x, cy, w, 26, () -> {
                open = m;
                page = "read";
                readY = 0;
                if (unread) {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", m.getLong("id"));
                    ClientEco.send("mail_read", t);
                }
            });
            cy += 27;
        }
        if (l.isEmpty()) empty(g, "mail", "Aucun message", sentBox ? "Les messages envoyés s'afficheront ici" : "Les messages reçus s'afficheront ici", y + h / 2 + 10);
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        largeTitle(g, sentBox ? "Envoyés" : "Réception", y + TOP + 4);
        float ow = font.width("Déconnexion") * Ui.snap(g, Ui.SMALL);
        Ui.small(g, ClientEco.email, x + 9, y + TOP + 22, (int) (w - 26 - ow), Ui.sub());
        segmented(g, new String[]{"Reçus", "Envoyés"}, sentBox ? 1 : 0, x + 8, y + TOP + 34, w - 16, i -> {
            sentBox = i == 1;
            scroll = 0;
        });
        titleButton(g, "compose", 0, () -> {
            to.value = subj.value = body.value = "";
            page = "compose";
            os.focused = to;
        });
        Ui.smallRight(g, "Déconnexion", x + w - 9, y + TOP + 22, Ui.RED);
        os.hit((int) (x + w - 13 - ow), y + TOP + 19, (int) ow + 10, 12, () -> ClientEco.send("mail_logout", new CompoundTag()));
    }

    private void read(GuiGraphics g) {
        navBar(g, "", sentBox ? "Envoyés" : "Réception", this::back, sentBox ? null : "Répondre", () -> {
            to.value = open.getString("from");
            subj.value = "RE: " + open.getString("subj");
            body.value = "";
            page = "compose";
            os.focused = body;
        });
        // Le message défile : un long texte ne passe plus sous le bouton
        int top = y + TOP + 20, bot = y + h - (sentBox ? 12 : 38);
        os.pushClip(g, x, top, x + w, bot);
        int cy = top + 4 - readY;
        for (String l : Ui.wrap(font, open.getString("subj"), w - 16)) {
            Ui.text(g, "§l" + l, x + 8, cy, Ui.fg());
            cy += 10;
        }
        Ui.fit(g, (sentBox ? "À " + open.getString("to") : "De " + open.getString("from")) + " · " + Ui.day(open.getLong("ts")), x + 8, cy + 2, w - 16, Ui.SMALL, Ui.sub(), false);
        cy += 14;
        for (String para : open.getString("body").split("\n", -1))
            for (String l : Ui.wrap(font, para.isEmpty() ? " " : para, w - 16)) {
                g.drawString(font, l, x + 8, cy, Ui.fg(), false);
                cy += 10;
            }
        os.popClip(g);
        readY = Math.max(0, Math.min(readY, cy + readY + 6 - bot));
        if (!sentBox) {
            long id = open.getLong("id");
            button(g, "Supprimer", x + 8, y + h - 34, w - 16, 18, Ui.RED, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("id", id);
                ClientEco.send("mail_del", t);
                page = "list";
            });
        }
    }

    private void compose(GuiGraphics g) {
        navBar(g, "Nouveau message", "Annuler", this::back, "Envoyer", () -> {
            if (to.value.isBlank()) return;
            CompoundTag t = new CompoundTag();
            t.putString("to", to.value.trim());
            t.putString("subj", subj.value.isBlank() ? "(sans objet)" : subj.value);
            t.putString("body", body.value);
            ClientEco.send("mail_send", t);
            page = "list";
            os.focused = null;
        });
        int fb = Ui.field();
        int cy = y + TOP + 24;
        to.render(os, g, x + 6, cy, w - 12, 16, fb);
        subj.render(os, g, x + 6, cy + 20, w - 12, 16, fb);
        // Corps du message : grande zone de saisie jusqu'en bas, comme sur iPhone
        body.render(os, g, x + 6, cy + 40, w - 12, y + h - cy - 48, fb);
        body.onEnter = v -> body.value += "\n";
    }
}
