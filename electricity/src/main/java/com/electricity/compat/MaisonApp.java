package com.electricity.compat;

import com.electricity.block.LampBlockEntity;
import com.electricity.client.ElectricityClient;
import com.electricity.client.LampScreen;
import com.electricity.client.Paint;
import com.electricity.item.Bulb;
import com.electricity.maison.Programme;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Appli « Maison connectée » : lampes, volets et prises de la box, rangés en groupes (chambre, salon…), avec couleurs, scènes et programmations. */
public final class MaisonApp extends App {
    private static final String LOOSE = "Sans groupe";
    /** Tous les appareils de la box, ceux qui peuvent la rejoindre, ses groupes et ses programmations. */
    static final List<CompoundTag> LAMPS = new ArrayList<>(), GROUPES = new ArrayList<>(), PROGRAMMES = new ArrayList<>();
    private static final List<CompoundTag> FOUND = new ArrayList<>();
    private static final String[] IDEES = {"Salon", "Chambre", "Cuisine", "Salle de bain", "Bureau", "Entrée", "Garage", "Jardin"};
    /** Lumi attend l'état de la maison. */
    private static java.util.function.Consumer<String> attente;
    private static String error = "";
    private static boolean loaded, scanned;
    /** Le temps d'un réglage, l'état du serveur ne remplace pas celui du doigt. */
    private static long touched;

    /** Scène : intensité et couleurs réparties entre les lampes (température si la valeur est sous 10 000). */
    private record Scene(String name, int bri, int... colors) {}

    private static final Scene[] SCENES = {
            new Scene("Coucher de soleil", 75, 0xFF6A2B, 0xFF3D5A, 0xFFB03A, 0xE0457B), new Scene("Océan", 65, 0x1E90FF, 0x18D8D0, 0x3A5BFF, 0x7FE7FF),
            new Scene("Aurore boréale", 60, 0x2BFF9A, 0x3AC8FF, 0x9B5CFF, 0x5CFFD0), new Scene("Forêt", 60, 0x4CC94F, 0xB7E04A, 0x2FA36B, 0xFFD27A),
            new Scene("Néon", 90, 0xFF2BD6, 0x2B6BFF, 0x9B2BFF, 0x00E5FF), new Scene("Bougies", 30, 2000, 2150),
            new Scene("Détente", 55, 2300), new Scene("Lecture", 100, 2900), new Scene("Travail", 100, 4600), new Scene("Plein jour", 100, 6500), new Scene("Veilleuse", 4, 2000), new Scene("Romance", 40, 0xFF2E63, 0xFF7A59, 0xC02BFF)};

    private String tab = "home", room, detail;
    private boolean colorTab;
    private int scroll, ticks;
    private final TextField name = new TextField("Nom de l'appareil"), roomName = new TextField("Groupe (Salon, Chambre…)");
    private CompoundTag wait;
    private long sent;

    MaisonApp() {
        name.maxLen = roomName.maxLen = 24;
        groupe.maxLen = 24;
        name.onEnter = s -> rename();
        roomName.onEnter = s -> rename();
    }

    // ---------------------------------------------------------------- échanges

    static long box() { return ClientPhone.settings().getLong("wifiBox"); }

    static void send(String op, CompoundTag t) {
        t.putString("op", op);
        t.putLong("box", box());
        ElectricityClient.send("hue", t);
    }

    static void receive(CompoundTag t) {
        error = t.getString("err");
        loaded = true;
        if (t.contains("found")) {
            fill(FOUND, t.getList("found", Tag.TAG_COMPOUND));
            scanned = true;
        }
        if (error.isEmpty() && System.currentTimeMillis() - touched > 700) fill(LAMPS, t.getList("lamps", Tag.TAG_COMPOUND));
        if (error.isEmpty()) {
            fill(GROUPES, t.getList("groupes", Tag.TAG_COMPOUND));
            fill(PROGRAMMES, t.getList("programmes", Tag.TAG_COMPOUND));
        }
        var a = attente;
        attente = null;
        if (a != null) a.accept(error);
    }

    /** Demande l'état de la maison, puis rappelle avec l'erreur (« » si tout va bien). */
    static void demande(java.util.function.Consumer<String> suite) {
        attente = suite;
        send("list", new CompoundTag());
    }

    static List<CompoundTag> genre(java.util.Collection<CompoundTag> l, String genre) { return l.stream().filter(x -> x.getString("genre").equals(genre)).toList(); }

    private static List<CompoundTag> lampes(java.util.Collection<CompoundTag> l) { return genre(l, "lamp"); }

    private static void fill(List<CompoundTag> to, ListTag from) {
        to.clear();
        for (Tag x : from) to.add((CompoundTag) x);
    }

    /** Applique des réglages à des lampes : tout de suite à l'écran, puis au serveur. */
    static void set(List<CompoundTag> lamps, CompoundTag change) {
        if (lamps.isEmpty()) return;
        touched = System.currentTimeMillis();
        ListTag l = new ListTag();
        for (CompoundTag x : lamps) {
            x.merge(change);
            if (change.contains("rgb")) x.putBoolean("colored", true);
            if (change.contains("k")) x.putBoolean("colored", false);
            CompoundTag c = change.copy();
            c.putLong("p", x.getLong("p"));
            l.add(c);
        }
        CompoundTag t = new CompoundTag();
        t.put("list", l);
        send("set", t);
    }

    static CompoundTag flag(String k, boolean v) {
        CompoundTag t = new CompoundTag();
        t.putBoolean(k, v);
        return t;
    }

    static CompoundTag number(String k, int v) {
        CompoundTag t = new CompoundTag();
        t.putInt(k, v);
        return t;
    }

    /** Curseur ou roue : l'écran suit le doigt, le serveur reçoit au plus huit valeurs par seconde, puis la dernière au relâchement. */
    private void drag(List<CompoundTag> lamps, CompoundTag change) {
        for (CompoundTag x : lamps) {
            x.merge(change);
            if (change.contains("rgb")) x.putBoolean("colored", true);
            if (change.contains("k")) x.putBoolean("colored", false);
        }
        touched = System.currentTimeMillis();
        wait = change;
        waiting = lamps;
        if (touched - sent > 125) flush();
    }

    private List<CompoundTag> waiting = List.of();

    private void flush() {
        if (wait == null) return;
        sent = System.currentTimeMillis();
        set(waiting, wait);
        wait = null;
    }

    @Override public void release(double mx, double my) { flush(); }

    @Override
    public void open(String arg) {
        loaded = scanned = false;
        FOUND.clear();
        if (Cinema.LOADED) Venue.open();
        if (ClientPhone.wifiConnected()) send("list", new CompoundTag());
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0 && ClientPhone.wifiConnected()) send(tab.equals("add") ? "scan" : "list", new CompoundTag());
    }

    // ---------------------------------------------------------------- pièces

    static String roomOf(CompoundTag l) { return l.getString("room").isEmpty() ? LOOSE : l.getString("room"); }

    private static TreeMap<String, List<CompoundTag>> rooms() {
        TreeMap<String, List<CompoundTag>> m = new TreeMap<>((a, b) -> a.equals(b) ? 0 : a.equals(LOOSE) ? 1 : b.equals(LOOSE) ? -1 : a.compareToIgnoreCase(b));
        for (CompoundTag c : GROUPES) m.put(c.getString("n"), new ArrayList<>());
        for (CompoundTag l : LAMPS) m.computeIfAbsent(roomOf(l), k -> new ArrayList<>()).add(l);
        return m;
    }

    static String title(CompoundTag l) {
        if (!l.getString("name").isEmpty()) return l.getString("name");
        return switch (l.getString("genre")) {
            case "shutter" -> l.getInt("n") > 1 ? "Volets" : "Volet";
            case "outlet" -> "Prise";
            default -> I18n.get("block.electricity." + l.getString("style"));
        };
    }

    static boolean lit(CompoundTag l) { return l.getString("genre").equals("lamp") && l.getBoolean("on") && l.getBoolean("live"); }

    private static int color(CompoundTag l) { return l.getBoolean("colored") ? l.getInt("rgb") : Bulb.white(l.getInt("k")); }

    private static String count(int on, int all) { return on == 0 ? (all == 1 ? "1 lampe éteinte" : all + " lampes éteintes") : on == 1 ? "1 lampe allumée" : on + " lampes allumées"; }

    // ---------------------------------------------------------------- pages

    @Override public boolean lightStatus() { return true; }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 16));
        return true;
    }

    @Override
    public boolean back() {
        os.focused = null;
        if (detail != null) {
            rename();
            detail = null;
        } else if (edite != null) edite = null;
        else if (choix) choix = false;
        else if (nouveau) nouveau = false;
        else if (room != null) room = null;
        else if (!tab.equals("home")) tab = "home";
        else return false;
        scroll = 0;
        return true;
    }

    @Override public void close() { flush(); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Ui.round(g, x, y, w, h, 0, 0xFF15171F, 0xFF0B0C11);
        if (!ClientPhone.wifiConnected()) {
            notice(g, "wifi", "Pas de Wi-Fi", "Connecte le téléphone à ta box dans Réglages, puis reviens ici.");
            return;
        }
        if (!error.isEmpty()) {
            notice(g, "wifi", "Box injoignable", error.equals("auth") ? "La box ne reconnaît plus ce téléphone : reconnecte-le au Wi-Fi dans Réglages." : "Rapproche-toi de la box.");
            return;
        }
        if (!loaded) {
            loading(g, "Connexion à la maison…", y + h / 2, 0xFFFFFFFF);
            return;
        }
        CompoundTag l = detail == null ? null : LAMPS.stream().filter(t -> detail.equals(String.valueOf(t.getLong("p")))).findFirst().orElse(null);
        if (l != null && l.getString("genre").equals("lamp")) lamp(g, l);
        else if (l != null) appareil(g, l);
        else if (edite != null) programme(g);
        else if (room != null && choix) choisir(g);
        else if (room != null && rooms().containsKey(room)) room(g, room, rooms().get(room));
        else {
            detail = room = null;
            switch (tab) {
                case "scenes" -> scenes(g);
                case "add" -> add(g);
                case "prog" -> programmes(g);
                case "venue" -> venues(g);
                default -> home(g);
            }
            tabs(g);
        }
    }

    private void notice(GuiGraphics g, String icon, String title, String text) {
        Icons.draw(g, icon, x + w / 2F, y + h / 2F - 26, 30, 0xFF6B7280);
        Ui.fit(g, title, x + w / 2F, y + h / 2F - 4, w - 20, 1.1F, 0xFFFFFFFF, true);
        int ly = y + h / 2 + 12;
        for (String s : Ui.wrap(font, text, (int) ((w - 30) / Ui.SMALL))) {
            Ui.scaled(g, s, x + w / 2F, ly, Ui.SMALL, 0xFF9CA3AF, true);
            ly += 9;
        }
    }

    private void tabs(GuiGraphics g) {
        int ty = y + h - TABS;
        g.fill(x, ty, x + w, y + h, 0xF212141B);
        // « Salles » n'apparaît que près d'un cinéma ou d'une boîte de nuit dont on est l'un des gérants.
        List<String[]> l = new ArrayList<>(List.of(new String[][]{{"home", "home", "Maison"}, {"prog", "clock", "Horaires"}, {"scenes", "moon", "Scènes"}, {"add", "plus", "Ajouter"}}));
        if (venue()) l.add(3, new String[]{"venue", "video", "Salles"});
        else if (tab.equals("venue")) tab = "home";
        String[][] t = l.toArray(String[][]::new);
        int k = t.length;
        for (int i = 0; i < k; i++) {
            int x0 = x + w * i / k, c = tab.equals(t[i][0]) ? 0xFFFFB454 : 0xFF7B8290;
            String id = t[i][0];
            Icons.draw(g, t[i][1], x0 + w / 2F / k, ty + 10, 13, c);
            Ui.fit(g, t[i][2], x0 + w / 2F / k, ty + 19, w / k - 2, 0.7F, c, true);
            os.hit(x0, ty, w / k, TABS - 10, () -> {
                tab = id;
                scroll = 0;
                if (id.equals("add")) {
                    scanned = false;
                    send("scan", new CompoundTag());
                }
            });
        }
    }

    private void header(GuiGraphics g, String title, String back, Runnable onBack) {
        if (back != null) {
            Icons.draw(g, "left", x + 9, y + TOP + 10, 11, 0xFFFFB454);
            Ui.fit(g, back, x + 15, y + TOP + 6, w - 60, 0.9F, 0xFFFFB454, false);
            os.hit(x, y + TOP, w / 2, 20, onBack);
        }
        Ui.fit(g, title, x + 9, y + TOP + (back == null ? 8 : 23), w - 50, 1.6F, 0xFFFFFFFF, false);
    }

    private int area(GuiGraphics g, int top, int bottom, int content) {
        scroll = Math.max(0, Math.min(scroll, content - (bottom - top)));
        os.pushClip(g, x, top, x + w, bottom);
        return top - scroll;
    }

    /** Groupe en cours de création, choix de ses appareils, programmation en cours de réglage. */
    private boolean nouveau, choix;
    private CompoundTag edite;
    private final TextField groupe = new TextField("Nom du groupe");

    private void home(GuiGraphics g) {
        header(g, "Maison", null, null);
        if (LAMPS.isEmpty() && GROUPES.isEmpty() && !nouveau) {
            notice(g, "home", "Aucun appareil", "Pose une ampoule LED, une prise connectée ou un bouton de volet connecté (relié à un volet), avec du courant, puis touche Ajouter.");
            return;
        }
        List<CompoundTag> lampes = lampes(LAMPS);
        boolean any = lampes.stream().anyMatch(MaisonApp::lit);
        if (!lampes.isEmpty()) toggle(g, x + w - 31, y + TOP + 10, any, () -> set(lampes, flag("on", !any)));
        var rooms = rooms();
        int idees = nouveau ? 62 : 0, top = y + TOP + 30, bottom = y + h - TABS, ry = area(g, top, bottom, rooms.size() * 62 + 26 + idees);
        for (var e : rooms.entrySet()) {
            card(g, ry, 56, e.getKey(), e.getValue(), () -> {
                room = e.getKey();
                groupe.value = room;
                scroll = 0;
            });
            ry += 62;
        }
        if (!nouveau) button(g, "+ Nouveau groupe", x + 7, ry, w - 14, 18, 0xFF2A2F3B, () -> {
            nouveau = true;
            groupe.value = "";
            scroll = 1000;
        });
        else {
            groupe.render(os, g, x + 9, ry, w - 58, 17, 0xFF242833);
            button(g, "Créer", x + w - 45, ry, 36, 17, 0xFFE8912D, () -> cree(groupe.value));
            int cx = x + 9, cy = ry + 23;
            for (String n : IDEES) {
                if (rooms.containsKey(n)) continue;
                int cw = (int) (font.width(n) * 0.75F) + 12;
                if (cx + cw > x + w - 9) {
                    cx = x + 9;
                    cy += 16;
                }
                Ui.roundRect(g, cx, cy, cw, 13, 6, 0xFF2A2F3B);
                Ui.fit(g, n, cx + cw / 2F, cy + 3.4F, cw - 4, 0.75F, 0xFFD1D5DB, true);
                os.hit(cx, cy, cw, 13, () -> cree(n));
                cx += cw + 4;
            }
        }
        os.popClip(g);
    }

    /** Crée le groupe, puis propose tout de suite ses appareils. */
    private void cree(String n) {
        n = n.strip();
        if (n.isEmpty()) return;
        os.focused = null;
        CompoundTag t = new CompoundTag(), local = new CompoundTag();
        t.putString("n", n);
        local.putString("n", n);
        if (!rooms().containsKey(n)) GROUPES.add(local);
        send("groupe", t);
        nouveau = false;
        room = n;
        groupe.value = n;
        choix = true;
        scroll = 0;
    }

    private static String pluriel(int n, String mot) { return n + " " + mot + (n > 1 ? "s" : ""); }

    /** Carte aux couleurs des lampes allumées : nom, état, interrupteur et intensité. */
    private void card(GuiGraphics g, int cy, int ch, String name, List<CompoundTag> tous, Runnable open) {
        List<CompoundTag> lamps = lampes(tous), on = lamps.stream().filter(MaisonApp::lit).toList(), volets = genre(tous, "shutter"), prises = genre(tous, "outlet");
        int x0 = x + 7, cw = w - 14;
        paint(g, x0, cy, cw, ch, on);
        os.hit(x0, cy, cw, ch, open);
        Ui.fit(g, name, x0 + 9, cy + 9, cw - 48, 1.05F, 0xFFFFFFFF, false);
        List<String> etat = new ArrayList<>();
        if (!lamps.isEmpty()) etat.add(lamps.stream().noneMatch(l -> l.getBoolean("live")) ? "Lampes sans courant" : count(on.size(), lamps.size()));
        if (!volets.isEmpty()) etat.add(pluriel(volets.size(), "volet") + (volets.stream().allMatch(v -> v.getInt("goal") == 0) ? " fermé" + (volets.size() > 1 ? "s" : "") : ""));
        if (!prises.isEmpty()) etat.add(pluriel(prises.size(), "prise"));
        Ui.fit(g, etat.isEmpty() ? "Aucun appareil : touche pour en choisir" : String.join(" · ", etat), x0 + 9, cy + 21, cw - (lamps.isEmpty() ? 18 : 48), 0.72F, 0xD0FFFFFF, false);
        if (!lamps.isEmpty()) toggle(g, x0 + cw - 30, cy + 9, !on.isEmpty(), () -> set(lamps, flag("on", on.isEmpty())));
        if (!on.isEmpty()) {
            int bri = (int) Math.round(on.stream().mapToInt(l -> l.getInt("bri")).average().orElse(100));
            bar(g, x0 + 9, cy + ch - 15, cw - 18, bri, v -> drag(new ArrayList<>(on), number("bri", Math.max(1, v))));
        } else if (!volets.isEmpty()) commandes(g, x0 + 9, cy + ch - 21, cw - 18, volets);
    }

    /** Monter, arrêter, descendre. */
    private void commandes(GuiGraphics g, int bx, int by, int bw, List<CompoundTag> volets) {
        String[] noms = {"Ouvrir", "Stop", "Fermer"};
        for (int i = 0; i < 3; i++) {
            int k = i, w3 = (bw - 6) / 3, px = bx + i * (w3 + 3);
            Ui.roundRect(g, px, by, w3, 14, 6, 0xFF343A48);
            Ui.fit(g, noms[i], px + w3 / 2F, by + 4, w3 - 4, 0.75F, 0xFFE5E7EB, true);
            os.hit(px, by, w3, 14, () -> {
                if (k == 1) set(volets, flag("stop", true));
                else ouvre(volets, k == 0 ? 100 : 0);
            });
        }
    }

    static void ouvre(List<CompoundTag> volets, int v) {
        CompoundTag t = number("open", v);
        volets.forEach(x -> {
            x.putInt("goal", v);
            x.remove("stop");
        });
        set(volets, t);
    }

    /** Fenêtre dessinée, volet à sa hauteur du moment. */
    private static void fenetre(GuiGraphics g, int px, int py, int s, int open) {
        Ui.roundRect(g, px, py, s, s, 3, 0xFFE5E7EB);
        g.fill(px + 2, py + 4, px + s - 2, py + s - 2, 0xFF6FB3E8);
        int bas = py + 4 + (s - 6) * (100 - open) / 100;
        g.fill(px + 2, py + 4, px + s - 2, bas, 0xFFC9CDD4);
        for (int k = py + 6; k < bas; k += 3) g.fill(px + 2, k, px + s - 2, k + 1, 0xFF9CA3AF);
    }

    /** Fond dégradé d'après les lampes allumées ; sombre si tout est éteint. */
    private static void paint(GuiGraphics g, int x0, int y0, int w, int h, List<CompoundTag> on) {
        if (on.isEmpty()) {
            Ui.roundRect(g, x0, y0, w, h, 11, 0xFF242833);
            return;
        }
        int a = shade(color(on.get(0)), 0.74F), b = shade(color(on.get(on.size() - 1)), on.size() == 1 ? 0.52F : 0.74F);
        Ui.roundRectV(g, x0, y0, w, h, 11, 0xFF000000 | a, 0xFF000000 | b);
    }

    /** Assombrit une couleur : le texte blanc reste lisible, même sur un blanc de lampe. */
    private static int shade(int c, float k) {
        int r = c >> 16 & 255, v = c >> 8 & 255, b = c & 255;
        float l = (0.3F * r + 0.59F * v + 0.11F * b) / 255;
        k *= 1 - 0.32F * l;
        return (int) (r * k) << 16 | (int) (v * k) << 8 | (int) (b * k);
    }

    private void bar(GuiGraphics g, int bx, int by, int bw, int v, java.util.function.IntConsumer set) {
        Ui.round(g, bx, by, bw, 7, 3.5F, 0x46000000, 0x46000000);
        Ui.round(g, bx, by, Math.max(7, bw * v / 100F), 7, 3.5F, 0xFFFFFFFF, 0xFFFFFFFF);
        os.dragHit(bx - 3, by - 5, bw + 6, 17, (mx, my) -> set.accept((int) Math.max(1, Math.min(100, Math.round((mx - bx) * 100 / bw)))));
    }

    private void room(GuiGraphics g, String name, List<CompoundTag> tous) {
        header(g, name, "Maison", this::back);
        List<CompoundTag> lamps = lampes(tous);
        boolean any = lamps.stream().anyMatch(MaisonApp::lit), vrai = !name.equals(LOOSE);
        if (!lamps.isEmpty()) toggle(g, x + w - 31, y + TOP + 25, any, () -> set(lamps, flag("on", !any)));
        int top = y + TOP + 44, bottom = y + h - 12, x0 = x + 7, cw = w - 14, ry = area(g, top, bottom, tous.size() * 50 + (lamps.isEmpty() ? 0 : 152) + (vrai ? 72 : 8));
        for (CompoundTag l : lamps) {
            List<CompoundTag> one = new ArrayList<>(List.of(l));
            paint(g, x0, ry, cw, 45, lit(l) ? one : List.of());
            os.hit(x0, ry, cw, 45, () -> show(l));
            Ui.fit(g, title(l), x0 + 9, ry + 8, cw - 48, 1, 0xFFFFFFFF, false);
            String state = !l.getBoolean("live") ? "Pas de courant" : !l.getBoolean("on") ? "Éteinte" : l.contains("dim") ? "Cinéma " + l.getInt("dim") + " %" : l.getInt("bri") + " %" + (l.getBoolean("colored") ? "" : "   " + l.getInt("k") + " K");
            Ui.fit(g, state, x0 + 9, ry + 19, cw - 48, 0.72F, 0xD0FFFFFF, false);
            toggle(g, x0 + cw - 30, ry + 8, l.getBoolean("on"), () -> set(one, flag("on", !l.getBoolean("on"))));
            if (lit(l)) bar(g, x0 + 9, ry + 32, cw - 18, l.getInt("bri"), v -> drag(one, number("bri", v)));
            ry += 50;
        }
        for (CompoundTag v : genre(tous, "shutter")) {
            Ui.roundRect(g, x0, ry, cw, 45, 11, 0xFF242833);
            os.hit(x0, ry, cw, 45, () -> show(v));
            fenetre(g, x0 + 8, ry + 6, 17, v.getInt("open"));
            Ui.fit(g, title(v), x0 + 31, ry + 7, cw - 40, 1, 0xFFFFFFFF, false);
            Ui.fit(g, volet(v), x0 + 31, ry + 17, cw - 40, 0.72F, 0xFF9CA3AF, false);
            commandes(g, x0 + 8, ry + 27, cw - 16, new ArrayList<>(List.of(v)));
            ry += 50;
        }
        for (CompoundTag o : genre(tous, "outlet")) {
            Ui.roundRect(g, x0, ry, cw, 45, 11, 0xFF242833);
            os.hit(x0, ry, cw, 45, () -> show(o));
            Ui.fit(g, title(o), x0 + 9, ry + 13, cw - 48, 1, 0xFFFFFFFF, false);
            Ui.fit(g, prise(o), x0 + 9, ry + 25, cw - 48, 0.72F, 0xFF9CA3AF, false);
            toggle(g, x0 + cw - 30, ry + 16, o.getBoolean("on"), () -> set(new ArrayList<>(List.of(o)), flag("on", !o.getBoolean("on"))));
            ry += 50;
        }
        if (!lamps.isEmpty()) {
            Ui.fit(g, "SCÈNES", x + 14, ry + 5, w - 28, Ui.SMALL, 0xFF9CA3AF, false);
            int tw = (w - 20) / 2;
            for (int i = 0; i < 4; i++) tile(g, SCENES[i < 2 ? i : i + 4], x + 7 + i % 2 * (tw + 6), ry + 16 + i / 2 * 32, tw, 27, lamps);
            Ui.fit(g, "FONDU DU GROUPE", x + 14, ry + 86, w - 28, Ui.SMALL, 0xFF9CA3AF, false);
            fades(g, x + 9, ry + 97, w - 18, lamps);
            ry += 152;
        }
        if (vrai) {
            button(g, "Choisir les appareils", x0, ry, cw, 18, 0xFF2A2F3B, () -> {
                choix = true;
                scroll = 0;
            });
            groupe.render(os, g, x0, ry + 24, cw - 56, 17, 0xFF242833);
            button(g, "Renommer", x0 + cw - 52, ry + 24, 52, 17, 0xFF2A2F3B, () -> {
                String neuf = groupe.value.strip();
                os.focused = null;
                if (neuf.isEmpty() || neuf.equals(name)) return;
                CompoundTag t = new CompoundTag();
                t.putString("n", name);
                t.putString("vers", neuf);
                send("groupe_nom", t);
                for (CompoundTag c : GROUPES) if (c.getString("n").equals(name)) c.putString("n", neuf);
                for (CompoundTag c : LAMPS) if (c.getString("room").equals(name)) c.putString("room", neuf);
                room = neuf;
            });
            Ui.fit(g, "Supprimer le groupe", x + w / 2F, ry + 51, cw, 0.85F, 0xFFFF5A4D, true);
            os.hit(x0, ry + 47, cw, 14, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("n", name);
                send("groupe_fin", t);
                GROUPES.removeIf(c -> c.getString("n").equals(name));
                for (CompoundTag c : LAMPS) if (c.getString("room").equals(name)) c.putString("room", "");
                room = null;
            });
        }
        os.popClip(g);
    }

    private static String volet(CompoundTag v) {
        int o = v.getInt("open");
        return v.getInt("n") == 0 ? "Aucun volet relié au bouton" : !v.getBoolean("live") ? "Pas de courant" : o == 0 ? "Fermé" : o == 100 ? "Ouvert" : "Ouvert à " + o + " %";
    }

    private static String prise(CompoundTag o) { return !o.getBoolean("live") ? "Pas de courant" : !o.getBoolean("on") ? "Coupée" : o.getInt("n") == 0 ? "En marche, rien de branché" : "En marche · " + pluriel(o.getInt("n"), "appareil"); }

    /** Appareils du groupe : un toucher ajoute ou retire. */
    private void choisir(GuiGraphics g) {
        header(g, room, "Terminé", this::back);
        int top = y + TOP + 44, bottom = y + h - 12, ry = area(g, top, bottom, LAMPS.size() * 30 + 8);
        if (LAMPS.isEmpty()) Ui.fit(g, "Ajoute d'abord des appareils à la box.", x + w / 2F, ry + 20, w - 20, 0.85F, 0xFF9CA3AF, true);
        for (CompoundTag l : LAMPS) {
            boolean ici = l.getString("room").equals(room);
            Ui.roundRect(g, x + 7, ry, w - 14, 26, 9, ici ? 0xFF4A3A1E : 0xFF242833);
            Ui.fit(g, title(l), x + 15, ry + 5, w - 46, 0.92F, 0xFFFFFFFF, false);
            Ui.fit(g, ici ? "Dans ce groupe" : roomOf(l), x + 15, ry + 15, w - 46, 0.7F, ici ? 0xFFFFB454 : 0xFF9CA3AF, false);
            Ui.round(g, x + w - 27, ry + 7, 12, 12, 6, ici ? 0xFFFFB454 : 0xFF3A4150, ici ? 0xFFFFB454 : 0xFF3A4150);
            os.hit(x + 7, ry, w - 14, 26, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("room", ici ? "" : room);
                set(new ArrayList<>(List.of(l)), t);
            });
            ry += 30;
        }
        os.popClip(g);
    }

    /** Volet ou prise : état, commande, nom et groupe. */
    private void appareil(GuiGraphics g, CompoundTag l) {
        boolean volet = l.getString("genre").equals("shutter");
        List<CompoundTag> one = new ArrayList<>(List.of(l));
        header(g, title(l), room == null ? "Maison" : room, this::back);
        int top = y + TOP + 44, bottom = y + h - 12, ry = area(g, top, bottom, volet ? 200 : 130), x0 = x + 9, cw = w - 18;
        if (volet) {
            fenetre(g, x + w / 2 - 28, ry, 56, l.getInt("open"));
            Ui.fit(g, volet(l), x + w / 2F, ry + 62, cw, 0.9F, 0xFFFFFFFF, true);
            commandes(g, x0, ry + 76, cw, one);
            Ui.fit(g, "Ouverture", x0, ry + 98, cw / 2, 0.8F, 0xFF9CA3AF, false);
            Ui.fit(g, l.getInt("goal") + " %", x0 + cw - 24, ry + 98, 30, 0.8F, 0xFFFFFFFF, false);
            bar(g, x0, ry + 110, cw, l.getInt("goal"), v -> {
                int o = v <= 2 ? 0 : v;
                l.putInt("goal", o);
                l.remove("stop");
                drag(one, number("open", o));
            });
            ry += 128;
        } else {
            Ui.fit(g, prise(l), x0, ry + 3, cw - 40, 0.9F, 0xFFFFFFFF, false);
            toggle(g, x + w - 31, ry, l.getBoolean("on"), () -> set(one, flag("on", !l.getBoolean("on"))));
            ry += 24;
        }
        identite(g, x0, ry, cw, l);
        os.popClip(g);
    }

    // ---------------------------------------------------------------- programmations

    private static String heure(int m) { return m == Programme.LEVER ? "Lever du soleil" : m == Programme.COUCHER ? "Coucher du soleil" : String.format("%02d:%02d", m / 60, m % 60); }

    private static String action(CompoundTag p) {
        CompoundTag a = p.getCompound("a");
        String quoi = switch (p.getString("k")) {
            case "shutter" -> a.getInt("open") == 0 ? "Fermer les volets" : a.getInt("open") == 100 ? "Ouvrir les volets" : "Volets à " + a.getInt("open") + " %";
            case "outlet" -> a.getBoolean("on") ? "Prises en marche" : "Couper les prises";
            default -> !a.getBoolean("on") ? "Éteindre" : a.contains("bri") ? "Allumer à " + a.getInt("bri") + " %" : "Allumer";
        };
        return quoi + " · " + (p.getString("room").isEmpty() ? "toute la maison" : p.getString("room"));
    }

    private void programmes(GuiGraphics g) {
        header(g, "Horaires", null, null);
        button(g, "+ Ajouter", x + w - 58, y + TOP + 8, 50, 16, 0xFFE8912D, () -> {
            edite = new CompoundTag();
            edite.putInt("m", 22 * 60);
            edite.putString("k", "shutter");
            edite.putString("room", "");
            edite.putBoolean("en", true);
            edite.put("a", number("open", 0));
            scroll = 0;
        });
        if (PROGRAMMES.isEmpty()) {
            notice(g, "clock", "Aucun horaire", "Exemple : fermer les volets au coucher du soleil. Lumi sait aussi le faire : « ferme les volets de la chambre à 22 heures ».");
            return;
        }
        int top = y + TOP + 30, bottom = y + h - TABS, ry = area(g, top, bottom, PROGRAMMES.size() * 42 + 4);
        for (CompoundTag p : List.copyOf(PROGRAMMES)) {
            boolean en = p.getBoolean("en");
            Ui.roundRect(g, x + 7, ry, w - 14, 38, 10, 0xFF242833);
            Ui.fit(g, heure(p.getInt("m")), x + 15, ry + 7, w - 54, p.getInt("m") < 0 ? 1 : 1.3F, en ? 0xFFFFFFFF : 0xFF6B7280, false);
            Ui.fit(g, action(p) + (p.getBoolean("once") ? " · une fois" : ""), x + 15, ry + 24, w - 30, 0.72F, en ? 0xFFD1D5DB : 0xFF6B7280, false);
            os.hit(x + 7, ry, w - 14, 38, () -> {
                edite = p.copy();
                scroll = 0;
            });
            toggle(g, x + w - 37, ry + 6, en, () -> {
                p.putBoolean("en", !en);
                envoie(p);
            });
            ry += 42;
        }
        os.popClip(g);
    }

    static void envoie(CompoundTag p) {
        CompoundTag t = new CompoundTag();
        t.put("p", p);
        send("prog", t);
    }

    /** Rangée de pastilles ; rend la hauteur suivante. */
    private int pastilles(GuiGraphics g, int ry, List<String> noms, int sel, java.util.function.IntConsumer choisi) {
        int cx = x + 9;
        for (int i = 0; i < noms.size(); i++) {
            int k = i, cw = Math.min(w - 18, (int) (font.width(noms.get(i)) * 0.78F) + 13);
            if (cx + cw > x + w - 9) {
                cx = x + 9;
                ry += 17;
            }
            Ui.roundRect(g, cx, ry, cw, 14, 7, i == sel ? 0xFFFFB454 : 0xFF2A2F3B);
            Ui.fit(g, noms.get(i), cx + cw / 2F, ry + 3.7F, cw - 6, 0.78F, i == sel ? 0xFF1A1205 : 0xFFD1D5DB, true);
            os.hit(cx, ry, cw, 14, () -> choisi.accept(k));
            cx += cw + 4;
        }
        return ry + 22;
    }

    private static final String[] GENRES = {"lamp", "shutter", "outlet"};

    private void programme(GuiGraphics g) {
        CompoundTag p = edite;
        header(g, p.contains("id") ? "Horaire" : "Nouvel horaire", "Horaires", this::back);
        int top = y + TOP + 44, bottom = y + h - 12, ry = area(g, top, bottom, 285), m = p.getInt("m");
        ry = pastilles(g, ry, List.of("À l'heure", "Lever", "Coucher"), m == Programme.LEVER ? 1 : m == Programme.COUCHER ? 2 : 0, i -> p.putInt("m", i == 1 ? Programme.LEVER : i == 2 ? Programme.COUCHER : 22 * 60));
        if (m >= 0) {
            Ui.fit(g, heure(m), x + w / 2F, ry + 4, w - 100, 2, 0xFFFFFFFF, true);
            int[] pas = {-60, -5, 5, 60};
            String[] nom = {"-1 h", "-5", "+5", "+1 h"};
            for (int i = 0; i < 4; i++) {
                int d = pas[i];
                button(g, nom[i], i < 2 ? x + 8 + i * 25 : x + w - 57 + (i - 2) * 25, ry + 4, 23, 15, 0xFF2A2F3B, () -> p.putInt("m", Math.floorMod(m + d, 1440)));
            }
            ry += 30;
        }
        Ui.fit(g, "QUOI", x + 14, ry, w - 28, Ui.SMALL, 0xFF9CA3AF, false);
        int k = java.util.Arrays.asList(GENRES).indexOf(p.getString("k"));
        ry = pastilles(g, ry + 10, List.of("Lumières", "Volets", "Prises"), k, i -> {
            p.putString("k", GENRES[i]);
            p.put("a", i == 1 ? number("open", 0) : flag("on", i != 0));
        });
        CompoundTag a = p.getCompound("a");
        if (k == 1) {
            int[] v = {100, 75, 50, 25, 0};
            int sel = -1;
            for (int i = 0; i < 5; i++) if (v[i] == a.getInt("open")) sel = i;
            ry = pastilles(g, ry, List.of("Ouvrir", "75 %", "50 %", "25 %", "Fermer"), sel, i -> p.put("a", number("open", v[i])));
        } else {
            boolean on = a.getBoolean("on");
            ry = pastilles(g, ry, k == 0 ? List.of("Éteindre", "Allumer") : List.of("Couper", "En marche"), on ? 1 : 0, i -> p.put("a", flag("on", i == 1)));
            if (k == 0 && on) {
                int bri = a.contains("bri") ? a.getInt("bri") : 100;
                Ui.fit(g, "Intensité " + bri + " %", x + 9, ry, w - 18, 0.8F, 0xFF9CA3AF, false);
                bar(g, x + 9, ry + 11, w - 18, bri, v -> a.putInt("bri", v));
                ry += 26;
            }
        }
        Ui.fit(g, "OÙ", x + 14, ry, w - 28, Ui.SMALL, 0xFF9CA3AF, false);
        List<String> noms = new ArrayList<>(List.of("Toute la maison"));
        for (String r : rooms().keySet()) if (!r.equals(LOOSE)) noms.add(r);
        ry = pastilles(g, ry + 10, noms, p.getString("room").isEmpty() ? 0 : noms.indexOf(p.getString("room")), i -> p.putString("room", i == 0 ? "" : noms.get(i)));
        ry = pastilles(g, ry, List.of("Tous les jours", "Une seule fois"), p.getBoolean("once") ? 1 : 0, i -> p.putBoolean("once", i == 1));
        button(g, "Enregistrer", x + 9, ry, w - 18, 18, 0xFFE8912D, () -> {
            envoie(p);
            edite = null;
            scroll = 0;
        });
        if (p.contains("id")) {
            Ui.fit(g, "Supprimer", x + w / 2F, ry + 26, w - 18, 0.85F, 0xFFFF5A4D, true);
            os.hit(x + 9, ry + 22, w - 18, 14, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("id", p.getLong("id"));
                send("prog_fin", t);
                PROGRAMMES.removeIf(o -> o.getLong("id") == p.getLong("id"));
                edite = null;
            });
        }
        os.popClip(g);
    }

    private void tile(GuiGraphics g, Scene s, int tx, int ty, int tw, int th, List<CompoundTag> lamps) {
        int a = shade(tone(s.colors[0]), 0.9F), b = shade(tone(s.colors[s.colors.length - 1]), s.colors.length == 1 ? 0.6F : 0.9F);
        Ui.roundRectV(g, tx, ty, tw, th, 9, 0xFF000000 | a, 0xFF000000 | b);
        List<String> lines = Ui.wrap(font, s.name, (int) ((tw - 6) / 0.7F));
        for (int i = 0; i < Math.min(2, lines.size()); i++) Ui.fit(g, lines.get(i), tx + tw / 2F, ty + th - 9 - 8 * (Math.min(2, lines.size()) - 1 - i), tw - 4, 0.7F, 0xFFFFFFFF, true);
        os.hit(tx, ty, tw, th, () -> play(s, lamps));
    }

    private static int tone(int c) { return c < 10000 ? Bulb.white(c) : c; }

    /** Chaque lampe reçoit une des couleurs de la scène. */
    private static void play(Scene s, List<CompoundTag> lamps) {
        for (int i = 0; i < s.colors.length; i++) {
            List<CompoundTag> part = new ArrayList<>();
            for (int k = i; k < lamps.size(); k += s.colors.length) part.add(lamps.get(k));
            CompoundTag c = number(s.colors[i] < 10000 ? "k" : "rgb", s.colors[i]);
            c.putInt("bri", s.bri);
            c.putBoolean("on", true);
            set(part, c);
        }
    }

    private String target;

    private void scenes(GuiGraphics g) {
        header(g, "Scènes", null, null);
        var rooms = rooms();
        rooms.values().removeIf(l -> lampes(l).isEmpty());
        if (rooms.isEmpty()) {
            notice(g, "moon", "Aucune lampe", "Ajoute d'abord une ampoule connectée.");
            return;
        }
        // Pièce visée
        List<String> names = new ArrayList<>(rooms.keySet());
        if (target != null && !rooms.containsKey(target)) target = null;
        int cx = x + 8, cy = y + TOP + 30;
        for (int i = -1; i < names.size(); i++) {
            String n = i < 0 ? null : names.get(i), label = i < 0 ? "Tout" : n;
            int cw = Math.min(w - 16, (int) (font.width(label) * 0.8F) + 14);
            if (cx + cw > x + w - 6) {
                cx = x + 8;
                cy += 17;
            }
            boolean sel = java.util.Objects.equals(n, target);
            Ui.roundRect(g, cx, cy, cw, 14, 7, sel ? 0xFFFFB454 : 0xFF2A2F3B);
            Ui.fit(g, label, cx + cw / 2F, cy + 3.5F, cw - 6, 0.8F, sel ? 0xFF1A1205 : 0xFFD1D5DB, true);
            os.hit(cx, cy, cw, 14, () -> target = n);
            cx += cw + 4;
        }
        List<CompoundTag> lamps = lampes(target == null ? LAMPS : rooms.get(target));
        int top = cy + 20, bottom = y + h - TABS, tw = (w - 14 - 6) / 2, ry = area(g, top, bottom, (SCENES.length + 1) / 2 * 52);
        for (int i = 0; i < SCENES.length; i++) tile(g, SCENES[i], x + 7 + i % 2 * (tw + 6), ry + i / 2 * 52, tw, 46, lamps);
        os.popClip(g);
    }

    private void add(GuiGraphics g) {
        header(g, "Ajouter", null, null);
        if (!scanned) {
            loading(g, "Recherche autour de la box…", y + h / 2, 0xFFFFFFFF);
            return;
        }
        if (FOUND.isEmpty()) {
            notice(g, "wifi", "Rien de nouveau", "À moins de 40 blocs de la box : ampoule LED ou prise connectée sous tension, bouton connecté relié à un volet sous tension.");
            return;
        }
        Ui.fit(g, FOUND.size() + (FOUND.size() > 1 ? " appareils trouvés" : " appareil trouvé"), x + 9, y + TOP + 26, w - 80, 0.8F, 0xFF9CA3AF, false);
        if (FOUND.size() > 1) button(g, "Tout ajouter", x + w - 66, y + TOP + 8, 58, 16, 0xFF2A2F3B, () -> {
            for (CompoundTag l : List.copyOf(FOUND)) {
                CompoundTag t = new CompoundTag();
                t.putLong("p", l.getLong("p"));
                send("add", t);
                LAMPS.add(l);
            }
            FOUND.clear();
            tab = "home";
            scroll = 0;
        });
        int top = y + TOP + 38, bottom = y + h - TABS, ry = area(g, top, bottom, FOUND.size() * 34 + 4);
        var me = net.minecraft.client.Minecraft.getInstance().player.blockPosition();
        for (CompoundTag l : List.copyOf(FOUND)) {
            var p = net.minecraft.core.BlockPos.of(l.getLong("p"));
            Ui.roundRect(g, x + 7, ry, w - 14, 30, 9, 0xFF242833);
            Ui.fit(g, title(l), x + 15, ry + 6, w - 74, 0.92F, 0xFFFFFFFF, false);
            Ui.fit(g, "à " + (int) Math.round(Math.sqrt(p.distSqr(me))) + " m", x + 15, ry + 17, w - 74, 0.72F, 0xFF9CA3AF, false);
            button(g, "Ajouter", x + w - 56, ry + 7, 42, 16, 0xFFE8912D, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("p", l.getLong("p"));
                send("add", t);
                FOUND.remove(l);
                LAMPS.add(l);
                show(l);
            });
            ry += 34;
        }
        os.popClip(g);
    }

    // ---------------------------------------------------------------- salles de cinéma et boîte de nuit, comme sur l'ordinateur de gestion

    private static boolean venue() { return Cinema.LOADED && (!Venue.rooms(box()).isEmpty() || !Venue.lights(box()).isEmpty()); }

    private void venues(GuiGraphics g) {
        header(g, "Salles", null, null);
        var rooms = Venue.rooms(box());
        var club = Venue.lights(box());
        int top = y + TOP + 30, bottom = y + h - TABS, ry = area(g, top, bottom, rooms.size() * 152 + (club.isEmpty() ? 0 : 138 + club.size() * 21)), x0 = x + 7, cw = w - 14;
        for (var r : rooms) {
            Ui.roundRect(g, x0, ry, cw, 146, 11, 0xFF242833);
            Ui.fit(g, r.name, x0 + 9, ry + 8, cw - 18, 1.05F, 0xFFFFFFFF, false);
            Ui.fit(g, Venue.PHASES[r.phase], x0 + 9, ry + 20, cw - 18, 0.72F, 0xFF9CA3AF, false);
            for (int i = 0; i < 2; i++) {
                int zone = i, by = ry + 34 + i * 24, v = r.level[i];
                Ui.fit(g, i == 0 ? "Salle" : "Allées et marches", x0 + 9, by, cw / 2 + 10, 0.8F, 0xFF9CA3AF, false);
                Ui.fit(g, v + " %", x0 + cw - 32, by, 30, 0.8F, 0xFFFFFFFF, false);
                bar(g, x0 + 9, by + 10, cw - 18, v, n -> { if (Venue.ready()) Venue.dim(r, zone, n <= 1 ? 0 : n); });
            }
            Ui.fit(g, "Rideau", x0 + 9, ry + 87, 40, 0.8F, 0xFFD1D5DB, false);
            toggle(g, x0 + 40, ry + 84, r.curtain, () -> Venue.flag(r, "curtain", !r.curtain));
            Ui.fit(g, "Auto", x0 + cw / 2 + 6, ry + 87, 30, 0.8F, 0xFFD1D5DB, false);
            toggle(g, x0 + cw - 30, ry + 84, r.auto, () -> Venue.flag(r, "auto", !r.auto));
            // Ambiances de chaque étape
            for (int i = 0; i < 5; i++) {
                int p = i, bw = i < 3 ? (cw - 22) / 3 : (cw - 20) / 2, bx = i < 3 ? x0 + 9 + i * (bw + 2) : x0 + 9 + (i - 3) * (bw + 2), by = ry + (i < 3 ? 104 : 123);
                Ui.roundRect(g, bx, by, bw, 16, 7, i == r.phase ? 0xFFFFB454 : 0xFF343A48);
                Ui.fit(g, Venue.PHASES[i], bx + bw / 2F, by + 4.5F, bw - 4, 0.72F, i == r.phase ? 0xFF1A1205 : 0xFFD1D5DB, true);
                os.hit(bx, by, bw, 16, () -> Venue.scene(r, p));
            }
            ry += 152;
        }
        if (!club.isEmpty()) {
            Ui.fit(g, "BOÎTE DE NUIT", x + 14, ry + 4, w - 28, Ui.SMALL, 0xFF9CA3AF, false);
            boolean any = club.stream().anyMatch(Venue.Device::on);
            toggle(g, x + w - 31, ry, any, () -> Venue.set(club, -1, -1, !any));
            ry += 18;
            for (int i = 0; i < 17; i++) {
                int c = i, bx = x0 + 3 + i % 9 * (cw - 6) / 9, by = ry + i / 9 * 17;
                if (i < 16) Ui.round(g, bx, by, 13, 13, 6.5F, 0xFF000000 | Venue.color(i), 0xFF000000 | Venue.color(i));
                else for (int k = 0; k < 13; k++) g.fill(bx + k, by + 1, bx + k + 1, by + 12, 0xFF000000 | java.awt.Color.HSBtoRGB(k / 13F, 0.9F, 1));
                os.hit(bx - 1, by - 1, 15, 15, () -> Venue.set(club, c, -1, true));
            }
            ry += 38;
            for (int i = 0; i < 4; i++) {
                int m = i, bw = (cw - 6) / 4;
                boolean sel = club.stream().allMatch(d -> d.mode() == m);
                Ui.roundRect(g, x0 + i * (bw + 2), ry, bw, 16, 7, sel ? 0xFFFFB454 : 0xFF2A2F3B);
                Ui.fit(g, Venue.MODES[i], x0 + i * (bw + 2) + bw / 2F, ry + 4.5F, bw - 4, 0.75F, sel ? 0xFF1A1205 : 0xFFD1D5DB, true);
                os.hit(x0 + i * (bw + 2), ry, bw, 16, () -> Venue.set(club, -1, m, true));
            }
            ry += 24;
            for (var d : club) {
                Ui.roundRect(g, x0, ry, cw, 18, 7, 0xFF242833);
                int c = d.color() < 16 ? Venue.color(d.color()) : java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 6000 / 6000F, 0.9F, 1);
                Ui.round(g, x0 + 7, ry + 5, 8, 8, 4, 0xFF000000 | c, 0xFF000000 | c);
                Ui.fit(g, d.name(), x0 + 20, ry + 5, cw - 56, 0.8F, 0xFFFFFFFF, false);
                toggle(g, x0 + cw - 29, ry + 4, d.on(), () -> Venue.set(List.of(d), -1, -1, !d.on()));
                ry += 21;
            }
        }
        os.popClip(g);
    }

    // ---------------------------------------------------------------- une lampe

    private void show(CompoundTag l) {
        detail = String.valueOf(l.getLong("p"));
        colorTab = l.getBoolean("colored");
        name.value = l.getString("name");
        roomName.value = l.getString("room");
        scroll = 0;
    }

    private void rename() {
        os.focused = null;
        for (CompoundTag l : LAMPS) if (String.valueOf(l.getLong("p")).equals(detail) && (!name.value.strip().equals(l.getString("name")) || !roomName.value.strip().equals(l.getString("room")))) {
            CompoundTag t = new CompoundTag();
            t.putString("name", name.value.strip());
            t.putString("room", roomName.value.strip());
            set(List.of(l), t);
            if (room != null) room = roomOf(l);
        }
    }

    private void lamp(GuiGraphics g, CompoundTag l) {
        List<CompoundTag> one = new ArrayList<>(List.of(l));
        header(g, title(l), room == null ? "Maison" : room, this::back);
        toggle(g, x + w - 31, y + TOP + 25, l.getBoolean("on"), () -> set(one, flag("on", !l.getBoolean("on"))));
        int top = y + TOP + 44, bottom = y + h - 12, ry = area(g, top, bottom, 320), x0 = x + 9, cw = w - 18;
        String[] modes = {"Blanc", "Couleur"};
        for (int i = 0; i < 2; i++) {
            boolean sel = colorTab == (i == 1), c = i == 1;
            Ui.roundRect(g, x0 + i * cw / 2 + 1, ry, cw / 2 - 2, 16, 7, sel ? 0xFFFFB454 : 0xFF2A2F3B);
            Ui.fit(g, modes[i], x0 + i * cw / 2F + cw / 4F, ry + 4, cw / 2 - 8, 0.85F, sel ? 0xFF1A1205 : 0xFFD1D5DB, true);
            os.hit(x0 + i * cw / 2, ry, cw / 2, 16, () -> colorTab = c);
        }
        int d = 112, wx = x + (w - d) / 2, wy = ry + 23;
        if (colorTab) {
            Paint.image(g, "wheel", wx, wy, d, d, 0xFFFFFFFF);
            int rgb = l.getInt("rgb");
            float[] hs = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
            pin(g, wx + d / 2F + (float) Math.cos(hs[0] * 2 * Math.PI) * hs[1] * d / 2, wy + d / 2F + (float) Math.sin(hs[0] * 2 * Math.PI) * hs[1] * d / 2, rgb);
            os.dragHit(wx, wy, d, d, (mx, my) -> drag(one, number("rgb", LampScreen.wheel(new float[]{(float) (mx - wx) / d, (float) (my - wy) / d}))));
        } else {
            Paint.image(g, "whites", wx, wy, d, d, 0xFFFFFFFF);
            int min = LampBlockEntity.MIN_K, max = LampBlockEntity.MAX_K, k = l.getInt("k");
            float t = (k - min) / (float) (max - min);
            pin(g, wx + d / 2F, wy + d * (0.08F + 0.84F * t), Bulb.white(k));
            os.dragHit(wx, wy, d, d, (mx, my) -> drag(one, number("k", Math.round((min + (max - min) * (float) Math.max(0, Math.min(1, ((my - wy) / d - 0.08) / 0.84))) / 50) * 50)));
        }
        ry = wy + d + 9;
        Ui.fit(g, "Intensité", x0, ry, cw / 2, 0.8F, 0xFF9CA3AF, false);
        Ui.fit(g, l.getInt("bri") + " %", x0 + cw - 24, ry, 30, 0.8F, 0xFFFFFFFF, false);
        bar(g, x0, ry + 12, cw, l.getInt("bri"), v -> drag(one, number("bri", v)));
        ry += 27;
        ry = fades(g, x0, ry, cw, one);
        identite(g, x0, ry, cw, l);
        os.popClip(g);
    }

    /** Nom, groupe et retrait de la box. */
    private void identite(GuiGraphics g, int x0, int ry, int cw, CompoundTag l) {
        name.render(os, g, x0, ry, cw, 17, 0xFF242833);
        roomName.render(os, g, x0, ry + 21, cw, 17, 0xFF242833);
        ry += 42;
        // Groupes déjà créés : un toucher suffit.
        int cx = x0;
        for (String r : rooms().keySet()) {
            int tw = (int) (font.width(r) * 0.75F) + 12;
            if (r.equals(LOOSE) || cx + tw > x0 + cw) continue;
            Ui.roundRect(g, cx, ry, tw, 13, 6, r.equals(l.getString("room")) ? 0xFFFFB454 : 0xFF2A2F3B);
            Ui.fit(g, r, cx + tw / 2F, ry + 3.4F, tw - 4, 0.75F, r.equals(l.getString("room")) ? 0xFF1A1205 : 0xFFD1D5DB, true);
            os.hit(cx, ry, tw, 13, () -> {
                roomName.value = r;
                rename();
            });
            cx += tw + 4;
        }
        ry += 19;
        Ui.fit(g, "Retirer de la box", x + w / 2F, ry + 3, cw, 0.85F, 0xFFFF5A4D, true);
        os.hit(x0, ry, cw, 14, () -> {
            CompoundTag t = new CompoundTag();
            t.putLong("p", l.getLong("p"));
            LAMPS.remove(l);
            detail = null;
            send("forget", t);
        });
    }

    /** Durée des fondus d'allumage et d'extinction. Renvoie la hauteur suivante. */
    private int fades(GuiGraphics g, int x0, int ry, int cw, List<CompoundTag> lamps) {
        for (String k : new String[]{"fi", "fo"}) {
            int v = lamps.get(0).getInt(k);
            boolean same = lamps.stream().allMatch(l -> l.getInt(k) == v);
            Ui.fit(g, k.equals("fi") ? "Allumage" : "Extinction", x0, ry, cw / 2, 0.8F, 0xFF9CA3AF, false);
            String text = same ? LampScreen.seconds(v) : "variable";
            Ui.fit(g, text, x0 + cw - font.width(text) * 0.8F - 1, ry, cw / 2, 0.8F, 0xFFFFFFFF, false);
            bar(g, x0, ry + 11, cw, (int) Math.round(100 * Math.sqrt(v / (double) LampBlockEntity.MAX_FADE)), p -> drag(new ArrayList<>(lamps), number(k, p <= 1 ? 0 : LampScreen.fade(p / 100F))));
            ry += 25;
        }
        return ry;
    }

    private static void pin(GuiGraphics g, float px, float py, int rgb) {
        Ui.round(g, px - 8.5F, py - 7.5F, 17, 17, 8.5F, 0x40000000, 0x40000000);
        Ui.round(g, px - 8, py - 8, 16, 16, 8, 0xFFFFFFFF, 0xFFFFFFFF);
        Ui.round(g, px - 6, py - 6, 12, 12, 6, 0xFF000000 | rgb, 0xFF000000 | rgb);
    }
}
