package com.minephone.services.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.ClientUrgences;
import com.minephone.client.gui.PageApp;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import com.minephone.services.Tarifs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.UUID;

/** Voiture : mes véhicules (assurance, contrôle technique, usure, carnet d'entretien), stations-service, constats, dépannage ; diagnostic avec la valise du garagiste. */
public class VoitureApp extends PageApp {
    private static final int ROUGE = 0xFFB03A2E;
    private static final List<String> PANNES = List.of("Panne moteur", "Pneu à plat", "Panne d'essence", "Accident", "Véhicule coincé");
    private final TextField recit = new TextField("Que s'est-il passé ?");
    private String plaque = "", autreNom = "";
    private UUID autre;
    private int ticks;

    public VoitureApp() {
        super("miens", ROUGE);
        recit.maxLen = 200;
    }

    @Override
    public void open(String arg) {
        ClientUrgences.request();
        ClientServices.envoie("auto_sync");
        if (arg.equals("diag")) {
            ClientServices.oublie("auto_diag");
            ClientServices.envoie("auto_diag");
            va("diag");
        } else if (arg.equals("alertes")) va("garagiste");
    }

    @Override
    public void tick() {
        if (page.equals("diag") && ++ticks % 40 == 0) ClientServices.envoie("auto_diag");
        if (page.equals("miens")) ClientServices.vehicules(); // positions et livraison en cours
    }

    @Override
    protected String[][] onglets() {
        String[] a = {"miens", "car", "Véhicules"}, b = {"depannage", "alert", "Dépannage"}, c = {"garagiste", "gear", "Garage"};
        return ClientUrgences.services.contains("depannage") ? new String[][]{a, b, c} : new String[][]{a, b};
    }

    @Override
    protected String titre() {
        return switch (page) {
            case "depannage" -> "Dépannage";
            case "garagiste" -> "Garage";
            case "diag" -> "Diagnostic";
            case "constat" -> "Constat";
            case "carnet" -> "Carnet";
            case "stations" -> "Stations";
            default -> "Voiture";
        };
    }

    private static String jours(int n) {
        return n < 0 ? "expiré" : n + " j";
    }

    @Override
    protected int page(GuiGraphics g, int cy) {
        return switch (page) {
            case "depannage" -> depannage(g, cy);
            case "garagiste" -> {
                int bas = demandes(g, "depannage", ROUGE, "gear", cy);
                yield bas + hint(g, "Valise de diagnostic en main, clic droit à côté d'un véhicule : état et contrôle technique.", bas) + 8;
            }
            case "diag" -> diag(g, cy);
            case "constat" -> constat(g, cy);
            case "carnet" -> carnet(g, cy);
            case "stations" -> stations(g, cy);
            default -> miens(g, cy);
        };
    }

    private int stations(GuiGraphics g, int cy) {
        var moi = Minecraft.getInstance().player;
        List<CompoundTag> l = ClientServices.stations();
        l.sort(java.util.Comparator.comparingDouble(s -> Math.hypot(s.getInt("x") - moi.getX(), s.getInt("z") - moi.getZ())));
        if (l.isEmpty()) {
            empty(g, "fuel", "Aucune station", "Une station apparaît ici dès que quelqu'un passe devant son totem.", cy + 45);
            return cy + 90;
        }
        for (CompoundTag s : l) {
            listRow(g, cy, scroll, Ui.ORANGE, "fuel", s.getString("nom"), ClientServices.distance(s), true, 0, () -> ClientServices.vaStation(s));
            cy += ROW;
            for (Tag x0 : s.getList("prix", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) x0;
                Ui.small(g, c.getString("n"), x + 31, cy + 2, w - 90, Ui.sub());
                Ui.smallRight(g, ClientServices.euros(c.getLong("c")) + "/" + c.getString("u"), x + w - 14, cy + 2, Ui.fg());
                cy += 10;
            }
            cy += 6;
        }
        return cy;
    }

    private static String reste(CompoundTag c, String k) {
        if (!c.contains(k)) return "jamais fait";
        long n = c.getLong(k + "Reste");
        return (n < 0 ? "expiré le " : "jusqu'au ") + c.getString(k);
    }

    private static int couleur(CompoundTag c, String k) {
        long n = c.getLong(k + "Reste");
        return !c.contains(k) || n < 0 ? Ui.RED : n <= 20 ? Ui.ORANGE : Ui.GREEN;
    }

    private int carnet(GuiGraphics g, int cy) {
        CompoundTag c = ClientServices.etat("auto_carnet");
        if (!c.getString("plaque").equals(plaque)) {
            loading(g, "Lecture du carnet", cy + 40, Ui.sub());
            return cy + 60;
        }
        Ui.label(g, "§l" + c.getString("modele"), x + 14, cy + 4, w - 28, Ui.fg());
        Ui.small(g, plaque + " · " + c.getInt("total") + " km au carnet", x + 14, cy + 15, w - 28, Ui.sub());
        cy += 27;
        listRow(g, cy, scroll, couleur(c, "assurance"), "check", "Assurance", reste(c, "assurance"), false, 0, null);
        cy += ROW;
        listRow(g, cy, scroll, couleur(c, "controle"), "check", "Contrôle", reste(c, "controle"), false, 0, null);
        cy += ROW;
        int u = c.getInt("usure");
        listRow(g, cy, scroll, u >= 100 ? Ui.RED : u >= 80 ? Ui.ORANGE : Ui.GREEN, "gear", "Entretien", u >= 100 ? "à faire" : "dans " + Math.max(1, c.getInt("reste")) + " km", false, 0, null);
        cy += ROW + 8;
        sectionTitle(g, "Historique", cy);
        cy += 12;
        var l = c.getList("l", Tag.TAG_COMPOUND);
        for (Tag t : l) {
            CompoundTag e = (CompoundTag) t;
            Ui.label(g, e.getString("quoi"), x + 14, cy + 2, w - 28, Ui.fg());
            Ui.small(g, e.getString("date") + " · " + e.getInt("km") + " km" + (e.getString("par").isEmpty() ? "" : " · " + e.getString("par")), x + 14, cy + 12, w - 28, Ui.sub());
            cy += 24;
        }
        if (l.isEmpty()) cy += hint(g, "Rien pour l'instant : assurance, contrôle technique, entretien et réparations s'inscriront ici.", cy);
        return cy + 8;
    }

    private int miens(GuiGraphics g, int cy) {
        CompoundTag res = ClientServices.reserve();
        if (res != null) {
            Ui.roundRect(g, x + 8, cy, w - 16, 46, 10, Ui.card());
            Ui.label(g, "§lEn réserve", x + 16, cy + 6, w - 32, Ui.ORANGE);
            Ui.small(g, ClientServices.stationProche(res), x + 16, cy + 17, w - 32, Ui.fg());
            button(g, "Itinéraire", x + 14, cy + 28, w - 28, 14, Ui.BLUE, () -> ClientServices.vaStation(res));
            cy += 52;
        }
        listRow(g, cy, scroll, Ui.ORANGE, "fuel", "Stations-service", null, true, 0, () -> va("stations"));
        cy += ROW + 6;
        for (Tag t : ClientServices.liste("auto", "constats")) {
            CompoundTag c = (CompoundTag) t;
            if (!c.getBoolean("asigner")) continue;
            Ui.roundRect(g, x + 8, cy, w - 16, 58, 10, Ui.card());
            Ui.label(g, "§lConstat de " + c.getString("avec"), x + 16, cy + 6, w - 32, Ui.ORANGE);
            Ui.small(g, c.getString("texte"), x + 16, cy + 18, w - 32, Ui.fg());
            int bw = (w - 36) / 2;
            button(g, "Signer", x + 14, cy + 38, bw, 14, Ui.GREEN, () -> signe(c.getLong("id"), false));
            button(g, "Refuser", x + 22 + bw, cy + 38, bw, 14, Ui.GRAY, () -> signe(c.getLong("id"), true));
            cy += 64;
        }
        var l = ClientServices.liste("auto", "v");
        if (l.isEmpty()) {
            empty(g, "car", "Aucun véhicule", "Immatricule ton véhicule à la préfecture : il apparaîtra ici.", cy + 45);
            return cy + 90;
        }
        for (Tag t : l) {
            CompoundTag v = (CompoundTag) t;
            String p = v.getString("plaque");
            Ui.label(g, "§l" + v.getString("modele"), x + 14, cy + 4, w - 28, Ui.fg());
            Ui.small(g, p + " · " + v.getInt("km") + " km depuis l'entretien", x + 14, cy + 15, w - 28, Ui.sub());
            cy += 27;
            listRow(g, cy, scroll, v.getInt("assurance") < 0 ? Ui.RED : Ui.GREEN, "check", "Assurance", jours(v.getInt("assurance")), false, 0, null);
            cy += ROW;
            listRow(g, cy, scroll, v.getInt("controle") < 0 ? Ui.RED : Ui.GREEN, "check", "Contrôle", jours(v.getInt("controle")), false, 0, null);
            cy += ROW;
            listRow(g, cy, scroll, v.getInt("usure") >= 80 ? Ui.RED : Ui.GRAY, "gear", "Usure", v.getInt("usure") + " %", false, 0, null);
            cy += ROW;
            boolean vu = !v.getString("dim").isEmpty();
            listRow(g, cy, scroll, v.getBoolean("absent") ? Ui.GRAY : Ui.BLUE, "pin", v.getBoolean("absent") ? "Dernière position" : "Position", vu ? ClientServices.distance(v) : "inconnue", false, 0, null);
            cy += ROW;
            listRow(g, cy, scroll, Ui.PURPLE, "list", "Carnet d'entretien", null, true, 0, () -> {
                plaque = p;
                ClientServices.oublie("auto_carnet");
                action("auto_carnet", p);
                va("carnet");
            });
            cy += ROW + 5;
            int bw = (w - 20) / 2;
            button(g, "Assurer · " + ClientServices.euros(Tarifs.ASSURANCE), x + 8, cy, bw, 18, Ui.GREEN, () -> {
                CompoundTag q = ClientPhone.action("auto_assure");
                q.putString("plaque", p);
                Net.toServer(q);
            });
            button(g, "Constat", x + 12 + bw, cy, bw, 18, ROUGE, () -> {
                plaque = p;
                autre = null;
                va("constat");
            });
            cy += 22;
            int arrive = v.getInt("arrive");
            button(g, arrive > 0 ? "Arrive dans " + arrive + " s" : "Faire livrer · " + ClientServices.euros(ClientServices.etat("auto").getLong("livraison")), x + 8, cy, bw, 18, vu && arrive == 0 ? Ui.ORANGE : Ui.GRAY, () -> {
                if (vu && arrive == 0) action("auto_livre", p);
            });
            button(g, "Itinéraire", x + 12 + bw, cy, bw, 18, vu ? Ui.BLUE : Ui.GRAY, () -> {
                if (vu) ClientServices.itineraire(v, v.getString("modele") + " · " + p);
            });
            cy += 28;
        }
        return cy;
    }

    private static void signe(long id, boolean non) {
        CompoundTag t = ClientPhone.action("auto_signe");
        t.putLong("constat", id);
        t.putBoolean("non", non);
        Net.toServer(t);
    }

    private int constat(GuiGraphics g, int cy) {
        listRow(g, cy, scroll, ROUGE, "car", "Mon véhicule", plaque, false, 0, null);
        cy += ROW + 6;
        if (autre == null) {
            sectionTitle(g, "Autre conducteur", cy);
            cy += 12;
            var moi = Minecraft.getInstance().player;
            int n = 0;
            for (Player o : moi.level().players()) {
                if (o == moi || o.distanceToSqr(moi) > 400) continue;
                String nom = o.getDisplayName().getString();
                listRow(g, cy, scroll, ROUGE, "person", nom, null, true, 0, () -> {
                    autre = o.getUUID();
                    autreNom = nom;
                });
                cy += ROW;
                n++;
            }
            return cy + (n == 0 ? hint(g, "Personne à moins de 20 blocs.", cy) : 0) + 8;
        }
        listRow(g, cy, scroll, ROUGE, "person", "Avec", autreNom, true, 0, () -> autre = null);
        cy = champ(g, recit, cy + ROW + 6, 70);
        boolean ok = recit.value.trim().length() >= 5;
        button(g, ok ? "Envoyer à signer" : "Raconte l'accident", x + 8, cy, w - 16, 20, ok ? ROUGE : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action("auto_constat");
            t.putString("plaque", plaque);
            t.putUUID("id", autre);
            t.putString("texte", recit.value);
            Net.toServer(t);
            recit.value = "";
            va("miens");
        });
        return cy + 26 + hint(g, "Une fois signé, un véhicule assuré est réparé gratuitement aux outils du garage, dans les " + Tarifs.SINISTRE_JOURS + " jours.", cy + 26) + 6;
    }

    private int depannage(GuiGraphics g, int cy) {
        CompoundTag a = monAppel("depannage");
        if (a != null) return suivi(g, a, ROUGE, cy);
        int d = ClientUrgences.dispo.getInt("depannage");
        cy += hint(g, d == 0 ? "Aucun dépanneur en service. Ta demande restera en attente." : d + (d > 1 ? " dépanneurs en service." : " dépanneur en service."), cy) + 8;
        for (String p : PANNES) {
            listRow(g, cy, scroll, ROUGE, "alert", p, null, true, 0, () -> ClientUrgences.demande("depannage", p));
            cy += ROW;
        }
        return cy + 6 + hint(g, "Ta position part avec la demande.", cy + 6) + 6;
    }

    private int diag(GuiGraphics g, int cy) {
        CompoundTag d = ClientServices.etat("auto_diag");
        if (!d.contains("a")) {
            loading(g, "Lecture du véhicule", cy + 40, Ui.sub());
            return cy + 60;
        }
        if (!d.contains("modele")) {
            empty(g, "car", "Aucun véhicule", "Approche-toi à moins de 7 blocs.", cy + 45);
            return cy + 80;
        }
        String p = d.getString("plaque"), non = d.getString("refus");
        Ui.fit(g, d.getString("modele"), x + w / 2f, cy + 4, w - 16, 1.1f, Ui.fg(), true);
        cy += 20;
        String[][] l = {{"Plaque", p.isEmpty() ? "aucune" : p}, {"Carrosserie", d.getInt("carrosserie") + " %"}, {"Pneus", d.getInt("pneus") == 0 ? "bons" : d.getInt("pneus") + " à plat"},
                {"Carburant", d.getInt("carburant") + " %"}, {"Usure", d.getInt("usure") + " %"}, {"Assurance", p.isEmpty() ? "-" : jours(d.getInt("assurance"))}, {"Contrôle", p.isEmpty() ? "-" : jours(d.getInt("controle"))}};
        for (String[] k : l) {
            listRow(g, cy, scroll, 0, null, k[0], k[1], false, 0, null);
            cy += ROW;
        }
        cy += 8;
        if (p.isEmpty()) return cy + hint(g, "Sans carte grise, pas d'entretien suivi ni de contrôle technique.", cy) + 6;
        button(g, "Faire l'entretien (1 kit)", x + 8, cy, w - 16, 20, Ui.BLUE, () -> action("auto_entretien", p));
        cy += 25;
        if (!d.getBoolean("garagiste")) return cy + hint(g, "Le contrôle technique est réservé aux garagistes.", cy) + 6;
        button(g, non.isEmpty() ? "Accorder le contrôle technique" : "Refusé : " + non, x + 8, cy, w - 16, 20, non.isEmpty() ? Ui.GREEN : Ui.GRAY, () -> {
            if (non.isEmpty()) action("auto_controle", p);
        });
        return cy + 28;
    }

    private static void action(String a, String plaque) {
        CompoundTag t = ClientPhone.action(a);
        t.putString("plaque", plaque);
        Net.toServer(t);
    }
}
