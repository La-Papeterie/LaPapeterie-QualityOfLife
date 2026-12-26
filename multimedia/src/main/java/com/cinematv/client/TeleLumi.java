package com.cinematv.client;

import com.cinematv.Tnt;
import com.cinematv.block.ScreenBlockEntity;
import com.minephone.client.Cast;
import com.minephone.client.Lumi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Lumi commande la télé la plus proche : chaînes, applis, volume, marche et arrêt. */
final class TeleLumi {
    private TeleLumi() {}

    static void init() {
        Lumi.module(TeleLumi::ordre, () -> {
            List<String> l = new ArrayList<>(List.of("allume la télé", "éteins la télé", "sur la télé", "la chaîne", "mets la", "chaîne suivante", "chaîne précédente", "monte le son de la télé", "baisse le son de la télé", "coupe le son de la télé", "lance youtube sur la télé", "lance papeflix sur la télé",
                    "lance twitch sur la télé", "mets la télé en pause", "mets la une", "mets la deux", "mets la trois", "mets la quatre", "mets la cinq", "mets la six", "mets la sept", "mets arte", "mets france info", "mets l'équipe", "ouvre m6 plus", "ouvre tf1 plus", "ouvre france tv"));
            return l;
        });
    }

    private static boolean ordre(String c) {
        Tnt.Ordre o = Tnt.ordre(c);
        if (o == null || o.quoi().equals("eteins") && Cast.castingTo != 0) return false; // une diffusion en cours s'arrête par sa propre commande
        var mc = Minecraft.getInstance();
        ScreenBlockEntity tv = mc.player == null ? null : ClientHooks.nearestScreen(mc.player.blockPosition());
        if (tv == null) {
            Lumi.dis("Je ne vois aucune télé près de toi.");
            return true;
        }
        if (tv.sansCourant()) {
            Lumi.dis("La télé n'a pas de courant.");
            return true;
        }
        String url = tv.getUrl();
        int vol = tv.getVolume();
        boolean on = true;
        switch (o.quoi()) {
            case "url" -> {
                if (Tnt.de(o.url()) != null && o.url().equals(url) && tv.isPowered()) {
                    TntVue.relance(tv.getBlockPos());
                    Lumi.dis(o.dit());
                    return true;
                }
                url = o.url();
            }
            case "allume" -> url = "tvos:";
            case "eteins" -> on = false;
            case "pas" -> url = "tnt:" + Tnt.voisine(Tnt.de(url), o.valeur()).numero();
            case "volume" -> vol += o.valeur();
            case "son" -> vol = o.valeur();
            case "muet" -> vol = 0;
            case "pause" -> {
                var e = tv.isPowered() ? BrowserManager.get().browser(tv.getBlockPos(), 0) : null;
                if (e != null) e.browser.executeJavaScript(BrowserManager.TOGGLE_JS, e.browser.getURL(), 0);
            }
            default -> {}
        }
        if (!tv.isPowered() && List.of("volume", "son", "muet", "pause").contains(o.quoi())) {
            Lumi.dis("La télé est éteinte.");
            return true;
        }
        if (!o.quoi().equals("pause")) ClientHooks.send(tv, url, tv.getWidth(), tv.getHeight(), Math.max(0, Math.min(100, vol)), on);
        Lumi.dis(o.dit());
        return true;
    }
}
