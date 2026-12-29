package com.minephone.immo.client;

import com.cinematv.client.gui.MonitorScreen;
import com.cinematv.client.vue.VueClient;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Sonnette : l'image de la caméra, le bouton qui ouvre la porte et les dernières visites. */
public class SonnetteApp extends App {
    private static final int BLEU = 0xFF2563EB;
    private static ListTag sonnettes = new ListTag();
    private static boolean recu;
    private int i, scroll, tics;

    public static void recoit(CompoundTag t) {
        sonnettes = t.getList("l", Tag.TAG_COMPOUND);
        recu = true;
    }

    @Override
    public void open(String arg) {
        Net.toServer(ClientPhone.action("sonnette_sync"));
        // celle où l'on vient de sonner
        long mieux = 0;
        for (int k = 0; k < sonnettes.size(); k++) {
            long ts = sonnettes.getCompound(k).getList("visites", Tag.TAG_COMPOUND).getCompound(0).getLong("ts");
            if (ts > mieux) {
                mieux = ts;
                i = k;
            }
        }
    }

    @Override
    public void tick() {
        if (++tics % 20 == 0) Net.toServer(ClientPhone.action("sonnette_sync"));
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private static void envoie(String a, CompoundTag s) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong("id", s.getLong("id"));
        t.putLong("p", s.getLong("p"));
        Net.toServer(t);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        largeTitle(g, "Sonnette", y + TOP + 7);
        if (sonnettes.isEmpty()) {
            if (recu) empty(g, "home", "Aucune sonnette", "Pose une sonnette à côté de ta porte et appuie dessus une fois.", y + h / 2);
            else loading(g, "Connexion…", y + h / 2, Ui.sub());
            return;
        }
        i = Math.min(i, sonnettes.size() - 1);
        CompoundTag s = sonnettes.getCompound(i);
        int top = y + TOP + 28, bottom = y + h - 10;
        os.pushClip(g, x, top, x + w, bottom);
        int cy = top + 2 - scroll;
        if (sonnettes.size() > 1) {
            button(g, s.getString("nom") + " (" + (i + 1) + " / " + sonnettes.size() + ")", x + 8, cy, w - 16, 16, Ui.GRAY, () -> i = (i + 1) % sonnettes.size());
            cy += 21;
        } else {
            Ui.small(g, s.getString("nom"), x + 12, cy, w - 24, Ui.sub());
            cy += 11;
        }
        int ih = (w - 12) * 9 / 16;
        MonitorScreen.image(g, VueClient.image(VueClient.Source.sonnette(s.getLong("id")), s.getString("dim"), BlockPos.of(s.getLong("p")), true), x + 6, cy, w - 12, ih);
        cy += ih + 6;
        String porte = s.getString("porte");
        boolean ouverte = s.getBoolean("ouverte");
        button(g, porte.isEmpty() ? "Aucune porte à côté" : ouverte ? "Fermer" : "Ouvrir", x + 8, cy, w - 16, 22, porte.isEmpty() ? Ui.GRAY : ouverte ? Ui.RED : Ui.GREEN, () -> {
            if (!porte.isEmpty()) envoie("sonnette_ouvre", s);
        });
        cy += 27;
        if (!porte.isEmpty()) {
            listRow(g, cy, scroll, BLEU, "home", "Porte", porte, true, 0, () -> envoie("sonnette_porte", s));
            cy += ROW + 6;
        }
        sectionTitle(g, "Dernières visites", cy);
        cy += 12;
        ListTag v = s.getList("visites", Tag.TAG_COMPOUND);
        if (v.isEmpty()) {
            Ui.small(g, "Personne pour l'instant", x + 12, cy + 2, w - 24, Ui.sub());
            cy += 14;
        }
        for (int k = 0; k < v.size(); k++) {
            CompoundTag c = v.getCompound(k);
            Ui.roundRect(g, x + 8, cy, w - 16, 18, 7, Ui.card());
            Ui.label(g, c.getString("n"), x + 14, cy + 5, w / 2, Ui.fg());
            String q = Ui.when(c.getLong("ts"));
            int qw = (int) Math.ceil(font.width(q) * Ui.snap(g, Ui.SMALL));
            Ui.small(g, q, x + w - 14 - qw, cy + 6, qw + 2, Ui.sub());
            cy += 21;
        }
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, cy + scroll - bottom + 4));
    }
}
