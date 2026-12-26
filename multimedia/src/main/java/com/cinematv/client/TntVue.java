package com.cinematv.client;

import com.cinematv.CinemaTV;
import com.cinematv.Tnt;
import com.cinematv.block.ScreenBlockEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.cinematv.client.gui.BrowserControlScreen;
import com.cinematv.client.gui.RemoteScreen;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Télé réglée sur une chaîne : une fois par seconde, un script sur la page du direct (tvos/tnt.js) refuse les cookies quand c'est gratuit,
 * lance la lecture, met la vidéo en plein écran et affiche le bandeau de la chaîne.
 */
public final class TntVue {
    private static String script;
    /** Pages où l'on se connecte ou s'inscrit (auth.m6.fr/connexion, tf1.fr/compte/…, connexion par Google ou Apple). */
    private static final Pattern CONNEXION = Pattern.compile("//(auth|login|accounts|appleid|compte|connect)\\.|/(connexion|inscription|login|signup|compte|mot-de-passe)");

    private TntVue() {}

    private static String script() {
        if (script == null) try (var in = TntVue.class.getResourceAsStream("/assets/multimedia/tvos/tnt.js")) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            CinemaTV.LOGGER.warn("TNT : {}", e.toString());
            script = "";
        }
        return script;
    }

    /** Chaînes et plateformes pour la page d'accueil de la télé. */
    static String json() {
        JsonArray l = new JsonArray();
        for (Tnt.Chaine c : Tnt.CHAINES) {
            JsonObject o = new JsonObject();
            o.addProperty("n", c.numero());
            o.addProperty("t", c.nom());
            o.addProperty("c", String.format("#%06x", c.couleur()));
            o.addProperty("k", c.compte());
            l.add(o);
        }
        return l.toString();
    }

    /** Ce que fait la télé d'une chaîne qui demande un compte : page de connexion une fois, puis retour au direct. */
    private static final class Etat {
        String chaine = "";
        boolean envoye, connexion, vue, clavier;
        int attente;
    }

    private static final Map<BrowserManager.Entry, Etat> ETATS = new WeakHashMap<>();

    static void poll(BrowserManager.Entry e, ScreenBlockEntity s) {
        Tnt.Chaine c = Tnt.de(s.getUrl());
        if (c == null) return;
        Etat t = ETATS.computeIfAbsent(e, k -> new Etat());
        if (!t.chaine.equals(s.getUrl())) {
            t.chaine = s.getUrl();
            t.envoye = t.connexion = t.vue = t.clavier = false;
        }
        Tnt.Service v = c.service();
        if (t.connexion) {
            String u = e.browser.getURL();
            boolean ici = u == null || CONNEXION.matcher(u.split("[?#]")[0]).find();
            t.vue |= ici;
            // Connecté, le site quitte de lui-même sa page de connexion : on lui laisse deux secondes pour l'enregistrer.
            if (!t.vue || ici) t.attente = 0;
            else if (++t.attente >= 2) {
                t.connexion = false;
                e.browser.loadURL(c.url());
                if (Minecraft.getInstance().screen instanceof BrowserControlScreen b) b.onClose();
            }
            return;
        }
        JsonObject o = new JsonObject();
        o.addProperty("n", c.numero());
        o.addProperty("t", c.nom());
        o.addProperty("k", c.compte());
        o.addProperty("s", v == null ? "" : v.nom());
        o.addProperty("r", v == null || !v.nom().equals("M6+") && !v.nom().equals("TF1+")); // eux n'ouvrent pas le direct si on refuse
        o.addProperty("j", e.browser.framePlays()); // lecteur inclus d'un autre site : le script ne voit pas dedans
        e.browser.evaluate(script().replace("__CHAINE__", o.toString()), r -> {
            if (r == null || !r.startsWith("{")) return;
            JsonObject a = JsonParser.parseString(r).getAsJsonObject();
            // Un clic au centre du lecteur : seul un vrai clic autorise la lecture sur certains sites.
            if (a.has("c") && a.get("c").isJsonArray()) {
                int x = a.getAsJsonArray("c").get(0).getAsInt(), y = a.getAsJsonArray("c").get(1).getAsInt();
                e.browser.sendMouseMove(x, y);
                e.browser.sendMousePress(x, y, 0);
                e.browser.sendMouseRelease(x, y, 0);
            }
            String m = a.has("m") ? a.get("m").getAsString() : "";
            if (!m.isEmpty()) Minecraft.getInstance().execute(() -> manque(e, s, c, t, m));
        });
    }

    /** La chaîne déjà affichée est redemandée : on repart de zéro, sur le direct. */
    public static void relance(BlockPos tv) {
        BrowserManager.Entry e = BrowserManager.get().browser(tv, 0);
        Tnt.Chaine c = e == null ? null : Tnt.de(e.loadedUrl);
        if (c == null) return;
        ETATS.remove(e);
        e.browser.loadURL(c.url());
    }

    private static void manque(BrowserManager.Entry e, ScreenBlockEntity s, Tnt.Chaine c, Etat t, String m) {
        if (!t.chaine.equals(s.getUrl()) || t.connexion) return;
        if (!t.envoye) {
            t.envoye = true;
            Tnt.Service v = c.service();
            if (v != null && !v.connexion().isEmpty()) {
                t.connexion = true;
                t.vue = false;
                e.browser.loadURL(v.connexion());
            }
        }
        // Télécommande en main : le clavier et la souris s'ouvrent tout seuls, une fois par chaîne pour laisser zapper. Sinon le bandeau le demande.
        var mc = Minecraft.getInstance();
        if (t.clavier || !(mc.screen instanceof RemoteScreen)) return;
        t.clavier = true;
        mc.setScreen(new BrowserControlScreen(mc.screen, s, true));
    }
}
