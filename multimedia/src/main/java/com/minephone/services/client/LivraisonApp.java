package com.minephone.services.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.PageApp;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.immo.Bail;
import com.minephone.network.Net;
import com.minephone.services.Tarifs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Locale;
import java.util.UUID;

/** Livraison : courses à prendre, mes colis, et envoi de l'objet tenu en main. */
public class LivraisonApp extends PageApp {
    private static final int BRUN = 0xFF9A5B2A;
    private final TextField cherche = new TextField("Destinataire…"), prix = new TextField("Prix de la course (€)");
    private UUID dest;
    private String destNom = "";

    public LivraisonApp() {
        super("courses", BRUN);
        prix.maxLen = 8;
    }

    @Override
    public void open(String arg) {
        ClientServices.envoie("liv_sync");
    }

    @Override
    protected String[][] onglets() {
        return new String[][]{{"courses", "nav", "Courses"}, {"colis", "bag", "Mes colis"}, {"envoyer", "send", "Envoyer"}};
    }

    @Override
    protected String titre() {
        return page.equals("colis") ? "Mes colis" : page.equals("envoyer") ? "Envoyer" : "Livraison";
    }

    @Override
    protected int page(GuiGraphics g, int cy) {
        if (page.equals("envoyer")) return envoyer(g, cy);
        boolean courses = page.equals("courses");
        int n = 0;
        for (Tag t : ClientServices.liste("livraison", "l")) {
            CompoundTag c = (CompoundTag) t;
            boolean mien = c.getBoolean("exp") || c.getBoolean("dest");
            if (courses == mien) continue;
            cy = colis(g, c, cy, mien);
            n++;
        }
        if (n > 0) return cy;
        empty(g, "bag", courses ? "Aucune course" : "Aucun colis", courses ? "Les colis à livrer s'affichent ici : tout le monde peut livrer." : "Envoie un objet depuis l'onglet Envoyer.", cy + 45);
        return cy + 90;
    }

    private int colis(GuiGraphics g, CompoundTag c, int cy, boolean mien) {
        int st = c.getInt("statut");
        long id = c.getLong("id");
        boolean liv = c.getBoolean("liv"), exp = c.getBoolean("exp");
        String bouton = liv ? "Remettre le colis" : !mien ? "Prendre le colis" : c.getBoolean("dest") && st == 2 ? "Retirer" : exp && st < 2 ? "Annuler" : "";
        String action = liv ? "liv_livre" : !mien ? "liv_prend" : c.getBoolean("dest") && st == 2 ? "liv_retire" : "liv_annule";
        CompoundTag but = liv ? c.getCompound("chez") : mien ? new CompoundTag() : c;
        boolean gps = but.contains("x");
        int ch = 40 + (gps ? 18 : 0) + (bouton.isEmpty() ? 0 : 18);
        Ui.roundRect(g, x + 8, cy, w - 16, ch, 10, Ui.card());
        Ui.label(g, "§l" + (mien ? c.getString("quoi") : "Pour " + c.getString("destNom")), x + 16, cy + 6, w - 32, Ui.fg());
        Ui.small(g, exp ? "Pour " + c.getString("destNom") : "De " + c.getString("expNom"), x + 16, cy + 17, w - 32, Ui.sub());
        Ui.small(g, (st == 0 ? "À prendre" : st == 1 ? "En route" : "À retirer chez toi") + (c.getLong("prix") > 0 ? " · " + ClientServices.euros(c.getLong("prix")) : "") + (gps ? " · " + ClientServices.distance(but) : ""),
                x + 16, cy + 27, w - 32, st == 0 ? Ui.ORANGE : Ui.GREEN);
        int by = cy + 38;
        if (gps) {
            button(g, "Itinéraire", x + 14, by, w - 28, 14, Ui.BLUE, () -> ClientServices.itineraire(but, liv ? "Livraison · " + c.getString("destNom") : "Colis de " + c.getString("expNom")));
            by += 18;
        }
        if (!bouton.isEmpty()) button(g, bouton, x + 14, by, w - 28, 14, action.equals("liv_annule") ? Ui.GRAY : BRUN, () -> ClientServices.envoie(action, "colis", id));
        if (liv && !gps) return cy + ch + 4 + hint(g, c.getString("destNom") + " n'a pas de logement : remets-lui en main propre.", cy + ch + 4) + 6;
        return cy + ch + 6;
    }

    private int envoyer(GuiGraphics g, int cy) {
        var m = Minecraft.getInstance().player.getMainHandItem();
        listRow(g, cy, scroll, BRUN, "bag", "En main", m.isEmpty() ? "rien" : m.getCount() + " × " + m.getHoverName().getString(), false, 0, null);
        cy += ROW + 8;
        if (dest == null) {
            cy = champ(g, cherche, cy, 18);
            String q = cherche.value.trim().toLowerCase(Locale.ROOT);
            for (Tag t : ClientServices.liste("livraison", "gens")) {
                CompoundTag c = (CompoundTag) t;
                if (!c.getString("nom").toLowerCase(Locale.ROOT).contains(q)) continue;
                listRow(g, cy, scroll, BRUN, "person", c.getString("nom"), null, true, 0, () -> {
                    dest = c.getUUID("id");
                    destNom = c.getString("nom");
                    os.focused = null;
                });
                cy += ROW;
            }
            return cy + 6;
        }
        listRow(g, cy, scroll, BRUN, "person", "Pour", destNom, true, 0, () -> dest = null);
        cy = champ(g, prix, cy + ROW + 8, 18);
        long p = Bail.centimes(prix.value);
        boolean ok = !m.isEmpty() && p >= Tarifs.LIVRAISON_MIN && p <= Tarifs.LIVRAISON_MAX;
        button(g, m.isEmpty() ? "Tiens l'objet à envoyer" : ok ? "Confier et payer " + ClientServices.euros(p) : "De 1 € à 1 000 €", x + 8, cy, w - 16, 20, ok ? BRUN : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action("liv_envoie");
            t.putUUID("dest", dest);
            t.putLong("prix", p);
            Net.toServer(t);
            dest = null;
            prix.value = "";
            va("colis");
        });
        return cy + 26 + hint(g, "Le livreur vient le chercher ici. Sans livreur, tu peux annuler : l'objet et l'argent te reviennent.", cy + 26) + 6;
    }
}
