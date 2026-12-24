package com.minephone.client.gui;

import com.minephone.client.ClientUrgences;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Arrays;

/** Appli à pages défilantes : des onglets en bas, et des pages intérieures avec un bouton Retour. */
public abstract class PageApp extends App {
    protected String page, onglet;
    protected int scroll;
    private final int couleur;

    protected PageApp(String depart, int couleur) {
        page = onglet = depart;
        this.couleur = couleur;
    }

    /** {identifiant, pictogramme, nom} ; un seul onglet : pas de barre. */
    protected abstract String[][] onglets();

    protected abstract String titre();

    /** Dessine la page à partir de cy ; rend le bas du contenu. */
    protected abstract int page(GuiGraphics g, int cy);

    protected void va(String p) {
        page = p;
        scroll = 0;
        os.focused = null;
        if (Arrays.stream(onglets()).anyMatch(t -> t[0].equals(p))) onglet = p;
    }

    @Override
    public boolean back() {
        if (page.equals(onglet)) return false;
        va(onglet);
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        String[][] o = onglets();
        if (Arrays.stream(o).noneMatch(t -> t[0].equals(onglet))) va(o[0][0]); // onglet perdu : plus le métier
        boolean racine = page.equals(onglet), barre = racine && o.length > 1;
        int top = y + TOP + (racine ? 28 : 20), bottom = y + h - (barre ? TABS : 10);
        if (racine) largeTitle(g, titre(), y + TOP + 7);
        else navBar(g, titre(), "Retour", this::back, null, null);
        os.pushClip(g, x, top, x + w, bottom);
        int fin = page(g, top + 4 - scroll);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
        if (barre) tabBar(g, o, page, couleur, this::va);
    }

    protected int champ(GuiGraphics g, TextField f, int cy, int ch) {
        f.render(os, g, x + 8, cy, w - 16, ch, Ui.card());
        return cy + ch + 6;
    }

    /** Texte sur plusieurs lignes ; rend sa hauteur. */
    protected int texte(GuiGraphics g, String s, int tx, int ty, int tw, float taille, int couleur) {
        float k = Ui.snap(g, taille);
        int n = 0, pas = Math.round(11 * taille);
        for (String p : s.split("\n")) for (String l : Ui.wrap(font, p, (int) (tw / k))) Ui.scaled(g, l, tx, ty + pas * n++, taille, couleur, false);
        return n * pas;
    }

    // ------------------------------------------------ demandes de service (taxi, dépannage), par le même chemin que le 15/17/18

    /** Ma demande en cours pour ce service, ou null. */
    protected static CompoundTag monAppel(String num) {
        for (CompoundTag a : ClientUrgences.alertes) if (a.getBoolean("moi") && a.getString("num").equals(num)) return a;
        return null;
    }

    private static String noms(CompoundTag a) {
        return a.getList("secours", Tag.TAG_STRING).stream().map(Tag::getAsString).collect(java.util.stream.Collectors.joining(", "));
    }

    protected int suivi(GuiGraphics g, CompoundTag a, int couleur, int cy) {
        String s = noms(a);
        Ui.roundRect(g, x + 8, cy, w - 16, 56, 10, Ui.card());
        Ui.label(g, "§l" + a.getString("motif"), x + 16, cy + 7, w - 32, Ui.fg());
        Ui.small(g, s.isEmpty() ? "En attente de quelqu'un…" : "En route : " + s, x + 16, cy + 20, w - 32, s.isEmpty() ? Ui.ORANGE : Ui.GREEN);
        button(g, s.isEmpty() ? "Annuler" : "C'est bon, merci", x + 14, cy + 36, w - 28, 14, s.isEmpty() ? Ui.GRAY : couleur, () -> ClientUrgences.action("urg_cancel", a.getLong("id")));
        return cy + 64;
    }

    /** Pour le professionnel : prise de service et demandes reçues. */
    protected int demandes(GuiGraphics g, String num, int couleur, String icone, int cy) {
        cell(g, x + 6, cy, w - 12, ROW, scroll);
        Ui.label(g, ClientUrgences.duty ? "En service" : "Hors service", x + 14, cy + 8, w - 56, Ui.fg());
        toggle(g, x + w - 34, cy + 5, ClientUrgences.duty, () -> ClientUrgences.duty(!ClientUrgences.duty));
        cy += ROW + 8;
        int n = 0;
        for (CompoundTag a : ClientUrgences.alertes) {
            if (!a.getString("num").equals(num) || a.getBoolean("moi")) continue;
            String s = noms(a);
            boolean pris = a.getBoolean("pris");
            long id = a.getLong("id");
            Ui.roundRect(g, x + 8, cy, w - 16, 56, 10, Ui.card());
            Icons.draw(g, icone, x + 20, cy + 13, 13, couleur);
            Ui.label(g, "§l" + a.getString("motif"), x + 31, cy + 6, w - 46, Ui.fg());
            Ui.small(g, a.getString("nom") + ClientUrgences.distance(a), x + 31, cy + 16, w - 46, Ui.sub());
            Ui.small(g, Ui.when(a.getLong("ts")) + (s.isEmpty() ? " · en attente" : " · " + s), x + 14, cy + 27, w - 28, s.isEmpty() ? Ui.ORANGE : Ui.GREEN);
            if (!pris) button(g, "J'y vais", x + 14, cy + 38, w - 28, 14, couleur, () -> ClientUrgences.action("urg_take", id));
            else {
                int bw = (w - 32) / 2;
                button(g, "Itinéraire", x + 14, cy + 38, bw, 14, Ui.BLUE, () -> ClientUrgences.itineraire(a));
                button(g, "Terminé", x + 18 + bw, cy + 38, bw, 14, couleur, () -> ClientUrgences.action("urg_done", id));
            }
            cy += 62;
            n++;
        }
        return cy + (n == 0 ? hint(g, ClientUrgences.duty ? "Aucune demande pour l'instant." : "Prends ton service pour recevoir les demandes.", cy) + 8 : 0);
    }
}
