package com.minephone.client;

import com.cinematv.client.BrowserManager;
import com.cinematv.client.BrowserTexture;
import com.minephone.MinePhone;
import com.minephone.client.gui.apps.BrowserApp;
import com.minephone.client.web.WebBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Clip du morceau que joue une voiture, pour ses écrans arrière. Rien n'est ouvert en plus : l'image est prise dans la page qui joue déjà
 * le son (YouTube Music chez le conducteur, YouTube chez les passagers), donc les deux sont toujours calés.
 */
public final class Clip {
    /** @param forme largeur sur hauteur */
    public record Image(ResourceLocation tex, float forme) {}

    private static final class Toile {
        WebBrowser page;
        ResourceLocation tex;
        long demande;
    }

    private static final Map<String, Toile> TOILES = new HashMap<>();
    private static int compteur;

    /** La vidéo est voulue seule (voir feed.js), et sans publicité quand on peut la passer. */
    private static final String JS = "(()=>{if(window.__mmV)__mmV.any=Date.now();var k=document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');if(k)k.click()})()";
    private static String bascule;
    private static long basculeAt;

    private Clip() {}

    /** Conducteur d'une voiture à écran arrière : le morceau passe à son clip, pour lui comme pour ses passagers. À appeler à chaque tick. */
    public static void clips(String id) {
        long now = System.currentTimeMillis();
        if (now - basculeAt < 1500 || ClientBt.connected == null || !ClientBt.connectedId.equals(id)) return;
        basculeAt = now;
        WebBrowser page = ClientBt.page(id);
        if (page == null || page.getURL() == null || !page.getURL().contains("music.youtube.com")) return;
        if (bascule == null) try (var in = Clip.class.getResourceAsStream("/assets/multimedia/web/clip.js")) {
            bascule = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Clips : script illisible", e);
            bascule = "";
        }
        page.executeJavaScript(bascule, "", 0);
    }

    /** À appeler à chaque image tant que l'écran est visible. Null : pas de clip en cours. */
    public static Image de(String id) {
        WebBrowser page = ClientBt.page(id);
        Toile t = TOILES.get(id);
        if (t != null && t.page != page) {
            Minecraft.getInstance().getTextureManager().release(t.tex);
            TOILES.remove(id);
            t = null;
        }
        if (page == null || page == BrowserApp.currentBrowser()) return null; // l'appli du téléphone est ouverte : la page est à elle
        if (t == null) {
            t = new Toile();
            t.page = page;
            t.tex = new ResourceLocation(MinePhone.MODID, "dynamic/clip/" + compteur++);
            Minecraft.getInstance().getTextureManager().register(t.tex, new BrowserTexture(page.getRenderer()));
            TOILES.put(id, t);
        }
        long now = System.currentTimeMillis();
        if (now - t.demande > 1000) {
            t.demande = now;
            if (!ClientBt.connectedId.equals(id)) { // page d'auditeur, à personne d'autre
                page.resize(640, 360);
                page.executeJavaScript(String.format(Locale.ROOT, BrowserManager.CLEAN_JS, true), "", 0);
            }
            page.executeJavaScript(JS, "", 0);
        }
        if (!page.videoWithin(700)) return null;
        WebBrowser.Renderer r = page.getRenderer();
        return new Image(t.tex, (float) r.width() / Math.max(1, r.height()));
    }
}
