package com.minephone.client.gui;

import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import com.minephone.server.ServerBugs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.List;

/** Signaler un bug aux administrateurs, et suivre la réponse. */
public class BugsApp extends App {
    private static final int ROUGE = 0xFFDC2626;
    /** Mes signalements, le plus récent d'abord. */
    public static ListTag miens = new ListTag();
    private boolean nouveau;
    private int scroll, genre;
    private final TextField texte = new TextField("Que s'est-il passé ? Que faisais-tu juste avant ?");

    @Override
    public void open(String arg) {
        texte.maxLen = 500;
        Net.toServer(ClientPhone.action("bug_sync"));
    }

    private void va(boolean n) {
        nouveau = n;
        scroll = 0;
        os.focused = null;
    }

    @Override
    public boolean back() {
        if (!nouveau) return false;
        va(false);
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int top = y + TOP + (nouveau ? 20 : 28), bottom = y + h - 10;
        if (nouveau) navBar(g, "Nouveau bug", "Retour", this::back, null, null);
        else largeTitle(g, "Bugs", y + TOP + 7);
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 4 - scroll, fin = nouveau ? nouveau(g, cy) : liste(g, cy);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
    }

    private int liste(GuiGraphics g, int cy) {
        button(g, "Signaler un bug", x + 8, cy, w - 16, 20, ROUGE, () -> va(true));
        cy += 28;
        if (miens.isEmpty()) {
            empty(g, "check", "Aucun signalement", "Un souci en jeu ? Dis-le ici.", cy + 40);
            return cy + 80;
        }
        float k = Ui.snap(g, Ui.SMALL);
        for (int i = 0; i < miens.size(); i++) {
            CompoundTag b = miens.getCompound(i);
            String s = b.getString("statut"), rep = b.getString("reponse");
            List<String> l = Ui.wrap(font, b.getString("texte"), (int) ((w - 36) / k)), r = rep.isEmpty() ? List.of() : Ui.wrap(font, "Réponse : " + rep, (int) ((w - 36) / k));
            int ch = 40 + (l.size() + r.size()) * 9;
            Ui.roundRect(g, x + 8, cy, w - 16, ch, 10, Ui.card());
            Ui.label(g, "§l" + b.getString("genre"), x + 16, cy + 6, w - 32, Ui.fg());
            Ui.small(g, "N° " + b.getLong("id") + " · " + Ui.when(b.getLong("ts")), x + 16, cy + 17, w - 32, Ui.sub());
            int ly = cy + 27;
            for (String a : l) { Ui.scaled(g, a, x + 16, ly, Ui.SMALL, Ui.fg(), false); ly += 9; }
            for (String a : r) { Ui.scaled(g, a, x + 16, ly, Ui.SMALL, Ui.GREEN, false); ly += 9; }
            Ui.small(g, s, x + 16, ly + 2, w - 32, s.equals("Corrigé") ? Ui.GREEN : s.equals("Nouveau") ? ROUGE : Ui.sub());
            cy += ch + 6;
        }
        return cy;
    }

    private int nouveau(GuiGraphics g, int cy) {
        listRow(g, cy, scroll, ROUGE, "alert", "Genre", ServerBugs.GENRES.get(genre), true, 0, () -> genre = (genre + 1) % ServerBugs.GENRES.size());
        cy += ROW + 6;
        texte.render(os, g, x + 8, cy, w - 16, 110, Ui.card());
        cy += 116;
        boolean ok = texte.value.trim().length() >= 10;
        button(g, ok ? "Envoyer" : "Explique en quelques mots", x + 8, cy, w - 16, 20, ok ? ROUGE : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action("bug_envoie");
            t.putString("genre", ServerBugs.GENRES.get(genre));
            t.putString("texte", texte.value);
            t.putInt("ips", Minecraft.getInstance().getFps());
            Net.toServer(t);
            texte.value = "";
            va(false);
        });
        cy += 26;
        for (String a : Ui.wrap(font, "Partent avec : ton nom, ta position, la version du mod, tes images par seconde et ton ping.", (int) ((w - 24) / Ui.snap(g, Ui.SMALL)))) {
            Ui.scaled(g, a, x + 12, cy, Ui.SMALL, Ui.sub(), false);
            cy += 9;
        }
        return cy;
    }
}
