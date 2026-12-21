package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.LongConsumer;

/** Galerie : grille de photos, affichage, partage, fond d'écran, suppression. */
public class PhotosApp extends App {
    private String page = "grid";
    private long pid;
    private int scroll;

    @Override
    public boolean back() {
        if (!page.equals("grid")) {
            page = page.equals("share") || page.equals("topc") ? "view" : "grid";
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
    public void render(GuiGraphics g, int mx, int my, float pt) {
        switch (page) {
            case "view" -> renderView(g);
            case "share" -> renderShare(g);
            case "topc" -> renderToPc(g);
            default -> {
                largeTitle(g, "Photos", y + TOP + 7);
                int n = ClientPhone.gallery.length;
                titleButton(g, "camera", 0, () -> CameraMode.enter(new CompoundTag()));
                int top = y + TOP + 28;
                if (n == 0) empty(g, "photo", "Aucune photo", "Touche l'appareil photo pour prendre la première.", y + h / 2);
                else {
                    Ui.small(g, n + (n > 1 ? " éléments" : " élément"), x + 9, top - 2, w - 20, Ui.sub());
                    top += 9;
                }
                scroll = Math.max(0, Math.min(scroll, (n + 2) / 3 * ((w - 2) / 3) + 12 - (y + h - top)));
                grid(this, os, g, x, top, w, y + h - top, scroll, p -> {
                    pid = p;
                    page = "view";
                });
            }
        }
    }

    /** Grille de miniatures (les plus récentes en premier). */
    public static void grid(App app, PhoneScreen os, GuiGraphics g, int gx, int gy, int gw, int gh, int scroll, LongConsumer click) {
        long[] gal = ClientPhone.gallery;
        int cols = 3, cell = (gw - 2) / cols;
        os.pushClip(g, gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < gal.length; i++) {
            long p = gal[gal.length - 1 - i];
            int cx = gx + 1 + (i % cols) * cell, cy = gy + (i / cols) * cell - scroll;
            if (cy + cell < gy || cy > gy + gh) continue;
            var ph = PhotoCache.get(p);
            if (ph != null) {
                // recadrage carré au centre
                int side = Math.min(ph.w(), ph.h());
                g.blit(ph.tex(), cx, cy, cell - 1, cell - 1, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
            } else {
                g.fill(cx, cy, cx + cell - 1, cy + cell - 1, Ui.field());
                spinner(g, cx + cell / 2f, cy + cell / 2f, 5, Ui.GRAY);
            }
            if (com.minephone.client.VideoCache.isVideo(p)) {
                Ui.circle(g, cx + cell / 2, cy + cell / 2, 8, 0xA0000000);
                Icons.draw(g, "play", cx + cell / 2f + 0.5f, cy + cell / 2f, 9, 0xFFFFFFFF);
            }
            os.hit(cx, cy, cell - 1, cell - 1, () -> click.accept(p));
        }
        os.popClip(g);
    }

    /** Affiche une photo entière, centrée. */
    static void fit(GuiGraphics g, long pid, int fx, int fy, int fw, int fh) {
        var p = com.minephone.client.VideoCache.isVideo(pid) ? com.minephone.client.VideoCache.frame(pid) : PhotoCache.get(pid);
        if (p == null) {
            spinner(g, fx + fw / 2f, fy + fh / 2f - 12, 7, Ui.GRAY);
            Ui.fit(g, com.minephone.client.VideoCache.isVideo(pid) && !com.minephone.client.VideoCache.missing(pid)
                    ? "Chargement " + Math.round(com.minephone.client.VideoCache.progress(pid) * 100) + " %" : "Chargement…", fx + fw / 2f, fy + fh / 2f + 4, fw - 8, 1f, Ui.GRAY, true);
            return;
        }
        float s = Math.min(fw / (float) p.w(), fh / (float) p.h());
        int dw = (int) (p.w() * s), dh = (int) (p.h() * s);
        g.blit(p.tex(), fx + (fw - dw) / 2, fy + (fh - dh) / 2, dw, dh, 0, 0, p.w(), p.h(), p.w(), p.h());
        if (com.minephone.client.VideoCache.isVideo(pid) && com.minephone.client.VideoCache.progress(pid) < 1) {
            float pr = com.minephone.client.VideoCache.progress(pid);
            String m = com.minephone.client.VideoCache.missing(pid) ? "Vidéo introuvable" : "Chargement " + Math.round(pr * 100) + " %";
            Ui.roundRect(g, fx + fw / 2 - 40, fy + fh / 2 - 8, 80, 16, 8, 0xA0000000);
            Ui.fit(g, m, fx + fw / 2f, fy + fh / 2f - 4, 74, Ui.SMALL, 0xFFFFFFFF, true);
        }
    }

    private void renderView(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (com.minephone.client.VideoCache.isVideo(pid)) {
            com.minephone.client.VideoCache.play(pid);
        }
        if (PhoneScreen.landscape) {
            fit(g, pid, x, y, w, h);
            Ui.circle(g, x + 14, y + 14, 9, 0xB0303035);
            Icons.draw(g, "left", x + 13.5f, y + 14, 10, 0xFFFFFFFF);
            os.hit(x + 4, y + 4, 20, 20, () -> page = "grid");
            return;
        }
        fit(g, pid, x, y + TOP + 20, w, h - TOP - 98);
        Icons.draw(g, "left", x + 8, y + TOP + 9, 10, 0xFFFFFFFF);
        Ui.small(g, "Photos", x + 15, y + TOP + 6, 50, 0xFFFFFFFF);
        os.hit(x, y + TOP, 60, 16, () -> page = "grid");
        int bw = (w - 20) / 3, by = y + h - 44, bg = 0xFF1F1F22, fg = 0xFFF2F2F7;
        // Envoi vers un ordinateur du même Wi-Fi
        tile(g, "doc", "Imprimer", x + 10 + bw, by, bw, 30, bg, fg,
                () -> com.minephone.client.ClientWifi.print(0, "photo", "Photo", "", pid));
        tile(g, "download", "Vers le PC", x + 6, by, bw, 30, bg, fg, () -> {
            if (!ClientPhone.wifiConnected()) {
                ClientPhone.notify("photos", "Photos", "Connecte-toi au Wi-Fi d'une box (Réglages › Wi-Fi)");
                return;
            }
            com.minephone.client.ClientWifi.pcs.clear();
            CompoundTag t = new CompoundTag();
            t.putLong("box", ClientPhone.settings().getLong("wifiBox"));
            com.minephone.client.ClientWifi.send("wifi_pcs", t);
            page = "topc";
        });
        tile(g, "send", "Partager", x + 6, by - 34, bw * 3 / 2 + 2, 30, bg, fg, () -> page = "share");
        tile(g, "wallpaper", "Fond d'écran", x + 12 + bw * 3 / 2, by - 34, bw * 3 / 2 + 2, 30, bg, fg, () -> {
            ClientPhone.settings().putLong("wallPhoto", pid);
            ClientPhone.saveSettings();
            ClientPhone.notify("photos", "Photos", "Fond d'écran défini");
        });
        tile(g, "trash", "Supprimer", x + 14 + bw * 2, by, bw, 30, bg, 0xFFFF6961, () -> {
            CompoundTag t = ClientPhone.action("photo_del");
            t.putLong("pid", pid);
            Net.toServer(t);
            page = "grid";
        });
    }

    private void renderToPc(GuiGraphics g) {
        navBar(g, "Envoyer au PC", "Retour", () -> page = "view", null, null);
        int ry = y + TOP + 26;
        sectionTitle(g, "Réseau « " + ClientPhone.settings().getString("wifiSsid") + " »", ry);
        ry += 11;
        var list = com.minephone.client.ClientWifi.pcs;
        if (list.isEmpty()) {
            empty(g, "wifi", "Aucun ordinateur", "Connecte le PC au même Wi-Fi (Paramètres › Réseau et Internet).", y + h / 2);
        }
        for (CompoundTag pc : list) {
            long to = pc.getLong("pos");
            listRow(g, ry, 0, Ui.GRAY, "doc", pc.getString("name"), null, true, 0, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("box", ClientPhone.settings().getLong("wifiBox"));
                t.putLong("to", to);
                t.putLong("pid", pid);
                com.minephone.client.ClientWifi.send("wifi_share", t);
                page = "view";
            });
            ry += ROW;
        }
    }

    private void renderShare(GuiGraphics g) {
        navBar(g, "Envoyer à", "Retour", () -> page = "view", null, null);
        Set<String> nums = new LinkedHashSet<>();
        for (int i = ClientPhone.msgs.size() - 1; i >= 0; i--) {
            CompoundTag m = ClientPhone.msgs.get(i);
            nums.add(m.getString("f").equals(ClientPhone.number) ? m.getString("t") : m.getString("f"));
        }
        nums.addAll(ClientPhone.contacts.getAllKeys());
        nums.remove(ClientPhone.number);
        int ry = y + TOP + 24;
        for (String n : nums) {
            MessagesApp.contactAvatar(g, n, ClientPhone.name(n), x + 10, ry, 18);
            Ui.label(g, ClientPhone.name(n), x + 35, ry + 6, w - 44, Ui.fg());
            g.fill(x + 35, ry + 21, x + w, ry + 22, Ui.sep());
            os.hit(x, ry - 2, w, 22, () -> {
                CompoundTag t = ClientPhone.action("send_msg");
                t.putString("to", n);
                t.putString("type", "photo");
                t.putLong("pid", pid);
                Net.toServer(t);
                os.launch("messages", "conv:" + n);
            });
            ry += 24;
            if (ry > y + h - 20) break;
        }
        if (nums.isEmpty()) empty(g, "people", "Aucun contact", null, y + h / 2);
    }

    @Override
    public boolean landscapeOk() {
        return page.equals("view");
    }

    @Override
    public boolean lightStatus() {
        return page.equals("view") || Ui.dark();
    }
}
