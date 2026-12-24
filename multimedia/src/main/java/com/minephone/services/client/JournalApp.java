package com.minephone.services.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.PageApp;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Journal local : à la une, lecture d'un article, et rédaction pour les journalistes. */
public class JournalApp extends PageApp {
    private static final int ENCRE = 0xFF8E2A2A;
    private final TextField titre = new TextField("Titre"), corps = new TextField("Texte de l'article…");
    private long id;

    public JournalApp() {
        super("une", ENCRE);
        titre.maxLen = 80;
        corps.maxLen = 1500;
    }

    @Override
    public void open(String arg) {
        ClientServices.envoie("presse_sync");
    }

    private static String journal() {
        return ClientServices.etat("presse").getString("journal");
    }

    @Override
    protected String[][] onglets() {
        return journal().isEmpty() ? new String[][]{{"une", "doc", "À la une"}} : new String[][]{{"une", "doc", "À la une"}, {"ecrire", "pencil", "Écrire"}};
    }

    @Override
    protected String titre() {
        return page.equals("ecrire") ? "Écrire" : page.equals("article") ? "Article" : "Le Journal";
    }

    @Override
    protected int page(GuiGraphics g, int cy) {
        var l = ClientServices.liste("presse", "l");
        if (page.equals("ecrire")) {
            cy += hint(g, "Article pour « " + journal() + " », signé de ton nom.", cy) + 6;
            cy = champ(g, titre, cy, 18);
            cy = champ(g, corps, cy, 120);
            boolean ok = titre.value.trim().length() >= 4 && corps.value.trim().length() >= 20;
            button(g, ok ? "Publier" : "Titre et texte à compléter", x + 8, cy, w - 16, 20, ok ? ENCRE : Ui.GRAY, () -> {
                if (!ok) return;
                CompoundTag t = ClientPhone.action("presse_publie");
                t.putString("titre", titre.value);
                t.putString("texte", corps.value);
                Net.toServer(t);
                titre.value = corps.value = "";
                va("une");
            });
            return cy + 26;
        }
        if (page.equals("article")) {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag c = l.getCompound(i);
                if (c.getLong("id") != id) continue;
                Ui.small(g, c.getString("journal").toUpperCase(java.util.Locale.ROOT), x + 12, cy + 2, w - 24, ENCRE);
                cy += 13;
                cy += texte(g, "§l" + c.getString("titre"), x + 12, cy, w - 24, 1.2f, Ui.fg()) + 4;
                Ui.small(g, c.getString("date") + " · " + c.getString("nom"), x + 12, cy, w - 24, Ui.sub());
                cy += 14;
                g.fill(x + 12, cy, x + w - 12, cy + 1, Ui.sep());
                cy += 7;
                cy += texte(g, c.getString("texte"), x + 12, cy, w - 24, .9f, Ui.fg()) + 10;
                if (c.getBoolean("retire")) {
                    button(g, "Retirer l'article", x + 8, cy, w - 16, 18, Ui.GRAY, () -> {
                        ClientServices.envoie("presse_retire", "article", id);
                        va("une");
                    });
                    cy += 24;
                }
                return cy;
            }
            va("une");
            return cy;
        }
        if (l.isEmpty()) {
            empty(g, "doc", "Rien à la une", "Les journalistes publient ici les nouvelles de la ville.", cy + 45);
            return cy + 90;
        }
        for (int i = l.size() - 1; i >= 0; i--) {
            CompoundTag c = l.getCompound(i);
            boolean une = i == l.size() - 1;
            int ch = une ? 66 : 44;
            Ui.roundRect(g, x + 8, cy, w - 16, ch, 10, Ui.card());
            Ui.roundRect(g, x + 8, cy + 7, 3, ch - 14, 1, ENCRE);
            Ui.small(g, c.getString("journal") + " · " + Ui.when(c.getLong("ts")), x + 16, cy + 6, w - 32, ENCRE);
            Ui.label(g, "§l" + c.getString("titre"), x + 16, cy + 17, w - 32, Ui.fg());
            String t = c.getString("texte").replace('\n', ' ');
            Ui.small(g, t, x + 16, cy + 29, w - 32, Ui.sub());
            if (une) Ui.small(g, "Par " + c.getString("nom") + " · lire la suite", x + 16, cy + 50, w - 32, Ui.BLUE);
            long k = c.getLong("id");
            os.hit(x + 8, cy, w - 16, ch, () -> {
                id = k;
                va("article");
            });
            cy += ch + 6;
        }
        return cy;
    }
}
