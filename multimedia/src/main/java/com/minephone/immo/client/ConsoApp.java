package com.minephone.immo.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Conso : électricité et eau de chaque logement, en direct et par jour, avec les alertes. */
public class ConsoApp extends App {
    private static final int ELEC = 0xFFF59E0B, EAU = 0xFF0EA5E9;
    public static ListTag logements = new ListTag();
    private static boolean recu;
    private long choisi;
    private int scroll, tics;
    private boolean eau, renomme;
    private final TextField nom = new TextField("Nom du logement");

    public static void recoit(CompoundTag t) {
        logements = t.getList("l", Tag.TAG_COMPOUND);
        recu = true;
    }

    @Override
    public void open(String arg) {
        nom.maxLen = 24;
        nom.onEnter = v -> renomme();
        Net.toServer(ClientPhone.action("conso_sync"));
    }

    @Override
    public void tick() {
        if (++tics % 40 == 0) Net.toServer(ClientPhone.action("conso_sync"));
    }

    private void renomme() {
        CompoundTag t = ClientPhone.action("conso_nom");
        t.putLong("id", choisi);
        t.putString("nom", nom.value);
        Net.toServer(t);
        renomme = false;
        os.focused = null;
    }

    private CompoundTag logement() {
        for (Tag t : logements) if (((CompoundTag) t).getLong("id") == choisi) return (CompoundTag) t;
        return null;
    }

    @Override
    public boolean back() {
        if (choisi == 0 || logements.size() < 2) return false;
        choisi = 0;
        renomme = false;
        scroll = 0;
        os.focused = null;
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private static String wh(double v) { return v >= 1e6 ? String.format("%.1f MWh", v / 1e6) : v >= 1000 ? String.format("%.1f kWh", v / 1000) : Math.round(v) + " Wh"; }
    private static String litres(double v) { return v >= 10_000 ? String.format("%.1f m³", v / 1000) : Math.round(v) + " L"; }
    private static String watts(double v) { return v >= 1000 ? String.format("%.1f kW", v / 1000) : Math.round(v) + " W"; }
    static String euros(double cents) { return String.format("%.2f €", cents / 100); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (logements.size() == 1) choisi = logements.getCompound(0).getLong("id");
        CompoundTag l = logement();
        if (l == null) choisi = 0;
        boolean seul = logements.size() < 2;
        int top = y + TOP + (l != null && !seul ? 20 : 28), bottom = y + h - 10;
        if (l != null && !seul) navBar(g, l.getString("nom"), "Logements", this::back, null, null);
        else largeTitle(g, l == null ? "Conso" : l.getString("nom"), y + TOP + 7);
        if (logements.isEmpty()) {
            if (recu) empty(g, "home", "Aucun logement", "Achète ou loue un logement dans l'appli Immobilier.", y + h / 2);
            else loading(g, "Lecture des compteurs…", y + h / 2, Ui.sub());
            return;
        }
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 4 - scroll, fin = l == null ? liste(g, cy) : detail(g, l, cy);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
    }

    private int liste(GuiGraphics g, int cy) {
        for (Tag x0 : logements) {
            CompoundTag l = (CompoundTag) x0;
            Ui.roundRect(g, x + 8, cy, w - 16, 44, 10, Ui.card());
            Ui.label(g, "§l" + l.getString("nom"), x + 16, cy + 7, w - 32, Ui.fg());
            ligne(g, l.getInt("ne") == 0 ? "Pas de compteur" : l.getString("coupe").isEmpty() ? watts(l.getDouble("w")) : l.getString("coupe"), cy + 20, l.getString("coupe").isEmpty() ? ELEC : Ui.RED);
            ligne(g, l.getInt("nl") == 0 ? "Pas de compteur" : l.getString("eau").isEmpty() ? String.format("%.1f L/min", l.getDouble("d")) : l.getString("eau"), cy + 31, l.getString("eau").isEmpty() ? EAU : Ui.RED);
            os.hit(x + 8, cy, w - 16, 44, () -> {
                choisi = l.getLong("id");
                scroll = 0;
            });
            cy += 50;
        }
        return cy;
    }

    private void ligne(GuiGraphics g, String s, int cy, int couleur) {
        Ui.circle(g, x + 20, cy + 3, 3, couleur);
        Ui.small(g, s, x + 28, cy, w - 44, couleur == Ui.RED ? Ui.RED : Ui.fg());
    }

    private int detail(GuiGraphics g, CompoundTag l, int cy) {
        if (renomme) {
            nom.render(os, g, x + 8, cy, w - 58, 18, Ui.card());
            button(g, "OK", x + w - 46, cy, 38, 18, Ui.GREEN, this::renomme);
        } else button(g, "Renommer", x + 8, cy, w - 16, 16, Ui.GRAY, () -> {
            renomme = true;
            nom.value = l.getString("nom");
            os.focused = nom;
        });
        cy += 24;
        segmented(g, new String[]{"Électricité", "Eau"}, eau ? 1 : 0, x + 8, cy, w - 16, i -> eau = i == 1);
        cy += 24;
        int couleur = eau ? EAU : ELEC;
        String panne = l.getString(eau ? "eau" : "coupe");
        if (l.getInt(eau ? "nl" : "ne") == 0) {
            Ui.roundRect(g, x + 8, cy, w - 16, 40, 10, Ui.card());
            int ly = cy + 8;
            for (String s : Ui.wrap(font, eau ? "Aucun compteur d'eau dans ce logement : pose-en un sur l'arrivée d'eau." : "Aucun compteur électrique dans ce logement : pose un tableau électrique.", (int) ((w - 32) / Ui.snap(g, Ui.SMALL)))) {
                Ui.scaled(g, s, x + 16, ly, Ui.SMALL, Ui.sub(), false);
                ly += 9;
            }
            cy += 46;
        } else {
            Ui.roundRect(g, x + 8, cy, w - 16, 42, 10, Ui.card());
            Ui.small(g, "En ce moment", x + 16, cy + 7, w - 32, Ui.sub());
            Ui.scaled(g, "§l" + (eau ? String.format("%.1f L/min", l.getDouble("d")) : watts(l.getDouble("w"))), x + 16, cy + 17, 1.4f, couleur, false);
            Ui.small(g, panne.isEmpty() ? eau ? "Tout va bien" : "Courant normal" : panne, x + 16, cy + 32, w - 32, panne.isEmpty() ? Ui.GREEN : Ui.RED);
            cy += 48;
        }
        ListTag j = l.getList("jours", Tag.TAG_COMPOUND);
        String k = eau ? "l" : "e", c = eau ? "cl" : "ce";
        int n = Math.min(7, j.size());
        double max = 1, total = 0, prix = 0;
        for (int i = j.size() - n; i < j.size(); i++) {
            max = Math.max(max, j.getCompound(i).getDouble(k));
            total += j.getCompound(i).getDouble(k);
            prix += j.getCompound(i).getDouble(c);
        }
        Ui.roundRect(g, x + 8, cy, w - 16, 96, 10, Ui.card());
        Ui.small(g, "7 derniers jours", x + 16, cy + 7, w - 32, Ui.sub());
        Ui.label(g, "§l" + (eau ? litres(total) : wh(total)) + "§r · " + euros(prix), x + 16, cy + 16, w - 32, Ui.fg());
        float pas = (w - 32) / 7f;
        for (int i = 0; i < n; i++) {
            CompoundTag q = j.getCompound(j.size() - n + i);
            int bx = Math.round(x + 16 + (7 - n + i) * pas), bh = (int) Math.max(1, 42 * q.getDouble(k) / max);
            Ui.roundRect(g, bx + 1, cy + 74 - bh, (int) pas - 3, bh, Math.min(2, bh / 2), i == n - 1 ? couleur : Ui.mix(Ui.card(), couleur, .5f));
            Ui.scaled(g, i == n - 1 ? "Auj." : "J-" + (n - 1 - i), bx + pas / 2, cy + 80, Ui.SMALL, Ui.sub(), true);
        }
        cy += 102;
        CompoundTag auj = j.isEmpty() ? new CompoundTag() : j.getCompound(j.size() - 1);
        Ui.small(g, "Aujourd'hui : " + (eau ? litres(auj.getDouble(k)) : wh(auj.getDouble(k))) + ", " + euros(auj.getDouble(c)), x + 12, cy, w - 24, Ui.sub());
        cy += 14;
        ListTag al = l.getList("alertes", Tag.TAG_COMPOUND);
        sectionTitle(g, "Alertes", cy);
        cy += 12;
        if (al.isEmpty()) {
            Ui.small(g, "Aucune. Disjoncteur ou fuite : ton téléphone te prévient.", x + 12, cy + 2, w - 24, Ui.sub());
            return cy + 16;
        }
        for (int i = 0; i < Math.min(8, al.size()); i++) {
            CompoundTag a = al.getCompound(i);
            var t = Ui.wrap(font, a.getString("t"), (int) ((w - 44) / Ui.snap(g, Ui.SMALL)));
            int ch = 16 + t.size() * 9;
            Ui.roundRect(g, x + 8, cy, w - 16, ch, 8, Ui.card());
            Icons.draw(g, "alert", x + 18, cy + ch / 2f, 9, a.getString("k").equals("courant") ? ELEC : a.getString("k").equals("facture") ? Ui.RED : EAU);
            for (int m = 0; m < t.size(); m++) Ui.scaled(g, t.get(m), x + 28, cy + 5 + m * 9, Ui.SMALL, Ui.fg(), false);
            Ui.small(g, Ui.when(a.getLong("ts")), x + 28, cy + 5 + t.size() * 9, w - 44, Ui.sub());
            cy += ch + 4;
        }
        return cy;
    }
}
