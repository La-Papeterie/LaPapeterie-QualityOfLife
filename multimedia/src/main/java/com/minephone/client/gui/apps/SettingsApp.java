package com.minephone.client.gui.apps;

import com.minephone.Ringtones;
import com.minephone.client.ClientPhone;
import com.minephone.client.Scheduler;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.item.SimCardItem;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;

/** Réglages : mode avion, Wi-Fi, sons, luminosité, fond d'écran, accessibilité, SIM, informations. */
public class SettingsApp extends App {
    private String page = "main";
    private int scroll;
    private int cy; // curseur de mise en page
    private final TextField oldPin = new TextField("Ancien code PIN").digits(4);
    private final TextField newPin = new TextField("Nouveau code PIN").digits(4);
    private final TextField phoneName = new TextField("Nom de l'iPhone");
    private final TextField lockOld = new TextField("Code actuel").digits(6);
    private final TextField lockNew = new TextField("Nouveau code (4 ou 6 chiffres)").digits(6);
    private final TextField lockNew2 = new TextField("Confirmer le nouveau code").digits(6);

    @Override
    public boolean back() {
        if (!page.equals("main")) {
            page = "main";
            scroll = 0;
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private void go(String p) {
        page = p;
        scroll = 0;
    }

    private void setPfp(long pid) {
        CompoundTag t = ClientPhone.action("phone_pfp");
        t.putLong("pid", pid);
        com.minephone.network.Net.toServer(t);
        go("main");
    }

    private static void set(String k, boolean v) {
        ClientPhone.settings().putBoolean(k, v);
        ClientPhone.saveSettings();
    }

    private static void setInt(String k, int v) {
        ClientPhone.settings().putInt(k, v);
        ClientPhone.saveSettings();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (page.equals("pfp")) {
            // Photo de profil du propriétaire, choisie dans la galerie
            boolean has = ClientPhone.phoneTag().getLong("ownerPfp") > 0;
            navBar(g, "Photo de profil", "Réglages", () -> go("main"), has ? "Retirer" : null, () -> setPfp(0));
            PhotosApp.grid(this, os, g, x, y + TOP + 22, w, h - TOP - 24, scroll, this::setPfp);
            if (ClientPhone.gallery.length == 0) empty(g, "photo", "Galerie vide", "Prends d'abord une photo avec l'appareil photo.", y + h / 2);
            return;
        }
        String title = switch (page) {
            case "sounds" -> "Sons et vibrations";
            case "display" -> "Luminosité et affichage";
            case "wall" -> "Fond d'écran";
            case "access" -> "Accessibilité";
            case "sim" -> "Carte SIM";
            case "about" -> "Informations";
            case "wifi" -> "Wi-Fi";
            case "bt" -> "Bluetooth";
            case "lock" -> "Code";
            case "ring" -> "Sonnerie";
            case "tone" -> "Son des messages";
            default -> "Réglages";
        };
        int top = y + TOP + (page.equals("main") ? 28 : 19);
        os.pushClip(g, x, top, x + w, y + h);
        cy = top + 6 - scroll;
        switch (page) {
            case "sounds" -> sounds(g);
            case "display" -> display(g);
            case "wall" -> wall(g);
            case "access" -> access(g);
            case "sim" -> sim(g);
            case "about" -> about(g);
            case "wifi" -> wifi(g);
            case "bt" -> bluetooth(g);
            case "lock" -> lock(g);
            case "ring" -> ring(g);
            case "tone" -> tone(g);
            default -> main(g);
        }
        int contentH = cy + scroll - top;
        contentH += 6;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, contentH - (y + h - 10 - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        if (page.equals("main")) largeTitle(g, title, y + TOP + 7);
        else navBar(g, title, page.equals("ring") || page.equals("tone") ? "Sons" : "Réglages",
                () -> go(page.equals("ring") || page.equals("tone") ? "sounds" : "main"), null, null);
    }

    // ---------- Composants ----------

    private void row(GuiGraphics g, int color, String glyph, String label, String value, Runnable click) {
        boolean tick = "✔".equals(value);
        listRow(g, cy, scroll, color, glyph, label, tick ? null : value, click != null && value == null && glyph != null || click != null && value != null && !value.isEmpty() && !tick, 0, click);
        if (tick) Icons.draw(g, "check", x + w - 17, cy + 11, 10, Ui.BLUE);
        cy += ROW;
    }

    private void toggleRow(GuiGraphics g, int color, String glyph, String label, boolean on, Runnable click) {
        listRow(g, cy, scroll, color, glyph, label, null, false, 28, click);
        toggle(g, x + w - 34, cy + 5, on, click);
        cy += ROW;
    }

    private void header(GuiGraphics g, String s) {
        cy += 8;
        sectionTitle(g, s, cy);
        cy += 10;
    }

    private void note(GuiGraphics g, String s) {
        cy += hint(g, s, cy + 4) + 8;
    }

    private void sliderRow(GuiGraphics g, String left, int value, java.util.function.IntConsumer set) {
        cell(g, x + 6, cy, w - 12, 22, scroll);
        Icons.draw(g, left, x + 17, cy + 11, 11, Ui.sub());
        slider(g, x + 30, cy + 7, w - 74, value, set);
        Ui.smallRight(g, value + " %", x + w - 11, cy + 8, Ui.sub());
        cy += 22;
    }

    // ---------- Pages ----------

    private void main(GuiGraphics g) {
        // Fiche du propriétaire : le premier qui a déverrouillé ce téléphone
        var tag = ClientPhone.phoneTag();
        String owner = tag.getString("owner");
        boolean mine = tag.hasUUID("ownerId") && Minecraft.getInstance().player != null
                && tag.getUUID("ownerId").equals(Minecraft.getInstance().player.getUUID());
        String shown = owner.isEmpty() ? Minecraft.getInstance().getUser().getName() : owner;
        cell(g, x + 6, cy, w - 12, 36, scroll);
        MessagesApp.ownerAvatar(g, shown, x + 12, cy + 6, 24, Ui.card());
        Ui.fit(g, shown, x + 42, cy + 8, w - 66, 1f, Ui.fg(), false);
        Ui.small(g, owner.isEmpty() ? "Identifiant MinePhone" : mine ? "Ma photo de profil" : "Propriétaire de ce téléphone", x + 42, cy + 20, w - 64, Ui.sub());
        if (mine) Icons.draw(g, "right", x + w - 15, cy + 18, 8, Ui.faint());
        if (mine) os.hit(x + 6, cy, w - 12, 36, () -> go("pfp"));
        cy += 46;
        toggleRow(g, Ui.ORANGE, "plane", "Mode Avion", ClientPhone.flag("airplane"), () -> {
            set("airplane", !ClientPhone.flag("airplane"));
            if (!ClientPhone.flag("airplane")) ClientPhone.send("sync");
        });
        row(g, Ui.BLUE, "wifi", "Wi-Fi", ClientPhone.wifiConnected() ? ClientPhone.settings().getString("wifiSsid")
                : ClientPhone.flag("noWifi") ? "Désactivé" : "Non connecté", () -> {
            go("wifi");
            com.minephone.client.ClientWifi.scanned = false;
        });
        row(g, Ui.BLUE, "bluetooth", "Bluetooth", com.minephone.client.ClientBt.connected != null ? "Enceinte" : "Non connecté", () -> {
            go("bt");
            com.minephone.client.ClientBt.scan();
        });
        row(g, Ui.GREEN, "signal", "Réseau cellulaire", !ClientPhone.hasSim() ? "Pas de SIM" : ClientPhone.unlocked ? "MineTel 5G" : "Verrouillée",
                () -> go("sim"));
        cy += 10;
        row(g, Ui.RED, "bell", "Sons et vibrations", null, () -> go("sounds"));
        toggleRow(g, 0xFF5E5CE6, "moon", "Ne pas déranger", ClientPhone.flag("dnd"), () -> set("dnd", !ClientPhone.flag("dnd")));
        cy += 10;
        row(g, Ui.GRAY, "gear", "Général", null, () -> go("about"));
        row(g, Ui.BLUE, "sun", "Luminosité et affichage", null, () -> go("display"));
        row(g, 0xFF30B0C7, "wallpaper", "Fond d'écran", null, () -> go("wall"));
        row(g, Ui.BLUE, "access", "Accessibilité", null, () -> go("access"));
        cy += 10;
        row(g, Ui.RED, "lock", "Code de verrouillage", ClientPhone.hasLock ? "Activé" : "Désactivé", () -> {
            lockOld.value = "";
            lockNew.value = "";
            lockNew2.value = "";
            go("lock");
        });
        row(g, Ui.GREEN, "sim", "Code PIN de la SIM", null, () -> go("sim"));
        row(g, Ui.GRAY, "bag", "Store", null, () -> os.launch("store", ""));
    }

    private long joining;
    private final TextField wifiKey = new TextField("Mot de passe");

    private void scan() {
        com.minephone.client.ClientWifi.scanned = true;
        com.minephone.client.ClientWifi.send("wifi_scan", new CompoundTag());
    }

    private void bluetooth(GuiGraphics g) {
        if (com.minephone.client.ClientBt.connected != null) {
            int[] c = com.minephone.client.ClientBt.connected;
            row(g, Ui.GREEN, "speaker", "Enceinte Bluetooth", c[0] + " " + c[1] + " " + c[2], null);
            note(g, "La musique du téléphone (YouTube Music, vidéos…) sort sur l'enceinte : tous les joueurs proches l'entendent.");
            row(g, Ui.RED, "close", "Se déconnecter", null, com.minephone.client.ClientBt::disconnect);
        }
        header(g, "Appareils à proximité (50 blocs)");
        if (com.minephone.client.ClientBt.scanning) row(g, Ui.GRAY, "search", "Recherche en cours", null, null);
        for (var sp : com.minephone.client.ClientBt.FOUND) {
            boolean cur = com.minephone.client.ClientBt.isConnected(sp);
            String busy = sp.getString("busy");
            String v = cur ? "Connecté" : !busy.isEmpty() ? "Utilisée par " + busy : sp.getInt("d") + " m";
            String name = sp.contains("name") ? sp.getString("name") : "Enceinte Bluetooth";
            row(g, cur ? Ui.GREEN : Ui.BLUE, "speaker", name, v, cur || !busy.isEmpty() ? null : () -> com.minephone.client.ClientBt.connect(sp));
        }
        if (!com.minephone.client.ClientBt.scanning && com.minephone.client.ClientBt.FOUND.isEmpty())
            note(g, "Aucun appareil trouvé. Allume une enceinte (clic droit dessus) et approche-toi à moins de 50 blocs, ou monte dans un véhicule équipé d'une radio.");
        cy += 6;
        row(g, Ui.BLUE, "refresh", "Rechercher des appareils", null, com.minephone.client.ClientBt::scan);
    }

    private void wifi(GuiGraphics g) {
        toggleRow(g, Ui.BLUE, "wifi", "Wi-Fi", !ClientPhone.flag("noWifi"), () -> set("noWifi", !ClientPhone.flag("noWifi")));
        if (ClientPhone.flag("noWifi")) {
            note(g, "Le Wi-Fi est désactivé. Internet passe par les données de la carte SIM.");
            return;
        }
        if (ClientPhone.wifiConnected()) {
            row(g, Ui.GREEN, "check", "Connecté à " + ClientPhone.settings().getString("wifiSsid"), null, null);
            row(g, Ui.RED, "close", "Oublier ce réseau", null, () -> {
                ClientPhone.settings().remove("wifiBox");
                ClientPhone.settings().remove("wifiSsid");
                ClientPhone.saveSettings();
            });
        }
        header(g, "Réseaux");
        if (!com.minephone.client.ClientWifi.scanned) scan();
        for (var n : com.minephone.client.ClientWifi.networks) {
            long box = n.getLong("box");
            boolean cur = ClientPhone.wifiConnected() && ClientPhone.settings().getLong("wifiBox") == box;
            String bars = "▂▄▆█".substring(0, Math.max(1, Math.min(4, n.getInt("signal"))));
            row(g, Ui.BLUE, "wifi", n.getString("ssid"), cur ? "✔" : bars, cur ? null : () -> {
                joining = joining == box ? 0 : box;
                wifiKey.value = "";
                os.focused = wifiKey;
            });
            if (joining == box) {
                wifiKey.secret = true;
                wifiKey.maxLen = 40;
                wifiKey.onEnter = v -> joinWifi(box);
                cell(g, x + 6, cy, w - 12, 24, scroll);
                wifiKey.render(os, g, x + 10, cy + 4, w - 82, 16, Ui.field());
                button(g, "Rejoindre", x + w - 68, cy + 4, 58, 16, Ui.BLUE, () -> joinWifi(box));
                cy += 24;
            }
        }
        if (com.minephone.client.ClientWifi.networks.isEmpty()) note(g, "Aucun réseau à portée (40 blocs autour d'une box internet).");
        cy += 4;
        row(g, Ui.GRAY, "refresh", "Rechercher à nouveau", null, this::scan);
        note(g, "La clé Wi-Fi est écrite sur l'étiquette de la box (clic droit sur la box).");
    }

    private void joinWifi(long box) {
        CompoundTag t = new CompoundTag();
        t.putLong("box", box);
        t.putString("key", wifiKey.value);
        com.minephone.client.ClientWifi.send("wifi_join", t);
        joining = 0;
        os.focused = null;
    }

    private void sounds(GuiGraphics g) {
        header(g, "Sonnerie et alertes");
        sliderRow(g, "speaker", ClientPhone.setting("ringVol", 80), v -> setInt("ringVol", v));
        note(g, "Volume de la sonnerie, entendue aussi par les joueurs autour de toi. 0 = vibreur.");
        row(g, Ui.RED, "bell", "Sonnerie", Ringtones.NAMES[ClientPhone.setting("ringtone", 0) % Ringtones.NAMES.length], () -> go("ring"));
        row(g, Ui.BLUE, "message", "Son des messages", Ringtones.TONES[ClientPhone.setting("msgTone", 0)], () -> go("tone"));
        header(g, "Volume des messages");
        sliderRow(g, "speaker", ClientPhone.setting("msgVol", 70), v -> setInt("msgVol", v));
        header(g, "Volume des appels");
        sliderRow(g, "speaker", ClientPhone.setting("callVol", 80), v -> setInt("callVol", v));
        header(g, "Système");
        toggleRow(g, Ui.GRAY, "keyboard", "Clics du clavier", ClientPhone.flag("keyClicks"), () -> set("keyClicks", !ClientPhone.flag("keyClicks")));
        toggleRow(g, Ui.GRAY, "vibrate", "Vibreur", !ClientPhone.flag("noVibrate"), () -> set("noVibrate", !ClientPhone.flag("noVibrate")));
    }

    private void ring(GuiGraphics g) {
        header(g, "Sonneries");
        int cur = ClientPhone.setting("ringtone", 0);
        for (int i = 0; i < Ringtones.NAMES.length; i++) {
            int k = i;
            row(g, 0, null, Ringtones.NAMES[i], k == cur ? "✔" : "", () -> {
                setInt("ringtone", k);
                preview(k);
            });
        }
    }

    private void tone(GuiGraphics g) {
        header(g, "Sons des messages");
        int cur = ClientPhone.setting("msgTone", 0);
        for (int i = 0; i < Ringtones.TONES.length; i++) {
            int k = i;
            row(g, 0, null, Ringtones.TONES[i], k == cur ? "✔" : "", () -> {
                setInt("msgTone", k);
                ClientPhone.playTone(k);
            });
        }
    }

    private static void preview(int tone) {
        var sm = Minecraft.getInstance().getSoundManager();
        float vol = Math.max(0.15f, ClientPhone.setting("ringVol", 80) / 100f);
        for (int step = 0; step < Ringtones.length(tone); step++) {
            int n = Ringtones.note(tone, step);
            if (n < 0) continue;
            Scheduler.later(step * 2, () -> sm.play(SimpleSoundInstance.forUI(Ringtones.instrument(tone), Ringtones.pitch(n), vol)));
        }
    }

    private void display(GuiGraphics g) {
        header(g, "Apparence");
        cell(g, x + 6, cy, w - 12, 72, scroll);
        int half = (w - 12) / 2;
        for (int i = 0; i < 2; i++) {
            boolean dark = i == 1;
            int px = x + 6 + half * i + half / 2 - 12;
            boolean sel = ClientPhone.dark() == dark;
            Ui.roundRect(g, px - 1, cy + 5, 26, 40, 5, sel ? Ui.BLUE : Ui.sep());
            Ui.roundRect(g, px, cy + 6, 24, 38, 4, dark ? 0xFF000000 : 0xFFF2F2F7);
            for (int l = 0; l < 3; l++) Ui.roundRect(g, px + 3, cy + 11 + l * 10, 18, 7, 2, dark ? 0xFF2C2C2E : 0xFFFFFFFF);
            Ui.fit(g, dark ? "Sombre" : "Clair", px + 12, cy + 48, half - 4, 0.85f, Ui.fg(), true);
            Ui.circle(g, px + 12, cy + 63, 4, sel ? Ui.BLUE : Ui.sep());
            if (sel) Icons.draw(g, "check", px + 12, cy + 63, 6, 0xFFFFFFFF);
            else Ui.circle(g, px + 12, cy + 63, 3, Ui.card());
            os.hit(px - 12, cy, 48, 72, () -> set("dark", dark));
        }
        cy += 72;
        header(g, "Luminosité");
        sliderRow(g, "sun", ClientPhone.setting("bright", 100), v -> setInt("bright", Math.max(15, v)));
        header(g, "Affichage");
        toggleRow(g, Ui.ORANGE, "text", "Texte en gras", ClientPhone.flag("bold"), () -> set("bold", !ClientPhone.flag("bold")));
        int isz = ClientPhone.setting("iconSize", 1);
        row(g, Ui.BLUE, "grid", "Taille des icônes", new String[]{"Petites", "Normales", "Grandes"}[Math.max(0, Math.min(2, isz))], () -> setInt("iconSize", (isz + 1) % 3));
        toggleRow(g, Ui.BLUE, "expand", "Zoom de l'écran", ClientPhone.flag("zoom"), () -> {
            set("zoom", !ClientPhone.flag("zoom"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
        toggleRow(g, Ui.BLUE, "pencil", "Police lisse (HD)", ClientPhone.flag("hdFont"), () -> {
            set("hdFont", !ClientPhone.flag("hdFont"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
    }

    private void wall(GuiGraphics g) {
        header(g, "Choisir un fond d'écran");
        int cols = 3, cw = (w - 24) / cols, chh = cw * 2;
        int start = cy;
        for (int i = 0; i < Ui.WALLPAPERS.length; i++) {
            int wx = x + 8 + (i % cols) * (cw + 4), wy = start + (i / cols) * (chh + 16);
            int old = ClientPhone.setting("wallpaper", 0);
            long oldPhoto = ClientPhone.settings().getLong("wallPhoto");
            ClientPhone.settings().putInt("wallpaper", i);
            ClientPhone.settings().putLong("wallPhoto", 0);
            os.pushClip(g, wx, wy, wx + cw, wy + chh);
            Ui.wallpaper(g, wx, wy, cw, chh);
            os.popClip(g);
            ClientPhone.settings().putInt("wallpaper", old);
            ClientPhone.settings().putLong("wallPhoto", oldPhoto);
            boolean sel = old == i && oldPhoto <= 0;
            Ui.cornerMask(g, wx, wy, cw, chh, 6, Ui.bg());
            if (sel) {
                Ui.circle(g, wx + cw - 9, wy + chh - 9, 6, Ui.BLUE);
                Icons.draw(g, "check", wx + cw - 9, wy + chh - 9, 8, 0xFFFFFFFF);
            }
            Ui.fit(g, Ui.WALLPAPERS[i], wx + cw / 2f, wy + chh + 3, cw + 2, 0.7f, sel ? Ui.BLUE : Ui.fg(), true);
            int k = i;
            os.hit(wx, wy, cw, chh, () -> {
                ClientPhone.settings().putInt("wallpaper", k);
                ClientPhone.settings().putLong("wallPhoto", 0);
                ClientPhone.saveSettings();
            });
        }
        cy = start + ((Ui.WALLPAPERS.length + cols - 1) / cols) * (chh + 16);
        row(g, 0xFF30B0C7, "wallpaper", "Choisir dans Photos", null, () -> os.launch("photos", ""));
        note(g, "Ouvre une photo puis touche « Fond d'écran ».");
    }

    private void access(GuiGraphics g) {
        header(g, "Vision");
        toggleRow(g, Ui.BLUE, "text", "Texte en gras", ClientPhone.flag("bold"), () -> set("bold", !ClientPhone.flag("bold")));
        toggleRow(g, Ui.BLUE, "contrast", "Contraste élevé", ClientPhone.flag("contrast"), () -> set("contrast", !ClientPhone.flag("contrast")));
        toggleRow(g, Ui.BLUE, "expand", "Zoom (téléphone plus grand)", ClientPhone.flag("zoom"), () -> {
            set("zoom", !ClientPhone.flag("zoom"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
        toggleRow(g, Ui.BLUE, "moon", "Mode sombre", ClientPhone.dark(), () -> set("dark", !ClientPhone.dark()));
        header(g, "Audition");
        toggleRow(g, Ui.RED, "bolt", "Flash des notifications", ClientPhone.flag("flash"), () -> set("flash", !ClientPhone.flag("flash")));
        note(g, "Les notifications apparaissent en haut de l'écran même quand le téléphone est rangé.");
        header(g, "Interaction");
        toggleRow(g, Ui.GRAY, "keyboard", "Clics du clavier", ClientPhone.flag("keyClicks"), () -> set("keyClicks", !ClientPhone.flag("keyClicks")));
    }

    private void sim(GuiGraphics g) {
        if (!ClientPhone.hasSim()) {
            header(g, "Carte SIM");
            note(g, "Aucune carte SIM. Fabrique une carte SIM (ou prends-la dans l'onglet créatif) : elle reçoit un numéro unique, un code PIN et un code PUK dès qu'elle est dans ton inventaire.");
            row(g, Ui.GREEN, "plus", "Insérer une carte SIM", null, () -> ClientPhone.send("insert_sim"));
            return;
        }
        header(g, "Ma ligne");
        row(g, Ui.GREEN, "phone", "Numéro", SimCardItem.format(ClientPhone.number), null);
        row(g, Ui.GREEN, "signal", "Opérateur", "MineTel", null);
        row(g, Ui.GREEN, "info", "État", ClientPhone.blocked ? "Bloquée (PUK)" : ClientPhone.unlocked ? "Connectée" : "Code PIN requis", null);
        if (!ClientPhone.unlocked) {
            row(g, Ui.BLUE, "sim", "Saisir le code PIN", null, () -> {
                os.home();
                os.refresh();
            });
        }
        header(g, "Changer le code PIN");
        cell(g, x + 6, cy, w - 12, 68, scroll);
        oldPin.secret = true;
        newPin.secret = true;
        oldPin.render(os, g, x + 12, cy + 6, w - 24, 16, Ui.field());
        newPin.render(os, g, x + 12, cy + 26, w - 24, 16, Ui.field());
        int by = cy + 46;
        cy += 68;
        button(g, "Modifier le code", x + 12, by, w - 24, 16, Ui.BLUE, () -> {
            CompoundTag t = ClientPhone.action("change_pin");
            t.putString("old", oldPin.value);
            t.putString("new", newPin.value);
            Net.toServer(t);
            oldPin.value = "";
            newPin.value = "";
        });
        note(g, "Le PIN est demandé à chaque démarrage du téléphone. Après 3 erreurs la SIM se bloque : le code PUK est écrit sur la carte.");
        cy += 4;
        row(g, Ui.RED, "upload", "Retirer la carte SIM", null, () -> ClientPhone.send("remove_sim"));
    }

    private void about(GuiGraphics g) {
        header(g, "Informations");
        phoneName.maxLen = 24;
        String name = ClientPhone.settings().getString("name");
        if (name.isEmpty()) name = "iPhone de " + Minecraft.getInstance().getUser().getName();
        row(g, 0, null, "Nom", name, null);
        row(g, 0, null, "Version d'iOS", com.minephone.client.gui.OsUpdate.installed(), null);
        row(g, 0, null, "Modèle", "iPhone 16 Pro", null);
        row(g, 0, null, "Numéro", ClientPhone.hasSim() ? SimCardItem.format(ClientPhone.number) : "—", null);
        row(g, 0, null, "Applications", String.valueOf(ClientPhone.apps().size()), null);
        row(g, 0, null, "Photos", String.valueOf(ClientPhone.gallery.length), null);
        header(g, "Stockage");
        {
            long apps = com.minephone.client.ClientStorage.appsBytes(), ph = com.minephone.client.ClientStorage.photos,
                    vi = com.minephone.client.ClientStorage.videos, cap = com.minephone.client.ClientStorage.CAPACITY;
            long used = apps + ph + vi;
            cell(g, x + 6, cy, w - 12, 52, scroll);
            Ui.fit(g, com.minephone.client.ClientStorage.format(used) + " utilisés sur 32 Go", x + 12, cy + 5, w - 24, 1f, Ui.fg(), false);
            int bw = w - 24, bx = x + 12;
            Ui.roundRect(g, bx, cy + 17, bw, 6, 3, Ui.sep());
            long[] parts = {apps, ph, vi};
            int[] cols = {0xFF0A84FF, 0xFFFFCC00, 0xFFFF2D55};
            String[] names = {"Applis", "Photos", "Vidéos"};
            int px = bx;
            for (int k = 0; k < 3; k++) {
                int pw = parts[k] <= 0 ? 0 : Math.max(2, (int) (bw * (double) parts[k] / cap));
                g.fill(px, cy + 17, Math.min(bx + bw, px + pw), cy + 23, cols[k]);
                px += pw;
            }
            for (int k = 0; k < 4; k++) {
                int lx = bx + k % 2 * bw / 2, ly = cy + 28 + k / 2 * 11;
                Ui.circle(g, lx + 3, ly + 3, 3, k == 3 ? Ui.sep() : cols[k]);
                Ui.fit(g, k == 3 ? "Libre " + com.minephone.client.ClientStorage.format(Math.max(0, cap - used))
                        : names[k] + " " + com.minephone.client.ClientStorage.format(parts[k]), lx + 9, ly, bw / 2 - 11, 0.75f, Ui.sub(), false);
            }
            cy += 56;
        }
        header(g, "Renommer");
        phoneName.render(os, g, x + 8, cy, w - 16, 16, Ui.card());
        phoneName.onEnter = v -> {
            ClientPhone.settings().putString("name", v.trim());
            ClientPhone.saveSettings();
            os.focused = null;
        };
        cy += 20;
    }

    private void lock(GuiGraphics g) {
        lockOld.secret = lockNew.secret = lockNew2.secret = true;
        int fb = Ui.field();
        header(g, ClientPhone.hasLock ? "Modifier le code" : "Activer le code");
        note(g, "Le code est demandé à chaque ouverture du téléphone : les autres joueurs ne peuvent plus l'utiliser. "
                + "Après 5 erreurs, le téléphone se bloque un moment.");
        int rows = ClientPhone.hasLock ? 3 : 2;
        cell(g, x + 6, cy, w - 12, rows * 20 + 6, scroll);
        int fy = cy + 4;
        if (ClientPhone.hasLock) {
            lockOld.render(os, g, x + 12, fy, w - 24, 16, fb);
            fy += 20;
        }
        lockNew.render(os, g, x + 12, fy, w - 24, 16, fb);
        lockNew2.render(os, g, x + 12, fy + 20, w - 24, 16, fb);
        cy += rows * 20 + 10;
        button(g, ClientPhone.hasLock ? "Changer le code" : "Activer le code", x + 12, cy, w - 24, 16, Ui.BLUE, () -> {
            String c = lockNew.value;
            if (!c.matches("\\d{4}|\\d{6}")) {
                ClientPhone.notify("settings", "Code", "Le code doit faire 4 ou 6 chiffres");
                return;
            }
            if (!c.equals(lockNew2.value)) {
                ClientPhone.notify("settings", "Code", "Les deux codes ne correspondent pas");
                return;
            }
            CompoundTag t = ClientPhone.action("set_lock");
            t.putString("old", lockOld.value);
            t.putString("code", c);
            Net.toServer(t);
            go("main");
        });
        cy += 22;
        if (ClientPhone.hasLock) {
            button(g, "Désactiver le code", x + 12, cy, w - 24, 16, Ui.RED, () -> {
                CompoundTag t = ClientPhone.action("set_lock");
                t.putString("old", lockOld.value);
                t.putString("code", "");
                Net.toServer(t);
                go("main");
            });
            cy += 22;
            note(g, "Pour désactiver, saisis d'abord le code actuel.");
        }
    }
}
