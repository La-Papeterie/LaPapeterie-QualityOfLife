package com.cinematv.client;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.client.audio.Wave;
import com.minephone.client.web.WebBrowser;
import net.minecraft.core.BlockPos;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lien entre la table DJ et la page de chaque platine, chez le DJ : position dans le morceau, titre, repères,
 * vitesse fine et calage sur l'autre platine. Rien n'est envoyé au serveur.
 */
public final class DeckLink {
    private static final Map<BrowserManager.Key, Deck> DECKS = new ConcurrentHashMap<>();
    /** Repères d'un morceau : gardés tant que le jeu tourne, même si la table est fermée ou le morceau rechargé. */
    private static final Map<String, double[]> CUES = new ConcurrentHashMap<>();

    /** Une platine. Position envoyée 10 fois par seconde par la page, calculée entre deux. */
    public static final class Deck {
        volatile double t, rate = 1;
        volatile long at;
        public volatile double dur, loopStart = -1, loopLen;
        public volatile boolean paused = true;
        public volatile String key = "", title = "";
        public final Wave wave = new Wave();
        /** Repères 1 à 4 puis point CUE (s), -1 = libre. */
        public volatile double[] cues = {-1, -1, -1, -1, 0};
        /** Vitesse exacte quand elle n'est pas un pourcentage entier, 0 sinon ; poussée passagère (nudge ou calage). */
        double fine, bend;
        /** Dernier réglage de vitesse ici, et moment jusqu'auquel la position donnée par la page est en retard. */
        long pitched;
        volatile long quiet;
        public boolean sync;
        /** Tempo mesuré, tant que le DJ ne l'a pas réglé lui-même. */
        public boolean auto = true;
        public double bpm, beat = -1;

        /** La page a répondu il y a peu. */
        public boolean live() { return System.currentTimeMillis() - at < 1500; }

        public double now() {
            double x = t;
            if (!paused && live()) x += (System.currentTimeMillis() - at) / 1000.0 * rate;
            if (loopStart >= 0 && loopLen > 0 && x > loopStart + loopLen && t <= loopStart + loopLen) x = loopStart + (x - loopStart) % loopLen;
            return dur > 0 ? Math.min(x, dur) : x;
        }

        /** Position entre deux temps (0 à 1), ou -1. */
        double phase() {
            if (beat < 0 || bpm <= 0) return -1;
            double p = (now() - beat) * bpm / 60;
            return p - Math.floor(p);
        }
    }

    public static Deck of(BlockPos booth, int deck) {
        return DECKS.computeIfAbsent(new BrowserManager.Key(booth.immutable(), deck + 1), k -> new Deck());
    }

    /** Null si ce joueur n'est pas le DJ de cette platine. */
    public static Deck peek(BrowserManager.Key key) { return DECKS.get(key); }

    static void clear() { DECKS.clear(); }

    // ------------------------------------------------------------------ page -> jeu

    private static final String REPORT_JS = """
            (function(){
              if (window.__djT) return;
              window.__djT = setInterval(function(){
                if (!window.__mmMsg) return;
                var m = [...document.querySelectorAll('video,audio')].find(function(x){return x.duration>0;});
                if (!m) return;
                var L = window.__ctvLoop, ad = document.querySelector('.ad-showing') ? 'ad' : '';
                var id = new URLSearchParams(location.search).get('v') || location.pathname;
                var md = navigator.mediaSession && navigator.mediaSession.metadata;
                var title = md && md.title ? (md.artist ? md.artist + ' - ' : '') + md.title : document.title;
                __mmMsg(['dj', m.currentTime, isFinite(m.duration) ? m.duration : 0, m.paused ? 1 : 0, m.playbackRate, Date.now(),
                  L && L.on && L.s != null ? L.s : -1, L ? L.len : 0, ad + id + '~' + (isFinite(m.duration) ? Math.round(m.duration) : 0), title].join('|'));
              }, 100);
            })();
            """;

    /** Message d'une page (elle peut venir de n'importe quel site : tout est vérifié). Appelé sur le fil réseau. */
    static void report(BrowserManager.Key k, String m) {
        String[] c = m.length() > 2000 ? new String[0] : m.split("\\|", 10);
        if (c.length != 10 || !c[0].equals("dj")) return;
        Deck d = DECKS.get(k);
        if (d == null) return;
        double[] v = new double[7];
        try {
            for (int i = 0; i < 7; i++) if (!Double.isFinite(v[i] = Double.parseDouble(c[i + 1]))) return;
        } catch (NumberFormatException e) {
            return;
        }
        if (!c[8].equals(d.key)) {
            d.key = c[8];
            d.wave.clear();
            d.bpm = 0;
            d.beat = -1;
            d.auto = true;
            if (CUES.size() > 500) CUES.clear();
            d.cues = CUES.computeIfAbsent(c[8], x -> new double[]{-1, -1, -1, -1, 0});
        }
        String s = c[9].replaceAll("\\p{Cntrl}|^\\(\\d+\\) | - YouTube( Music)?$", "").trim();
        d.title = s.length() > 120 ? s.substring(0, 120) : s;
        d.dur = Math.max(0, v[1]);
        d.rate = Math.max(0.05, Math.min(4, v[3]));
        d.loopStart = v[5];
        d.loopLen = v[6];
        long now = System.currentTimeMillis();
        if (now < d.quiet) return;
        d.paused = v[2] != 0;
        d.t = Math.max(0, v[0]);
        d.at = Math.min(now, (long) v[4]);
    }

    // ------------------------------------------------------------------ jeu -> page

    private static final String M = "var m=[...document.querySelectorAll('video,audio')].find(function(x){return x.duration>0;})||document.querySelector('video,audio');";

    static void js(BlockPos booth, int deck, String body) {
        BrowserManager.Entry e = BrowserManager.get().getDeck(booth, deck);
        if (e != null) e.browser.executeJavaScript("(function(){" + M + "if(!m)return;" + body + "})();", e.browser.getURL(), 0);
    }

    /** Va à une position. {@code play} : 1 lire, 0 mettre en pause, -1 ne rien changer. */
    public static void seek(BlockPos booth, int deck, double t, int play) {
        Deck d = of(booth, deck);
        t = Math.max(0, d.dur > 0 ? Math.min(t, d.dur - 0.05) : t);
        js(booth, deck, String.format(Locale.ROOT, "m.currentTime=%.3f;", t)
                + (play == 1 ? "var r=m.play();if(r&&r.catch)r.catch(function(){});" : play == 0 ? "m.pause();" : ""));
        d.t = t; // affichage immédiat, avant la réponse de la page
        d.at = System.currentTimeMillis();
        d.quiet = d.at + 250;
        if (play >= 0) d.paused = play == 0;
    }

    /** Lecture ou pause, sans saut : le son ne hoquette pas. */
    public static void toggle(BlockPos booth, int deck) {
        Deck d = of(booth, deck);
        boolean play = d.paused;
        d.t = d.now();
        d.at = System.currentTimeMillis();
        d.quiet = d.at + 250;
        d.paused = !play;
        js(booth, deck, play ? "var r=m.play();if(r&&r.catch)r.catch(function(){});" : "m.pause();");
    }

    // ------------------------------------------------------------------ vitesse

    /** Vitesse à appliquer à la page : réglage de la table, plus fin chez le DJ, plus la poussée en cours. */
    static double rate(ClubDeviceBlockEntity.DeckHost h) {
        Deck d = DECKS.get(new BrowserManager.Key(h.hostPos(), h.slot()));
        if (d == null) return h.fxSpeed() / 100.0;
        if (Math.round(d.fine * 100) != h.fxSpeed() && System.currentTimeMillis() - d.pitched > 1500) d.fine = 0; // changée ailleurs
        return base(h, d) * (1 + d.bend);
    }

    private static double base(ClubDeviceBlockEntity.DeckHost h, Deck d) { return d.fine > 0 ? d.fine : h.fxSpeed() / 100.0; }

    /** Vitesse réglée (sans la poussée), en pour mille. */
    public static double pitch(ClubDeviceBlockEntity b, int deck) {
        return base(b.decks[deck], of(b.getBlockPos(), deck)) * 1000;
    }

    public static void pitch(ClubDeviceBlockEntity b, int deck, double permille) {
        Deck d = of(b.getBlockPos(), deck);
        d.fine = Math.max(840, Math.min(1160, permille)) / 1000;
        d.pitched = System.currentTimeMillis();
        b.deckSpeed[deck] = (int) Math.round(d.fine * 100);
        apply(b, deck);
    }

    public static void bend(ClubDeviceBlockEntity b, int deck, double v) {
        Deck d = of(b.getBlockPos(), deck);
        if (Math.abs(d.bend - v) < 0.002 && v != 0 || d.bend == v) return;
        d.bend = v;
        apply(b, deck);
    }

    private static void apply(ClubDeviceBlockEntity b, int deck) {
        js(b.getBlockPos(), deck, String.format(Locale.ROOT, "m.preservesPitch=false;m.playbackRate=%.4f;", rate(b.decks[deck])));
    }

    /** Rapport qui amène {@code from} au tempo de {@code to}, au double ou à la moitié près. */
    static double ratio(double to, double from) {
        double r = to / from;
        while (r > 1.42) r /= 2;
        while (r < 0.71) r *= 2;
        return r;
    }

    /** Écart entre deux positions de temps, en temps (-0,5 à 0,5). */
    static double gap(double to, double from) {
        double e = to - from;
        return e - Math.round(e);
    }

    /** Pendant que la table est ouverte, 10 fois par seconde. Rend le tempo mesuré à enregistrer (x10), ou 0. */
    public static int tick(ClubDeviceBlockEntity b, int deck, int n) {
        Deck d = of(b.getBlockPos(), deck);
        int save = 0;
        if (deck < 2 && n % 15 == deck * 7 && !d.paused && d.live()) {
            if (d.auto) {
                double heard = d.wave.bpm();
                if (heard > 0) {
                    double own = heard / Math.max(0.5, d.rate);
                    d.bpm = d.bpm > 0 && Math.abs(own - d.bpm) < 1 ? d.bpm + (own - d.bpm) * 0.3 : own;
                    int v = (int) Math.round(d.bpm * 10);
                    if (Math.abs(v - b.deckBpm[deck]) >= 2) save = v;
                }
            }
            if (d.bpm > 0) d.beat = d.wave.beat(d.now(), d.bpm);
        }
        if (d.sync && deck < 2) {
            Deck o = of(b.getBlockPos(), 1 - deck);
            if (d.bpm <= 0 || o.bpm <= 0 || d.paused || o.paused) bend(b, deck, 0);
            else {
                double r = ratio(o.bpm * pitch(b, 1 - deck) / 1000, d.bpm) * 1000;
                if (r >= 840 && r <= 1160 && Math.abs(r - pitch(b, deck)) > 0.3) pitch(b, deck, r);
                double a = d.phase(), c = o.phase(), e = a < 0 || c < 0 || o.bend != 0 ? 0 : gap(c, a);
                bend(b, deck, Math.abs(e) < 0.03 ? 0 : Math.max(-0.06, Math.min(0.06, e * 0.4)));
            }
        }
        return save;
    }

    /** Réglé à la main : la mesure automatique s'arrête pour ce morceau. */
    public static void manual(BlockPos booth, int deck, int bpm10) {
        Deck d = of(booth, deck);
        d.auto = false;
        d.bpm = bpm10 / 10.0;
        d.beat = d.wave.beat(d.now(), d.bpm);
    }

    static void install(WebBrowser b) { b.executeJavaScript(REPORT_JS, b.getURL(), 0); }

    private DeckLink() {}
}
