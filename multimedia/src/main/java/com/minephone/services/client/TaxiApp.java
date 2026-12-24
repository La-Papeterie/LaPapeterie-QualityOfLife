package com.minephone.services.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.ClientUrgences;
import com.minephone.client.gui.PageApp;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Taxi : commander, accepter et payer une course ; pour les chauffeurs, les demandes et le compteur. */
public class TaxiApp extends PageApp {
    private static final int JAUNE = 0xFFC98A06;
    private final TextField ou = new TextField("Où vas-tu ?");

    public TaxiApp() {
        super("client", JAUNE);
        ou.maxLen = 60;
    }

    @Override
    public void open(String arg) {
        ClientUrgences.request();
        ClientServices.envoie("taxi_sync");
        if (arg.equals("alertes")) va("chauffeur");
    }

    @Override
    protected String[][] onglets() {
        return ClientUrgences.services.contains("taxi") ? new String[][]{{"client", "person", "Client"}, {"chauffeur", "car", "Chauffeur"}} : new String[][]{{"client", "person", "Client"}};
    }

    @Override
    protected String titre() {
        return "Taxi";
    }

    private int course(GuiGraphics g, CompoundTag c, int cy) {
        Ui.roundRect(g, x + 8, cy, w - 16, 62, 10, Ui.card());
        Ui.label(g, "§l" + (c.getBoolean("chauffeur") ? "Client : " : "Chauffeur : ") + c.getString("nom"), x + 16, cy + 7, w - 32, Ui.fg());
        Ui.fit(g, ClientServices.euros(c.getLong("prix")), x + w / 2f, cy + 20, w - 32, 1.6f, JAUNE, true);
        Ui.small(g, c.getBoolean("ok") ? c.getInt("metres") + " m parcourus" : c.getBoolean("chauffeur") ? "En attente de son accord" : "Prise en charge 3 €, puis 1 € les 100 m", x + 16, cy + 45, w - 32, Ui.sub());
        cy += 68;
        if (!c.getBoolean("ok") && !c.getBoolean("chauffeur")) {
            button(g, "Accepter la course", x + 8, cy, w - 16, 20, Ui.GREEN, () -> ClientServices.envoie("taxi_ok"));
            cy += 25;
        }
        button(g, c.getBoolean("ok") ? "Terminer et payer" : "Annuler", x + 8, cy, w - 16, 20, c.getBoolean("ok") ? JAUNE : Ui.GRAY, () -> ClientServices.envoie("taxi_fin"));
        return cy + 28;
    }

    @Override
    protected int page(GuiGraphics g, int cy) {
        CompoundTag c = ClientServices.etat("taxi");
        if (c.contains("nom")) return course(g, c, cy);
        if (page.equals("chauffeur")) {
            cy = demandes(g, "taxi", JAUNE, "car", cy);
            sectionTitle(g, "Client à bord", cy + 4);
            cy += 16;
            var moi = Minecraft.getInstance().player;
            int n = 0;
            for (Player o : moi.level().players()) {
                if (o == moi || o.distanceToSqr(moi) > 64) continue;
                listRow(g, cy, scroll, JAUNE, "person", o.getDisplayName().getString(), "Compteur", true, 0, () -> {
                    CompoundTag t = ClientPhone.action("taxi_propose");
                    t.putUUID("id", o.getUUID());
                    Net.toServer(t);
                });
                cy += ROW;
                n++;
            }
            return cy + (n == 0 ? hint(g, "Personne à côté de toi.", cy) : 0) + 8;
        }
        CompoundTag a = monAppel("taxi");
        if (a != null) return suivi(g, a, JAUNE, cy);
        int d = ClientUrgences.dispo.getInt("taxi");
        cy += hint(g, d == 0 ? "Aucun chauffeur en service. Ta demande restera en attente." : d + (d > 1 ? " chauffeurs en service." : " chauffeur en service."), cy) + 8;
        ou.onEnter = v -> commande();
        cy = champ(g, ou, cy, 18);
        button(g, "Commander un taxi ici", x + 8, cy, w - 16, 20, JAUNE, this::commande);
        return cy + 28 + hint(g, "3 € de prise en charge, puis 1 € les 100 m. Tu acceptes le compteur avant de partir, tu paies à l'arrivée.", cy + 28) + 6;
    }

    private void commande() {
        ClientUrgences.demande("taxi", ou.value.isBlank() ? "Course" : "Vers " + ou.value.trim());
        ou.value = "";
    }
}
