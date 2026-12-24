package com.minephone.client.gui.apps;

import com.minephone.Secours;
import com.minephone.client.ClientUrgences;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.stream.Collectors;

/** Urgences : appeler le 15, le 17 ou le 18, suivre son appel ; pour les agents, prise de service et interventions. */
public class UrgencesApp extends App {
    private String num = "", tab = "appel";
    private int scroll;
    private final TextField autre = new TextField("Autre motif…");

    @Override
    public void open(String arg) {
        ClientUrgences.request();
        autre.maxLen = 80;
        num = Secours.service(arg);
        if (arg.equals("alertes")) tab = "alertes";
    }

    @Override
    public boolean back() {
        if (num.isEmpty()) return false;
        num = "";
        scroll = 0;
        os.focused = null;
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private static int couleur(String n) {
        return n.equals("15") ? 0xFF2F7DE1 : n.equals("17") ? 0xFF24449C : 0xFFD92D20;
    }

    private static String icone(String n) {
        return n.equals("15") ? "heart_fill" : n.equals("17") ? "lock" : "flame";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean agent = Secours.NUMEROS.stream().anyMatch(ClientUrgences.services::contains);
        if (!agent) tab = "appel";
        int top = y + TOP + 28, bottom = agent && num.isEmpty() ? y + h - TABS : y + h - 10;
        if (num.isEmpty()) largeTitle(g, tab.equals("appel") ? "Urgences" : "Interventions", y + TOP + 7);
        else {
            navBar(g, Secours.nom(num), "Retour", this::back, null, null);
            top = y + TOP + 20;
        }
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 4 - scroll, fin = !num.isEmpty() ? motifs(g, cy) : tab.equals("appel") ? numeros(g, cy) : interventions(g, cy);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
        if (agent && num.isEmpty())
            tabBar(g, new String[][]{{"appel", "phone", "Appeler"}, {"alertes", "alert", "Interventions"}}, tab, 0xFFD92D20, t -> {
                tab = t;
                scroll = 0;
            });
    }

    private int numeros(GuiGraphics g, int cy) {
        for (CompoundTag a : ClientUrgences.alertes) if (a.getBoolean("moi") && Secours.NUMEROS.contains(a.getString("num"))) cy = monAppel(g, a, cy);
        for (String n : Secours.NUMEROS) {
            Ui.roundRect(g, x + 8, cy, w - 16, 40, 10, couleur(n));
            Icons.draw(g, icone(n), x + 25, cy + 20, 18, 0xFFFFFFFF);
            Ui.fit(g, n + "  " + Secours.nom(n), x + 42, cy + 9, w - 58, 1.25f, 0xFFFFFFFF, false);
            int d = ClientUrgences.dispo.getInt(n);
            Ui.small(g, d == 0 ? "Personne en service" : d + " en service", x + 42, cy + 25, w - 58, 0xFFE4E9F5);
            os.hit(x + 8, cy, w - 16, 40, () -> {
                num = n;
                scroll = 0;
            });
            cy += 46;
        }
        return cy + hint(g, "Appel gratuit, même sans carte SIM. Ta position est envoyée aux secours.", cy + 2) + 4;
    }

    private static String noms(CompoundTag a) {
        return a.getList("secours", Tag.TAG_STRING).stream().map(Tag::getAsString).collect(Collectors.joining(", "));
    }

    private int monAppel(GuiGraphics g, CompoundTag a, int cy) {
        String s = noms(a);
        Ui.roundRect(g, x + 8, cy, w - 16, 56, 10, Ui.card());
        Ui.roundRect(g, x + 8, cy + 6, 3, 28, 1, couleur(a.getString("num")));
        Ui.label(g, "§l" + Secours.nom(a.getString("num")) + " prévenu", x + 16, cy + 7, w - 32, Ui.fg());
        Ui.small(g, a.getString("motif"), x + 16, cy + 18, w - 32, Ui.sub());
        Ui.small(g, s.isEmpty() ? "En attente d'un agent…" : "En route : " + s, x + 16, cy + 27, w - 32, s.isEmpty() ? Ui.ORANGE : Ui.GREEN);
        button(g, "Annuler l'appel", x + 14, cy + 38, w - 28, 14, Ui.GRAY, () -> ClientUrgences.action("urg_cancel", a.getLong("id")));
        return cy + 62;
    }

    private int motifs(GuiGraphics g, int cy) {
        Ui.fit(g, "Que se passe-t-il ?", x + w / 2f, cy + 4, w - 16, 1.1f, Ui.fg(), true);
        cy += 20;
        for (String m : Secours.motifs(num)) {
            listRow(g, cy, scroll, couleur(num), "alert", m, null, true, 0, () -> envoie(m));
            cy += ROW;
        }
        cy += 6;
        autre.onEnter = this::envoie;
        autre.render(os, g, x + 8, cy, w - 16, 18, Ui.card());
        cy += 24;
        button(g, "Appeler le " + num, x + 8, cy, w - 16, 20, couleur(num), () -> envoie(autre.value));
        return cy + 26;
    }

    private void envoie(String motif) {
        ClientUrgences.appelle(num, motif);
        autre.value = "";
        back();
    }

    private int interventions(GuiGraphics g, int cy) {
        cell(g, x + 6, cy, w - 12, ROW, scroll);
        Ui.label(g, ClientUrgences.duty ? "En service" : "Hors service", x + 14, cy + 8, w - 56, Ui.fg());
        toggle(g, x + w - 34, cy + 5, ClientUrgences.duty, () -> ClientUrgences.duty(!ClientUrgences.duty));
        cy += ROW + 8;
        List<CompoundTag> l = ClientUrgences.alertes.stream()
                .filter(a -> Secours.NUMEROS.contains(a.getString("num"))).filter(a -> a.getBoolean("pris") || !a.getBoolean("moi") && ClientUrgences.duty && ClientUrgences.services.contains(a.getString("num"))).toList();
        if (l.isEmpty()) {
            empty(g, "check", "Aucune alerte", ClientUrgences.duty ? "Les nouveaux appels sonnent ici." : "Prends ton service pour recevoir les appels.", cy + 45);
            return cy + 80;
        }
        for (int i = l.size() - 1; i >= 0; i--) cy = alerte(g, l.get(i), cy);
        return cy;
    }

    private int alerte(GuiGraphics g, CompoundTag a, int cy) {
        String n = a.getString("num"), s = noms(a), tel = a.getString("tel");
        boolean pris = a.getBoolean("pris");
        int ch = pris ? 72 : 56, c = couleur(n);
        long id = a.getLong("id");
        Ui.roundRect(g, x + 8, cy, w - 16, ch, 10, Ui.card());
        Icons.draw(g, icone(n), x + 20, cy + 13, 13, c);
        Ui.label(g, "§l" + a.getString("motif"), x + 31, cy + 6, w - 46, Ui.fg());
        Ui.small(g, a.getString("nom") + ClientUrgences.distance(a), x + 31, cy + 16, w - 46, Ui.sub());
        Ui.small(g, Ui.when(a.getLong("ts")) + (s.isEmpty() ? " · en attente" : " · " + s), x + 14, cy + 27, w - 28, s.isEmpty() ? Ui.ORANGE : Ui.GREEN);
        if (!pris) {
            button(g, "J'y vais", x + 14, cy + 38, w - 28, 14, c, () -> ClientUrgences.action("urg_take", id));
            return cy + ch + 6;
        }
        int bw = (w - 32) / 2;
        button(g, "Itinéraire", x + 14, cy + 38, bw, 14, Ui.BLUE, () -> ClientUrgences.itineraire(a));
        button(g, "Rappeler", x + 18 + bw, cy + 38, bw, 14, tel.isEmpty() ? Ui.GRAY : Ui.GREEN, () -> {
            if (!tel.isEmpty()) PhoneApp.call(tel);
        });
        button(g, "Intervention terminée", x + 14, cy + 55, w - 28, 14, c, () -> ClientUrgences.action("urg_done", id));
        return cy + ch + 6;
    }
}
