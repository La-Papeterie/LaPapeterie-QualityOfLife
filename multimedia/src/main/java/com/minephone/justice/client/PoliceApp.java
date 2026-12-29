package com.minephone.justice.client;

import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.immo.Bail;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.UUID;

/** Police : porter plainte et suivre ses plaintes ; pour les agents, plaintes à traiter et casier judiciaire ; pour la mairie, cellules. */
public class PoliceApp extends App {
    private static final int BLEU = 0xFF24449C;
    private static final List<String> MOTIFS = List.of("Agression", "Vol", "Cambriolage", "Dégradation", "Menaces", "Escroquerie", "Autre");
    /** « plaintes », « fichier », « cellules » (onglets), « nouvelle » ou « dossier ». */
    private String page = "plaintes", onglet = "plaintes";
    private int scroll, motif;
    private UUID qui;
    private final TextField contre = new TextField("Contre qui ? (facultatif)"), texte = new TextField("Que s'est-il passé ?"),
            cherche = new TextField("Nom ou plaque…"), raison = new TextField("Motif de l'inscription"), amende = new TextField("Amende en € (facultatif)");

    @Override
    public void open(String arg) {
        texte.maxLen = 300;
        contre.maxLen = 40;
        raison.maxLen = 80;
        amende.maxLen = 9;
        ClientJustice.envoie("justice_sync", null);
    }

    private void va(String p) {
        page = p;
        scroll = 0;
        os.focused = null;
        if (List.of("plaintes", "fichier", "cameras", "cellules").contains(p)) onglet = p;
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
        boolean racine = page.equals(onglet), onglets = ClientJustice.police || ClientJustice.mairie;
        if ((page.equals("fichier") || page.equals("cameras")) && !ClientJustice.police || page.equals("cellules") && !ClientJustice.mairie) va("plaintes");
        int top = y + TOP + (racine ? 28 : 20), bottom = racine && onglets ? y + h - TABS : y + h - 10;
        if (racine) largeTitle(g, page.equals("fichier") ? "Casier" : page.equals("cameras") ? "Caméras" : page.equals("cellules") ? "Cellules" : "Police", y + TOP + 7);
        else navBar(g, page.equals("nouvelle") ? "Porter plainte" : "Dossier", "Retour", this::back, null, null);
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 4 - scroll;
        int fin = switch (page) {
            case "nouvelle" -> nouvelle(g, cy);
            case "fichier" -> fichier(g, cy);
            case "dossier" -> dossier(g, cy);
            case "cameras" -> cameras(g, cy);
            case "cellules" -> cellules(g, cy);
            default -> plaintes(g, cy);
        };
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, fin + scroll - bottom + 4));
        if (!racine || !onglets) return;
        List<String[]> t = new java.util.ArrayList<>();
        t.add(new String[]{"plaintes", "list", "Plaintes"});
        if (ClientJustice.police) {
            t.add(new String[]{"fichier", "people", "Casier"});
            t.add(new String[]{"cameras", "camera", "Caméras"});
        }
        if (ClientJustice.mairie) t.add(new String[]{"cellules", "lock", "Cellules"});
        tabBar(g, t.toArray(new String[0][]), page, BLEU, this::va);
    }

    private int plaintes(GuiGraphics g, int cy) {
        button(g, "Porter plainte", x + 8, cy, w - 16, 20, BLEU, () -> va("nouvelle"));
        cy += 28;
        if (ClientJustice.plaintes.isEmpty()) {
            empty(g, "check", "Aucune plainte", "En cas d'urgence, appelle le 17.", cy + 40);
            return cy + 80;
        }
        for (int i = ClientJustice.plaintes.size() - 1; i >= 0; i--) {
            CompoundTag c = ClientJustice.plaintes.getCompound(i);
            boolean fini = c.getString("statut").startsWith("Class"), agir = ClientJustice.police && !fini && !c.getBoolean("moi");
            float k = Ui.snap(g, Ui.SMALL);
            List<String> l = Ui.wrap(font, c.getString("texte"), (int) ((w - 36) / k));
            int ch = 40 + l.size() * 9 + (agir ? 18 : 0);
            Ui.roundRect(g, x + 8, cy, w - 16, ch, 10, Ui.card());
            Ui.label(g, "§l" + c.getString("motif") + (c.getString("contre").isEmpty() ? "" : " · " + c.getString("contre")), x + 16, cy + 6, w - 32, Ui.fg());
            Ui.small(g, (c.getBoolean("moi") ? "Ta plainte" : c.getString("nom")) + " · " + Ui.when(c.getLong("ts")), x + 16, cy + 17, w - 32, Ui.sub());
            for (int j = 0; j < l.size(); j++) Ui.scaled(g, l.get(j), x + 16, cy + 27 + j * 9, Ui.SMALL, Ui.fg(), false);
            int by = cy + 29 + l.size() * 9;
            Ui.small(g, c.getString("statut") + (c.getString("agent").isEmpty() ? "" : " · " + c.getString("agent")), x + 16, by, w - 32, fini ? Ui.sub() : c.getString("statut").startsWith("Enq") ? Ui.GREEN : Ui.ORANGE);
            if (agir) {
                int bw = (w - 36) / 2;
                long id = c.getLong("id");
                button(g, "J'enquête", x + 14, by + 10, bw, 14, BLEU, () -> statut(id, false));
                button(g, "Classer", x + 22 + bw, by + 10, bw, 14, Ui.GRAY, () -> statut(id, true));
            }
            cy += ch + 6;
        }
        return cy;
    }

    private static void statut(long id, boolean classe) {
        CompoundTag t = ClientJustice.action("justice_statut", null);
        t.putLong("plainte", id);
        t.putBoolean("classe", classe);
        Net.toServer(t);
    }

    private int champ(GuiGraphics g, TextField f, int cy, int ch) {
        f.render(os, g, x + 8, cy, w - 16, ch, Ui.card());
        return cy + ch + 6;
    }

    private int nouvelle(GuiGraphics g, int cy) {
        listRow(g, cy, scroll, BLEU, "alert", "Motif", MOTIFS.get(motif), true, 0, () -> motif = (motif + 1) % MOTIFS.size());
        cy = champ(g, contre, cy + ROW + 6, 18);
        cy = champ(g, texte, cy, 90);
        boolean ok = texte.value.trim().length() >= 10;
        button(g, ok ? "Déposer la plainte" : "Explique en quelques mots", x + 8, cy, w - 16, 20, ok ? BLEU : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientJustice.action("justice_plainte", null);
            t.putString("motif", MOTIFS.get(motif));
            t.putString("contre", contre.value);
            t.putString("texte", texte.value);
            Net.toServer(t);
            texte.value = contre.value = "";
            va("plaintes");
        });
        return cy + 26;
    }

    private int fichier(GuiGraphics g, int cy) {
        cy = champ(g, cherche, cy, 18) + 2;
        String q = cherche.value.trim().toLowerCase(java.util.Locale.ROOT);
        int n = 0;
        if (q.replaceAll("[^a-z0-9]", "").matches("[a-z]{2}\\d{3}[a-z]{2}")) {
            actionRow(g, cy, scroll, "car", "Contrôler " + q.toUpperCase(java.util.Locale.ROOT), Ui.BLUE, () -> {
                CompoundTag t = ClientJustice.action("justice_plaque", null);
                t.putString("plaque", q);
                Net.toServer(t);
            });
            cy += ROW;
            n++;
        }
        for (Tag x : ClientJustice.gens) {
            CompoundTag c = (CompoundTag) x;
            if (!c.getString("nom").toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            UUID u = c.getUUID("id");
            listRow(g, cy, scroll, c.getBoolean("la") ? Ui.GREEN : Ui.GRAY, "person", c.getString("nom"), c.getInt("n") == 0 ? "vierge" : String.valueOf(c.getInt("n")), true, 0, () -> {
                qui = u;
                ClientJustice.dossier = null;
                ClientJustice.envoie("justice_casier", u);
                va("dossier");
            });
            cy += ROW;
            n++;
        }
        return cy + (n == 0 ? hint(g, "Personne à ce nom.", cy + 4) + 8 : 6);
    }

    private int dossier(GuiGraphics g, int cy) {
        CompoundTag d = ClientJustice.dossier;
        if (d == null || !d.getUUID("id").equals(qui)) {
            loading(g, "Ouverture du dossier", cy + 40, Ui.sub());
            return cy + 60;
        }
        Ui.fit(g, d.getString("nom"), x + w / 2f, cy + 4, w - 16, 1.2f, Ui.fg(), true);
        cy += 20;
        listRow(g, cy, scroll, 0, null, "Permis", d.getString("permis"), false, 0, null);
        cy += ROW;
        for (Tag t : d.getList("vehicules", Tag.TAG_COMPOUND)) {
            CompoundTag v = (CompoundTag) t;
            String non = (v.getInt("assurance") < 0 ? "pas assuré" : "") + (v.getInt("assurance") < 0 && v.getInt("controle") < 0 ? ", " : "") + (v.getInt("controle") < 0 ? "sans contrôle" : "");
            listRow(g, cy, scroll, 0, null, v.getString("plaque"), non.isEmpty() ? "en règle" : non, false, 0, null);
            cy += ROW;
        }
        cy += 8;
        var l = d.getList("casier", Tag.TAG_COMPOUND);
        sectionTitle(g, l.isEmpty() ? "Casier vierge" : "Casier", cy);
        cy += 12;
        for (int i = l.size() - 1; i >= 0; i--) {
            CompoundTag e = l.getCompound(i);
            Ui.roundRect(g, x + 8, cy, w - 16, 36, 8, Ui.card());
            Ui.label(g, e.getString("motif"), x + 16, cy + 5, w - 32, Ui.fg());
            Ui.small(g, e.getString("peine"), x + 16, cy + 16, w - 32, Ui.ORANGE);
            Ui.small(g, Ui.when(e.getLong("ts")) + " · " + e.getString("agent"), x + 16, cy + 25, w - 32, Ui.sub());
            cy += 40;
        }
        cy += 6;
        sectionTitle(g, "Nouvelle inscription", cy);
        cy = champ(g, raison, cy + 12, 18);
        cy = champ(g, amende, cy, 18);
        long a = Bail.centimes(amende.value);
        boolean ok = a >= 0 && a <= 500_000 && raison.value.trim().length() >= 3;
        button(g, a < 0 ? "Montant illisible" : a > 500_000 ? "5 000 € au plus" : ok ? a > 0 ? "Verbaliser" : "Rappel à la loi" : "Écris le motif", x + 8, cy, w - 16, 20, ok ? BLEU : Ui.GRAY, () -> {
            if (!ok) return;
            CompoundTag t = ClientJustice.action("justice_inscrit", qui);
            t.putString("motif", raison.value);
            t.putLong("amende", a);
            Net.toServer(t);
            raison.value = amende.value = "";
        });
        return cy + 26;
    }

    /** Écrans de surveillance reliés à la police : ils s'ouvrent comme si on était devant. */
    private int cameras(GuiGraphics g, int cy) {
        if (ClientJustice.ecrans.isEmpty()) {
            empty(g, "camera", "Aucun écran relié", "Clique sur un moniteur, puis « Relié à la police ».", cy + 40);
            return cy + 80;
        }
        for (Tag x : ClientJustice.ecrans) {
            CompoundTag c = (CompoundTag) x;
            int n = c.getInt("n");
            long id = c.getLong("id");
            listRow(g, cy, scroll, BLEU, "camera", c.getString("nom"), n + (n > 1 ? " caméras" : " caméra"), true, 0, () -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                mc.setScreen(com.cinematv.client.gui.MonitorScreen.police(id, mc.screen));
            });
            cy += ROW;
        }
        return cy + 6;
    }

    private int cellules(GuiGraphics g, int cy) {
        for (Tag x : ClientJustice.cellules) {
            CompoundTag c = (CompoundTag) x;
            long id = c.getLong("id");
            listRow(g, cy, scroll, Ui.GRAY, "lock", c.getInt("x") + ", " + c.getInt("y") + ", " + c.getInt("z"), "Retirer", false, 0, () -> cellule(id));
            cy += ROW;
        }
        cy += 8;
        button(g, "Cellule là où je suis", x + 8, cy, w - 16, 20, BLEU, () -> cellule(0));
        return cy + 26 + hint(g, "Place-toi au milieu de la cellule. Le détenu ne peut pas s'en éloigner de plus de 5 blocs.", cy + 26) + 6;
    }

    private static void cellule(long id) {
        CompoundTag t = ClientJustice.action("justice_cellule", null);
        t.putLong("cellule", id);
        Net.toServer(t);
    }
}
