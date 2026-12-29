package com.minephone.client.gui.apps;

import com.minephone.client.ClientEco;
import com.minephone.client.ClientJobs;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** MineTravail sur le téléphone : mon poste, offres d'emploi, candidature, suivi. Compte MineConnect (app Mail). */
public class MineTravailApp extends App {
    private static final int INK = 0xFF14213D, TEAL = 0xFF0FA3A3, ORANGE = 0xFFFF7A1A, OK = 0xFF2E9E5B, NO = 0xFFD64545;
    private long view;
    private boolean appsPage;
    private int scroll;
    private final TextField motiv = new TextField("Ta motivation…");

    @Override
    public void open(String arg) {
        ClientEco.request();
        ClientJobs.request();
        motiv.maxLen = 400;
    }

    @Override
    public boolean back() {
        if (view != 0 || appsPage) {
            view = 0;
            appsPage = false;
            scroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean lightHome() {
        return Ui.dark();
    }

    @Override
    public boolean lightStatus() {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF0E1424 : 0xFFF4F7FB);
        g.fillGradient(x, y, x + w, y + TOP + 34, INK, 0xFF1D3557);
        g.fill(x, y + TOP + 32, x + w / 3, y + TOP + 34, TEAL);
        g.fill(x + w / 3, y + TOP + 32, x + 2 * w / 3, y + TOP + 34, ORANGE);
        g.fill(x + 2 * w / 3, y + TOP + 32, x + w, y + TOP + 34, 0xFFFFC300);
        Ui.scaled(g, "§lMine§6§lTravail", x + 10, y + TOP + 6, 1.3f, 0xFFFFFFFF, false);
        Ui.fit(g, "Les métiers de la ville", x + 10, y + TOP + 20, w - 18, Ui.SMALL, 0xFFB8C4D9, false);
        int top = y + TOP + 34;
        if (!ClientJobs.loaded || !ClientEco.loaded) {
            loading(g, "Chargement des offres…", y + h / 2, Ui.sub());
            return;
        }
        if (!ClientEco.logged()) {
            int cy = top + 20;
            for (String l : Ui.wrap(font, "Connecte-toi à ton compte MineConnect (le même que l'ANTS) dans l'app Mail pour utiliser MineTravail.", w - 20)) {
                Ui.centered(g, l, x + w / 2, cy, Ui.fg());
                cy += 10;
            }
            button(g, "Ouvrir Mail", x + 20, cy + 10, w - 40, 20, TEAL, () -> os.launch("mail", ""));
            return;
        }
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top + 8 - scroll;
        cy = view != 0 ? offer(g, cy) : appsPage ? myApps(g, cy) : home(g, cy);
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
    }

    private int card(int cy, int ch) {
        Ui.roundRect(g0, x + 8, cy, w - 16, ch, 8, Ui.dark() ? 0xFF1B2236 : 0xFFFFFFFF);
        return cy;
    }

    private GuiGraphics g0;

    private int home(GuiGraphics g, int cy) {
        g0 = g;
        if (ClientJobs.myJob.contains("job")) {
            CompoundTag o = ClientJobs.offer(ClientJobs.myJob.getLong("job"));
            card(cy, 40);
            g.fill(x + 8, cy + 4, x + 11, cy + 36, TEAL);
            Ui.fit(g, "MON POSTE", x + 16, cy + 6, w - 24, Ui.SMALL, TEAL, false);
            Ui.text(g, "§l" + (o == null ? "Métier" : o.getString("name")), x + 16, cy + 15, Ui.fg());
            if (o != null) Ui.fit(g, ClientEco.money(o.getLong("salary")) + " / jour travaillé", x + 16, cy + 27, w - 24, Ui.SMALL, Ui.sub(), false);
            cy += 46;
        }
        CompoundTag c = ClientJobs.tournee;
        if (c.getBoolean("eboueur")) {
            boolean route = c.contains("total");
            card(cy, 50);
            Ui.fit(g, "COLLECTE DES DÉCHETS", x + 16, cy + 6, w - 32, Ui.SMALL, TEAL, false);
            int reste = c.getInt("reste");
            Ui.fit(g, route ? c.getInt("fait") + " / " + c.getInt("total") + " poubelles · " + ClientEco.money(c.getLong("gain")) + " à la fin"
                    : reste > 0 ? "Encore " + reste + (reste > 1 ? " tournées" : " tournée") + " aujourd'hui" : "Tournées du jour terminées", x + 16, cy + 15, w - 32, Ui.SMALL, Ui.fg(), false);
            int bw = (w - 38) / 2;
            if (!route) button(g, "Commencer une tournée", x + 14, cy + 28, w - 28, 16, reste > 0 ? TEAL : Ui.GRAY, () -> ClientJobs.send("dechets_part", new CompoundTag()));
            else {
                button(g, "Itinéraire", x + 14, cy + 28, bw, 16, TEAL, () -> com.minephone.client.Gps.start(c.getInt("x"), c.getInt("y"), c.getInt("z"), c.getString("nom")));
                button(g, "Abandonner", x + 24 + bw, cy + 28, bw, 16, NO, () -> ClientJobs.send("dechets_stop", new CompoundTag()));
            }
            cy += 56;
        }
        long n = ClientJobs.myApps.size();
        if (n > 0) {
            button(g, "Mes candidatures (" + n + ")", x + 8, cy, w - 16, 16, INK, () -> {
                appsPage = true;
                scroll = 0;
            });
            cy += 22;
        }
        Ui.text(g, "§lOffres d'emploi", x + 10, cy, Ui.fg());
        cy += 13;
        if (ClientJobs.published().isEmpty()) {
            empty(g, "briefcase", "Aucune offre", "Les entreprises de la ville publient leurs offres ici", cy + 50);
            cy += 90;
        }
        for (CompoundTag o : ClientJobs.published()) {
            card(cy, 34);
            Ui.pill(g, "§l" + o.getString("name").substring(0, 1).toUpperCase(), x + 14, cy + 6, 22, 22, TEAL, 0xFFFFFFFF);
            String sal = ClientEco.money(o.getLong("salary"));
            sal = "§l" + sal + "/j";
            Ui.label(g, "§l" + o.getString("name"), x + 42, cy + 9, w - 56, Ui.fg());
            Ui.small(g, ClientJobs.where(o), x + 42, cy + 20, (int) (w - 62 - font.width(sal) * Ui.snap(g, Ui.SMALL)), Ui.sub());
            Ui.smallRight(g, sal, x + w - 14, cy + 20, ORANGE);
            long id = o.getLong("id");
            os.hit(x + 8, cy, w - 16, 34, () -> {
                view = id;
                scroll = 0;
            });
            cy += 40;
        }
        return cy;
    }

    private int offer(GuiGraphics g, int cy) {
        CompoundTag o = ClientJobs.offer(view);
        Icons.draw(g, "left", x + 12, cy + 3, 10, TEAL);
        Ui.fit(g, "Offres", x + 19, cy, 60, 1f, TEAL, false);
        os.hit(x, cy - 3, 60, 14, this::back);
        cy += 16;
        if (o == null) return cy;
        Ui.fit(g, "§l" + o.getString("name"), x + 10, cy, w - 20, 1.3f, Ui.fg(), false);
        cy += 16;
        Ui.small(g, "§6" + ClientEco.money(o.getLong("salary")) + " par jour", x + 10, cy, w - 20, Ui.sub());
        cy += 10;
        Ui.label(g, ClientJobs.where(o), x + 10, cy, w - 20, Ui.sub());
        cy += 12;
        for (String l : Ui.wrap(font, o.getString("desc"), (int) ((w - 20) / Ui.snap(g, Ui.SMALL)))) {
            Ui.fit(g, l, x + 10, cy, w - 18, Ui.SMALL, Ui.fg(), false);
            cy += 9;
        }
        cy += 8;
        boolean employed = ClientJobs.myJob.getLong("job") == o.getLong("id");
        boolean waiting = ClientJobs.myApps.stream().anyMatch(a -> a.getLong("job") == o.getLong("id") && a.getString("status").equals("wait"));
        if (employed || waiting) {
            Icons.draw(g, employed ? "check" : "hourglass", x + 15, cy + 3, 11, employed ? OK : 0xFFB36B00);
            Ui.fit(g, employed ? "Tu occupes ce poste" : "Candidature envoyée", x + 24, cy, w - 34, 1f, employed ? OK : 0xFFB36B00, false);
        }
        else {
            motiv.render(os, g, x + 8, cy, w - 16, 16, Ui.dark() ? 0xFF1B2236 : 0xFFFFFFFF);
            cy += 22;
            button(g, "Postuler", x + 8, cy, w - 16, 20, ORANGE, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("job", o.getLong("id"));
                t.putString("text", motiv.value);
                ClientJobs.send("job_apply", t);
                motiv.value = "";
                os.focused = null;
            });
            cy += 20;
        }
        if (employed) {
            cy += 14;
            button(g, "Démissionner", x + 8, cy, w - 16, 18, NO, () -> ClientJobs.send("job_quit", new CompoundTag()));
            cy += 18;
        }
        return cy + 10;
    }

    private int myApps(GuiGraphics g, int cy) {
        g0 = g;
        Icons.draw(g, "left", x + 12, cy + 3, 10, TEAL);
        Ui.fit(g, "Offres", x + 19, cy, 60, 1f, TEAL, false);
        os.hit(x, cy - 3, 60, 14, this::back);
        cy += 16;
        for (int i = ClientJobs.myApps.size() - 1; i >= 0; i--) {
            CompoundTag ap = ClientJobs.myApps.get(i);
            CompoundTag o = ClientJobs.offer(ap.getLong("job"));
            String st = ap.getString("status");
            card(cy, 28);
            Ui.label(g, o == null ? "Offre retirée" : o.getString("name"), x + 14, cy + 7, w - 78, Ui.fg());
            Ui.fit(g, Ui.dateNum(ap.getLong("ts")), x + 14, cy + 17, w - 22, Ui.SMALL, Ui.sub(), false);
            String s = ClientJobs.status(st);
            Ui.smallRight(g, "§l" + s, x + w - 14, cy + 11, st.equals("ok") ? OK : st.equals("no") ? NO : 0xFFB36B00);
            cy += 32;
        }
        return cy;
    }
}
