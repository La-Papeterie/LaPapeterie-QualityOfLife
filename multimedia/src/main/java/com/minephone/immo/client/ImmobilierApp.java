package com.minephone.immo.client;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.immo.Bail;
import com.minephone.immo.MetreItem;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.UUID;

/** Immobilier : annonces, fiche d'un logement (acheter, louer, clés, colocataires, bail) et rédaction d'une annonce. */
public class ImmobilierApp extends App {
    private static final int COULEUR = 0xFF1C8A86;
    /** « annonces », « miens », « fiche », « annonce » (formulaire) ou « colocs ». */
    private String page = "annonces", onglet = "annonces", sur = "";
    /** Logement de la fiche ; 0 dans le formulaire : nouveau. */
    private long id;
    private int scroll, filtre;
    private boolean ville;
    private String agence = "";
    private final TextField nom = new TextField("Nom : Villa des Pins…"), desc = new TextField("Description…"),
            prix = new TextField("Vide : pas à vendre"), loyer = new TextField("Vide : pas à louer");

    @Override
    public void open(String arg) {
        nom.maxLen = 32;
        desc.maxLen = 200;
        prix.maxLen = loyer.maxLen = 14;
        Net.toServer(ClientPhone.action("immo_sync"));
        if (arg.equals("nouveau")) formulaire(null);
        else if (arg.matches("\\d+")) {
            id = Long.parseLong(arg);
            va("fiche");
        }
    }

    private void va(String p) {
        page = p;
        scroll = 0;
        sur = "";
        os.focused = null;
        if (p.equals("annonces") || p.equals("miens")) onglet = p;
    }

    @Override
    public boolean back() {
        if (page.equals("annonces") || page.equals("miens")) return false;
        va(page.equals("fiche") || id == 0 ? onglet : "fiche");
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private static String euros(long c) {
        return fr.lapapeterie.economie.bank.EconomyAPI.format(c);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        CompoundTag l = ClientImmo.get(id);
        if (l == null && (page.equals("fiche") || page.equals("colocs"))) va(onglet);
        boolean racine = page.equals("annonces") || page.equals("miens");
        int top = y + TOP + (racine ? 28 : 20), bottom = racine ? y + h - TABS : y + h - 10;
        if (racine) largeTitle(g, page.equals("miens") ? "Chez moi" : "Immobilier", y + TOP + 7);
        else navBar(g, page.equals("annonce") ? id == 0 ? "Nouveau logement" : "Annonce" : page.equals("colocs") ? "Colocataires" : l.getString("nom"), "Retour", this::back, null, null);
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 4 - scroll;
        int fin = switch (page) {
            case "fiche" -> fiche(g, l, cy);
            case "annonce" -> annonce(g, cy);
            case "colocs" -> colocs(g, l, cy);
            default -> liste(g, cy);
        };
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
        if (racine) tabBar(g, new String[][]{{"annonces", "search", "Annonces"}, {"miens", "home", "Chez moi"}}, page, COULEUR, this::va);
    }

    // ------------------------------------------------ listes

    private int liste(GuiGraphics g, int cy) {
        boolean miens = page.equals("miens");
        if (!miens) {
            segmented(g, new String[]{"Tout", "Acheter", "Louer"}, filtre, x + 8, cy, w - 16, i -> {
                filtre = i;
                scroll = 0;
            });
            cy += 22;
        }
        List<CompoundTag> l = ClientImmo.logements.stream().filter(a -> miens ? a.getBoolean("habite") || a.getBoolean("proprio")
                : !a.getBoolean("loue") && (filtre != 2 && a.getLong("prix") > 0 || filtre != 1 && a.getLong("loyer") > 0)).toList();
        if (l.isEmpty()) {
            empty(g, "home", miens ? "Pas encore de logement" : "Aucune annonce", miens ? "Achète ou loue un logement dans les annonces." : "Les logements à vendre et à louer s'affichent ici.", cy + 45);
            return cy + 90;
        }
        for (CompoundTag a : l) {
            Ui.roundRect(g, x + 8, cy, w - 16, 46, 10, Ui.card());
            Ui.roundRect(g, x + 8, cy + 7, 3, 32, 1, COULEUR);
            Ui.label(g, "§l" + a.getString("nom"), x + 16, cy + 6, w - 32, Ui.fg());
            Ui.small(g, miens ? statut(a) : offre(a), x + 16, cy + 18, w - 32, miens ? Ui.sub() : COULEUR);
            Ui.small(g, taille(a) + " · " + ClientImmo.distance(a), x + 16, cy + 29, w - 32, Ui.sub());
            long i = a.getLong("id");
            os.hit(x + 8, cy, w - 16, 46, () -> {
                id = i;
                va("fiche");
            });
            cy += 52;
        }
        return cy;
    }

    private static String offre(CompoundTag a) {
        String v = a.getLong("prix") > 0 ? euros(a.getLong("prix")) : "", b = a.getLong("loyer") > 0 ? euros(a.getLong("loyer")) + " / semaine" : "";
        return v.isEmpty() ? b : b.isEmpty() ? v : v + " · " + b;
    }

    private static String statut(CompoundTag a) {
        if (a.getBoolean("loue")) return a.getBoolean("proprio") ? "Loué à " + a.getString("locataire") : a.getBoolean("chef") ? "Locataire" : "Colocataire";
        return a.getBoolean("habite") ? "Occupé par toi" : offre(a).isEmpty() ? "Libre" : "En ligne : " + offre(a);
    }

    private static String taille(CompoundTag a) {
        int c = a.getInt("bx") - a.getInt("ax") + 1, d = a.getInt("bz") - a.getInt("az") + 1;
        return c + " × " + d + " (" + c * d + " m²)";
    }

    // ------------------------------------------------ fiche

    /** Bouton à confirmer : le premier appui change le texte, le second agit. */
    private int confirme(GuiGraphics g, String cle, String label, int cy, int couleur, Runnable r) {
        boolean ok = sur.equals(cle);
        button(g, ok ? "Appuie encore pour confirmer" : label, x + 8, cy, w - 16, 20, ok ? Ui.ORANGE : couleur, () -> {
            if (ok) {
                sur = "";
                r.run();
            } else sur = cle;
        });
        return cy + 25;
    }

    private int info(GuiGraphics g, int cy, String k, String v) {
        listRow(g, cy, scroll, 0, null, k, v, false, 0, null);
        return cy + ROW;
    }

    private void offre(String a, CompoundTag l, long montant) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong("id", l.getLong("id"));
        t.putLong("prix", montant); // le serveur refuse si l'annonce a changé entre-temps
        Net.toServer(t);
    }

    private int fiche(GuiGraphics g, CompoundTag l, int cy) {
        boolean loue = l.getBoolean("loue"), gere = l.getBoolean("gere"), habite = l.getBoolean("habite"), chef = l.getBoolean("chef"), pro = l.getBoolean("proprio");
        long p = l.getLong("prix"), b = l.getLong("loyer"), i = l.getLong("id");
        if (!l.getString("desc").isEmpty()) cy += hint(g, l.getString("desc"), cy + 2) + 8;
        cy = info(g, cy, "Surface", taille(l));
        cy = info(g, cy, "Propriétaire", pro ? "Toi" : l.getString("vendeur"));
        if (!l.getString("agenceNom").isEmpty()) cy = info(g, cy, "Agence", l.getString("agenceNom"));
        if (l.contains("locataire")) {
            cy = info(g, cy, "Locataire", l.getString("locataire"));
            cy = info(g, cy, "Loyer", euros(l.getLong("bail")) + " / sem.");
            cy = info(g, cy, l.getInt("retard") > 0 ? "Impayé depuis" : "Prochain loyer", l.getInt("retard") > 0 ? l.getInt("retard") + " j" : "dans " + l.getInt("jours") + " j");
            if (l.getInt("preavis") > 0) cy = info(g, cy, "Fin du bail", "dans " + l.getInt("preavis") + " j");
        }
        cy += 8;
        button(g, "Itinéraire · " + ClientImmo.distance(l), x + 8, cy, w - 16, 20, Ui.BLUE, () -> ClientImmo.itineraire(l));
        cy += 25;
        if (!loue && !pro) {
            if (p > 0) cy = confirme(g, "achete", "Acheter · " + euros(p), cy, Ui.GREEN, () -> offre("immo_achete", l, p));
            if (b > 0) cy = confirme(g, "loue", "Louer · " + euros(b) + " / semaine", cy, COULEUR, () -> offre("immo_loue", l, b));
            if (b > 0) cy += hint(g, "À la signature : un loyer et une caution du même montant. Le loyer part tous les 7 jours où tu joues.", cy) + 6;
        }
        if (habite) {
            sectionTitle(g, "Mon logement", cy + 2);
            cy += 14;
            listRow(g, cy, scroll, Ui.ORANGE, "key", "Nouvelle clé", null, false, 0, () -> ClientImmo.action("immo_cle", i));
            cy += ROW;
            if (chef) {
                listRow(g, cy, scroll, Ui.GRAY, "lock", "Changer les serrures", null, false, 0, () -> ClientImmo.action("immo_serrure", i));
                cy += ROW;
                listRow(g, cy, scroll, COULEUR, "people", "Colocataires", String.valueOf(l.getList("colocs", Tag.TAG_COMPOUND).size()), true, 0, () -> va("colocs"));
                cy += ROW;
            }
            cy += 8;
            if (loue || !chef) cy = confirme(g, "part", "Quitter le logement", cy, Ui.RED, () -> ClientImmo.action("immo_part", i));
        }
        if (gere) {
            sectionTitle(g, "Gestion", cy + 2);
            cy += 14;
            listRow(g, cy, scroll, COULEUR, "pencil", loue ? "Modifier l'annonce" : "Vendre, louer, modifier", null, true, 0, () -> formulaire(l));
            cy += ROW + 8;
            if (loue && l.getInt("retard") >= Bail.RETARD) cy = confirme(g, "conge", "Expulser pour impayé", cy, Ui.RED, () -> ClientImmo.action("immo_conge", i));
            else if (loue && l.getInt("preavis") == 0) cy = confirme(g, "conge", "Donner congé (" + Bail.PREAVIS + " jours)", cy, Ui.RED, () -> ClientImmo.action("immo_conge", i));
            if (!loue && l.getBoolean("retirable")) cy = confirme(g, "supprime", "Retirer ce logement", cy, Ui.RED, () -> ClientImmo.action("immo_supprime", i));
        }
        return cy;
    }

    private void coloc(CompoundTag l, UUID u) {
        CompoundTag t = ClientPhone.action("immo_coloc");
        t.putLong("id", l.getLong("id"));
        t.putUUID("joueur", u);
        Net.toServer(t);
    }

    private int colocs(GuiGraphics g, CompoundTag l, int cy) {
        var la = l.getList("colocs", Tag.TAG_COMPOUND);
        for (Tag x : la) {
            CompoundTag c = (CompoundTag) x;
            listRow(g, cy, scroll, Ui.RED, "minus", c.getString("nom"), "Retirer", false, 0, () -> coloc(l, c.getUUID("id")));
            cy += ROW;
        }
        if (!la.isEmpty()) cy += 10;
        sectionTitle(g, "À côté de toi", cy);
        cy += 12;
        var moi = Minecraft.getInstance().player;
        int n = 0;
        for (Player o : moi.level().players()) {
            if (o == moi || o.distanceToSqr(moi) > 400 || la.stream().anyMatch(x -> ((CompoundTag) x).getUUID("id").equals(o.getUUID()))) continue;
            listRow(g, cy, scroll, Ui.GREEN, "plus", o.getDisplayName().getString(), "Ajouter", false, 0, () -> coloc(l, o.getUUID()));
            cy += ROW;
            n++;
        }
        return cy + 4 + hint(g, n == 0 ? "Personne à moins de 20 blocs. Un colocataire doit être à côté de toi pour recevoir sa clé."
                : "Il reçoit une clé et peut construire et ouvrir les coffres.", cy + 4) + 8;
    }

    // ------------------------------------------------ formulaire

    private static String saisie(long c) {
        return c == 0 ? "" : c % 100 == 0 ? String.valueOf(c / 100) : java.math.BigDecimal.valueOf(c, 2).toPlainString().replace('.', ',');
    }

    private void formulaire(CompoundTag l) {
        id = l == null ? 0 : l.getLong("id");
        nom.value = l == null ? "" : l.getString("nom");
        desc.value = l == null ? "" : l.getString("desc");
        prix.value = l == null ? "" : saisie(l.getLong("prix"));
        loyer.value = l == null ? "" : saisie(l.getLong("loyer"));
        agence = l == null ? "" : l.getString("agence");
        ville = false;
        va("annonce");
    }

    private int champ(GuiGraphics g, String titre, TextField f, int cy, int ch) {
        sectionTitle(g, titre, cy);
        f.render(os, g, x + 8, cy + 10, w - 16, ch, Ui.card());
        return cy + ch + 16;
    }

    private int annonce(GuiGraphics g, int cy) {
        CompoundTag l = ClientImmo.get(id);
        boolean loue = l != null && l.getBoolean("loue");
        if (id == 0 && MetreItem.mesure(Minecraft.getInstance().player) == null) {
            empty(g, "home", "Rien de mesuré", "Mètre laser en main : clique deux coins opposés du logement, puis en l'air.", cy + 45);
            return cy + 100;
        }
        cy = champ(g, "Nom", nom, cy + 2, 18);
        cy = champ(g, "Description", desc, cy, 40);
        if (!loue) cy = champ(g, "Prix de vente (€)", prix, cy, 18);
        cy = champ(g, loue ? "Prochain loyer par semaine (€)" : "Loyer par semaine (€)", loyer, cy, 18);
        if (!ClientImmo.agences.isEmpty()) {
            String n = "Aucune";
            for (CompoundTag a : ClientImmo.agences) if (a.getString("id").equals(agence)) n = a.getString("nom");
            listRow(g, cy, scroll, COULEUR, "briefcase", "Agence (5 %)", n, true, 0, this::agenceSuivante);
            cy += ROW + 8;
        }
        if (id == 0 && ClientImmo.mairie) {
            cell(g, x + 6, cy, w - 12, ROW, scroll);
            Ui.label(g, "Appartient à la ville", x + 14, cy + 8, w - 56, Ui.fg());
            toggle(g, x + w - 34, cy + 5, ville, () -> ville = !ville);
            cy += ROW + 8;
        }
        long p = loue ? 0 : Bail.centimes(prix.value), b = Bail.centimes(loyer.value);
        boolean ok = p >= 0 && b >= 0 && nom.value.trim().length() >= 2;
        if (id == 0) cy += hint(g, "Place-toi devant l'entrée : c'est là que mènera l'itinéraire.", cy) + 6;
        else if (!loue) cy += hint(g, "Avec un prix ou un loyer, le logement se libère pour les visites : ses serrures sont retirées.", cy) + 6;
        button(g, p < 0 || b < 0 ? "Montant illisible" : ok ? "Enregistrer" : "Donne un nom", x + 8, cy, w - 16, 20, ok ? Ui.GREEN : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action(id == 0 ? "immo_cree" : "immo_modifie");
            t.putLong("id", id);
            t.putString("nom", nom.value);
            t.putString("desc", desc.value);
            t.putLong("prix", p);
            t.putLong("loyer", b);
            t.putString("agence", agence);
            t.putBoolean("ville", ville);
            Net.toServer(t);
            va(id == 0 ? "miens" : "fiche");
        });
        return cy + 26;
    }

    private void agenceSuivante() {
        List<CompoundTag> a = ClientImmo.agences;
        int i = -1;
        for (int k = 0; k < a.size(); k++) if (a.get(k).getString("id").equals(agence)) i = k;
        agence = i + 1 < a.size() ? a.get(i + 1).getString("id") : "";
    }
}
