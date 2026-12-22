package com.cinematv.client.gui;

import com.cinematv.block.SoundFx;
import com.cinematv.client.DeckLink;
import com.cinematv.client.audio.Wave;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dessin de la table DJ et de ses commandes, sans classe de Minecraft : {@link DjScreen} remplit {@link Model} et reçoit
 * les gestes par {@link Host}. Mesures pour un écran de 1600 x 900, agrandies ensuite à la taille de la fenêtre.
 */
public final class DjView {
    public enum P { TRIM, HI, MID, LOW, FILTER, ECHO, REVERB, VOL, PITCH, CROSS, SMOKE, RANGE, UV, PHONES, BLEND }

    public enum A { PLAY, CUE, CUE_ZERO, BACK, NEXT, SWAP, LOOP, LOOP_IN, LOOP_HALF, LOOP_DOUBLE, LOOP_RESTART, SYNC, TAP, BPM_UP, BPM_DOWN, BPM_AUTO,
        HOTCUE, HOTCUE_CLEAR, SAMPLE, ECHO_TIME, SITE, FIND, SEARCH, CLEAN, SCREEN, ZOOM, RADIO, FX, STROBE, LOGIN, CLOSE, CUE_EAR, ONE_EAR }

    /** Ce que la table demande au jeu. */
    public interface Host {
        void set(int deck, P p, int v);
        void act(A a, int deck, int i);
        /** Va à une position du morceau (s). */
        void seek(int deck, double t);
        /** Main sur le plateau : 0 = posée, 1 = tourne de dt secondes de morceau, 2 = levée. */
        void scratch(int deck, int phase, double dt);
        /** Pousse ou freine le morceau tant que la valeur n'est pas 0. */
        void bend(int deck, double v);
        boolean fine();
    }

    public static final class Deck {
        public DeckLink.Deck link;
        public SoundFx fx;
        public int volume, bpm10;
        public double pitch = 1000;
        public boolean loop, clean, onScreen;
        public String loopName = "4", echoName = "1", message, search = "";
        public String[] sites = {};
        public float vu;
        public Object tex;
        /** 0 = rien, 1 = connexion en cours dans la fenêtre à part, 2 = proposer de l'ouvrir. */
        public int login;
        public int caret = -1;
    }

    public static final class Model {
        public final Deck[] d = {new Deck(), new Deck(), new Deck()};
        public int cross, smoke, range, uv, left, zoom = -1, radio = -1, active = -1;
        public boolean strobe;
        /** Casque : platines écoutées, une seule oreille, volume et mélange avec la salle. */
        public final boolean[] ear = new boolean[2];
        public boolean one = true;
        public int phones = 80, blend;
        public String[] radios = {}, samples = {};
        public String clock = "";
    }

    private interface Act {
        void press(int button, float x, float y);
        default void drag(float x, float y) {}
        default void release() {}
        default void scroll(int s) {}
    }

    private record Hit(float x, float y, float w, float h, String help, Act act) {}

    static final int[] COL = {0xFF2F9BFF, 0xFFFF6B35, 0xFF4CC26A};
    private static final int[][] BAND = {{0xFF1557A8, 0xFF3FA9FF, 0xFFEAF6FF}, {0xFFA63A12, 0xFFFF8B4F, 0xFFFFF1E8}, {0xFF1F7A3A, 0xFF62D684, 0xFFEFFFF3}};
    private static final int TXT = 0xFFE9EBEE, DIM = 0xFF8D939D, OFF = 0xFF565C66, PANEL = 0xFF16181C, EDGE = 0xFF24272D, WELL = 0xFF0A0B0D;
    private static final double TURN = 1.8; // s par tour : 33 tours 1/3
    private static final float MIX = 392, GAP = 6;

    /** Fenêtre web de chaque platine, en pixels d'écran : x, y, l, h (l = 0 : cachée). */
    public final float[][] window = new float[3][4];

    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> soft = new HashMap<>();
    private Act held;
    private Toile t;
    private Model m;
    private Host host;
    private float s = 1, W, H, mx, my, dt;
    private String help = "";

    // ------------------------------------------------------------------ souris

    private float in(double v) { return (float) (v / (t.u * s)); }

    public boolean press(double px, double py, int button) {
        if (t == null) return false;
        float x = in(px), y = in(py);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x < h.x || y < h.y || x >= h.x + h.w || y >= h.y + h.h) continue;
            if (h.act == null) return false; // fenêtre web
            held = h.act;
            held.press(button, x, y);
            return true;
        }
        return false;
    }

    public boolean drag(double px, double py) {
        if (held == null) return false;
        held.drag(in(px), in(py));
        return true;
    }

    public boolean release() {
        if (held == null) return false;
        Act a = held;
        held = null;
        a.release();
        return true;
    }

    public boolean scroll(double px, double py, double d) {
        if (t == null || d == 0) return false;
        float x = in(px), y = in(py);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x < h.x || y < h.y || x >= h.x + h.w || y >= h.y + h.h) continue;
            if (h.act == null) return false;
            h.act.scroll(d > 0 ? 1 : -1);
            return true;
        }
        return false;
    }

    private boolean hit(float x, float y, float w, float h, String text, Act a) {
        hits.add(new Hit(x, y, w, h, text, a));
        boolean over = held == null && mx >= x && my >= y && mx < x + w && my < y + h;
        if (over) help = text == null ? "" : text;
        return over;
    }

    // ------------------------------------------------------------------ dessin de base

    private void rect(float x, float y, float w, float h, int c) { t.rect(x * s, y * s, w * s, h * s, c); }
    private void rond(float x, float y, float w, float h, float r, int a, int b) { t.rond(x * s, y * s, w * s, h * s, r * s, a, b); }
    private void rond(float x, float y, float w, float h, float r, int c) { rond(x, y, w, h, r, c, c); }
    private void disc(float x, float y, float r, int c) { t.disque(x * s, y * s, r * s, c); }
    private void disc(float x, float y, float r, int a, int b) { rond(x - r, y - r, r * 2, r * 2, r, a, b); }
    private void glow(float x, float y, float w, float h, float r, float f, int c) { t.ombre(x * s, y * s, w * s, h * s, r * s, f * s, c); }
    private void text(String v, float x, float y, float z, int p, int c) { t.texte(v, x * s, y * s, z * s, p, c); }
    private void mid(String v, float x, float y, float z, int p, int c) { t.centre(v, x * s, y * s, z * s, p, c); }
    private void end(String v, float x, float y, float z, int p, int c) { t.droite(v, x * s, y * s, z * s, p, c); }
    private String cut(String v, float z, int p, float max) { return t.coupe(v, z * s, p, max * s); }

    private void panel(float x, float y, float w, float h) {
        rond(x, y, w, h, 8, 0xFF2A2D33, 0xFF1B1D21);
        rond(x + 1, y + 1, w - 2, h - 2, 7, 0xFF1A1C20, PANEL);
    }

    private float to(String id, float v, float speed) {
        Float a = soft.get(id);
        float r = a == null ? v : a + (v - a) * (1 - (float) Math.exp(-dt * speed));
        soft.put(id, r);
        return r;
    }

    private static String time(double v) {
        int x = (int) Math.max(0, v);
        return String.format(Locale.ROOT, "%d:%02d", x / 60, x % 60);
    }

    // ------------------------------------------------------------------ commandes

    /** Bouton de caoutchouc éclairé par-dessous. */
    private void pad(float x, float y, float w, float h, String label, int color, boolean on, String tip, Runnable left, Runnable right) {
        pad(x, y, w, h, label, color, on, tip, left, right, null);
    }

    private void pad(float x, float y, float w, float h, String label, int color, boolean on, String tip, Runnable left, Runnable right, java.util.function.IntConsumer wheel) {
        String id = "p" + x + "," + y;
        boolean over = hit(x, y, w, h, tip, new Act() {
            @Override public void press(int b, float px, float py) {
                soft.put(id, 1.6f);
                if (b == 1 && right != null) right.run();
                else if (b == 0) left.run();
            }
            @Override public void scroll(int d) { if (wheel != null) wheel.accept(d); }
        });
        float k = Math.min(1, to(id, on ? 1 : over ? .22f : 0, 12));
        if (k > .3f) glow(x, y, w, h, 6, 7, Toile.voile(color, .45f * k));
        rond(x, y, w, h, 6, 0xFF08090A);
        rond(x + 1, y + 1, w - 2, h - 2, 5, Toile.melange(0xFF33373E, color, k * .85f), Toile.melange(0xFF24272C, color, k * .6f));
        rect(x + 6, y + h - 4, w - 12, 1.5f, Toile.voile(color, .35f + .65f * k));
        mid(cut(label, 12.5f, 600, w - 8), x + w / 2, y + h / 2 - 1, 12.5f, 600, k > .55f ? 0xFF0B0C0E : TXT);
    }

    private void round(float cx, float cy, float r, String label, int color, boolean on, String tip, Runnable left, Runnable right) {
        String id = "r" + cx + "," + cy;
        boolean over = hit(cx - r, cy - r, r * 2, r * 2, tip, (b, x, y) -> {
            if (b == 1 && right != null) right.run();
            else left.run();
        });
        float k = to(id, on ? 1 : over ? .35f : .12f, 14);
        if (on) glow(cx - r, cy - r, r * 2, r * 2, r, 9, Toile.voile(color, .5f * k));
        disc(cx, cy, r, 0xFF08090A);
        disc(cx, cy, r - 1.5f, Toile.melange(0xFF30343A, color, k), Toile.melange(0xFF1C1E22, color, k));
        disc(cx, cy, r - 5, 0xFF2B2E34, 0xFF1B1D21);
        if (label.isEmpty()) { // lecture / pause
            t.icone("jouer", (cx - 7) * s, cy * s, r * .85f * s, 2.4f, Toile.melange(DIM, color, k));
            rect(cx + 6, cy - 7, 3.5f, 14, Toile.melange(DIM, color, k));
            rect(cx + 12, cy - 7, 3.5f, 14, Toile.melange(DIM, color, k));
        } else mid(label, cx, cy, 14, 700, Toile.melange(DIM, color, k));
    }

    private void knob(int d, P p, String label, float cx, float cy, float r, int v, int min, int max, int center, int color, String shown) {
        boolean over = hit(cx - r - 6, cy - r - 4, r * 2 + 12, r * 2 + 20, label + " : " + shown + ".  Glisse vers le haut ou le bas, molette pour régler, Maj pour aller plus finement, clic droit pour remettre au centre.", new Act() {
            float ly;
            double acc;
            @Override public void press(int b, float x, float y) {
                ly = y;
                if (b == 1) host.set(d, p, center);
            }
            @Override public void drag(float x, float y) {
                acc += (ly - y) * (max - min) / (host.fine() ? 640.0 : 160.0);
                ly = y;
                int n = (int) acc;
                if (n == 0) return;
                acc -= n;
                host.set(d, p, Math.max(min, Math.min(max, cur() + n)));
            }
            @Override public void scroll(int q) { host.set(d, p, Math.max(min, Math.min(max, cur() + q * (host.fine() ? 1 : Math.max(1, (max - min) / 25))))); }
            int cur() { return value(d, p); }
        });
        // Valeur neutre en haut, même quand la course n'est pas la même des deux côtés
        boolean two = center > min && center < max;
        float c = two ? .5f : 0, f = to("k" + d + p, !two ? (v - min) / (float) (max - min) : v < center ? .5f * (v - min) / (center - min) : .5f + .5f * (v - center) / (max - center), 30);
        int n = 23;
        for (int i = 0; i < n; i++) {
            float q = i / (n - 1f);
            double a = Math.toRadians(135 + 270 * q);
            boolean lit = v != center && q >= Math.min(f, c) - .01f && q <= Math.max(f, c) + .01f || Math.abs(q - c) < .02f && v == center;
            disc(cx + (float) Math.cos(a) * (r + 4), cy + (float) Math.sin(a) * (r + 4), 1.5f, lit ? color : 0xFF33373E);
        }
        glow(cx - r + 3, cy - r + 6, r * 2 - 6, r * 2 - 6, r - 3, 5, 0xAA000000);
        disc(cx, cy, r - 1, 0xFF50555E, 0xFF1A1C20);
        disc(cx, cy, r - 2.5f, over ? 0xFF3C4149 : 0xFF33373E, 0xFF202328);
        double a = Math.toRadians(135 + 270 * f);
        for (int i = 0; i <= 6; i++) {
            float q = r * (.35f + .5f * i / 6);
            disc(cx + (float) Math.cos(a) * q, cy + (float) Math.sin(a) * q, 1.6f, 0xFFF4F5F7);
        }
        mid(label, cx, cy + r + 11.5f, 10, 500, over ? TXT : DIM);
    }

    private int value(int d, P p) {
        Deck k = m.d[Math.max(0, d)];
        return switch (p) {
            case TRIM -> k.fx.gain;
            case HI -> k.fx.eq[4];
            case MID -> k.fx.eq[2];
            case LOW -> k.fx.eq[0];
            case FILTER -> k.fx.filter;
            case ECHO -> k.fx.echo;
            case REVERB -> k.fx.reverb;
            case VOL -> k.volume;
            case PITCH -> (int) Math.round(k.pitch);
            case CROSS -> m.cross;
            case SMOKE -> m.smoke;
            case RANGE -> m.range;
            case UV -> m.uv;
            case PHONES -> m.phones;
            case BLEND -> m.blend;
        };
    }

    /** Curseur ; {@code down} : la valeur monte vers le bas (tempo, comme sur une vraie platine). */
    private void fader(int d, P p, float x, float y, float w, float h, boolean vertical, boolean down, int min, int max, int center, int color, String tip) {
        float cap = vertical ? 22 : 26, run = (vertical ? h : w) - cap;
        int v = value(d, p);
        boolean over = hit(x, y, w, h, tip, new Act() {
            float grab;
            float at(float px, float py) {
                float q = vertical ? 1 - (py - y - cap / 2) / run : (px - x - cap / 2) / run;
                return down ? 1 - q : q;
            }
            @Override public void press(int b, float px, float py) {
                if (b == 1) { host.set(d, p, center); grab = Float.NaN; return; }
                float q = at(px, py) - (value(d, p) - min) / (float) (max - min);
                grab = Math.abs(q) * run <= cap * .6f ? q : 0; // attrapé sans saut
                drag(px, py);
            }
            @Override public void drag(float px, float py) {
                if (Float.isNaN(grab)) return;
                int n = min + Math.round(Math.max(0, Math.min(1, at(px, py) - grab)) * (max - min));
                host.set(d, p, Math.abs(n - center) <= (max - min) / 100 && !host.fine() ? center : n);
            }
            @Override public void scroll(int q) { host.set(d, p, Math.max(min, Math.min(max, value(d, p) + (down ? -q : q) * (host.fine() ? 1 : Math.max(1, (max - min) / 40))))); }
        });
        float f = to("f" + d + p, (v - min) / (float) (max - min), 40);
        if (down) f = 1 - f;
        for (int i = 0; i <= 10; i++) {
            float q = cap / 2 + run * i / 10;
            int c = i == 5 ? 0xFF8D939D : 0xFF3A3E45;
            if (vertical) { rect(x + 2, y + q, 7, 1, c); rect(x + w - 9, y + q, 7, 1, c); }
            else rect(x + q, y + 1, 1, 7, c);
        }
        if (vertical) rond(x + w / 2 - 3, y + 4, 6, h - 8, 3, 0xFF030304, 0xFF141518);
        else rond(x + 4, y + h / 2 - 1, w - 8, 6, 3, 0xFF030304, 0xFF141518);
        float cx = vertical ? x + 3 : x + run * f, cy = vertical ? y + run * (1 - f) : y + 4, cw = vertical ? w - 6 : cap, ch = vertical ? cap : h - 6;
        glow(cx, cy + 3, cw, ch, 3, 5, 0xB0000000);
        rond(cx, cy, cw, ch, 3, over ? 0xFF6A707B : 0xFF585E68, 0xFF22252A);
        rond(cx + 1.5f, cy + 1.5f, cw - 3, ch - 3, 2, 0xFF3A3E46, 0xFF2A2D33);
        if (vertical) rect(cx + 1.5f, cy + ch / 2 - 1, cw - 3, 2, color);
        else rect(cx + cw / 2 - 1, cy + 1.5f, 2, ch - 3, color);
    }

    // ------------------------------------------------------------------ écran

    /** @param px souris, en pixels d'écran */
    public void draw(Toile toile, Model model, Host h, double px, double py, float delta) {
        t = toile;
        m = model;
        host = h;
        dt = Math.min(.1f, delta);
        s = Math.min(t.w / 1600, t.h / 900);
        W = t.w / s;
        H = t.h / s;
        mx = in(px);
        my = in(py);
        hits.clear();
        help = "";
        for (float[] w : window) w[2] = 0;
        rect(0, 0, W + 1, H + 1, 0xFF0C0D0F);
        if (m.zoom >= 0) big(m.zoom);
        else {
            waves(GAP, 40, W - 2 * GAP, 132);
            float dw = (W - MIX - 4 * GAP) / 2, y = 178, dh = 422, by = y + dh + GAP, bh = H - by - GAP;
            deck(m.left, 0, GAP, y, dw, dh);
            deck(1, 1, W - GAP - dw, y, dw, dh);
            mixer(GAP * 2 + dw, y, MIX, dh);
            browser(m.left, GAP, by, dw, bh);
            browser(1, W - GAP - dw, by, dw, bh);
            effects(GAP * 2 + dw, by, MIX, bh);
        }
        rect(0, 0, W + 1, 34, 0xFF121316);
        text("Papeterie DJ", 14, 17, 15, 700, TXT);
        mid(cut(help, 12, 400, W - 420), W / 2, 17, 12, 400, DIM);
        end(m.clock, W - 96, 17, 14, 500, TXT);
        pad(W - 84, 4, 78, 26, "Fermer", 0xFFB9BEC7, false, "Fermer la table. La musique continue.", () -> host.act(A.CLOSE, 0, 0), null);
    }

    // ------------------------------------------------------------------ formes d'onde

    private double shown(int d) { // position lissée : les réponses de la page arrivent par à-coups
        DeckLink.Deck k = m.d[d].link;
        double real = k.now();
        Double old = shownAt[d];
        double r = old == null || Math.abs(real - old) > .2 ? real : old + (k.paused || !k.live() ? 0 : dt * m.d[d].pitch / 1000);
        r += (real - r) * Math.min(1, dt * 5);
        return r;
    }

    private final Double[] shownAt = new Double[3];

    private void waves(float x, float y, float w, float h) {
        for (int d = 0; d < 3; d++) shownAt[d] = shown(d);
        float each = (h - 4) / 2;
        wave(m.left, x, y, w, each);
        wave(1, x, y + each + 4, w, each);
        rect(x + w / 2 - 1, y, 2, h, 0xFFFFFFFF);
    }

    private void wave(int d, float x, float y, float w, float h) {
        DeckLink.Deck k = m.d[d].link;
        double now = shownAt[d], span = 10 * m.d[d].pitch / 1000, per = span / w;
        rond(x, y, w, h, 4, WELL);
        hit(x, y, w, h, "Ce que tu entends passe sous le trait blanc. Glisse pour avancer ou reculer. La suite d'un morceau apparaît quand il a déjà été joué.", new Act() {
            float lx;
            @Override public void press(int b, float px, float py) { lx = px; host.scratch(d, 0, 0); }
            @Override public void drag(float px, float py) { host.scratch(d, 1, (lx - px) * per); lx = px; }
            @Override public void release() { host.scratch(d, 2, 0); }
        });
        t.entre(x * s, y * s, w * s, h * s);
        float cy = y + h / 2;
        if (k.loopStart >= 0) {
            float a = x + w / 2 + (float) ((k.loopStart - now) / per);
            rect(a, y, (float) (k.loopLen / per), h, 0x4038D66B);
        }
        byte[] b = k.wave.data;
        double from = now - span / 2;
        // Colonnes calées sur les tranches du morceau : l'onde défile sans scintiller
        double tick = 1.0 / Wave.RATE;
        for (int i = (int) Math.floor(from / tick); i * tick < from + span; i++) {
            if (i < 0 || i * 3 + 3 > b.length || b[i * 3] == 0) continue;
            float px = x + (float) ((i * tick - from) / per), pw = (float) (tick / per);
            for (int q = 0; q < 3; q++) {
                float a = (b[i * 3 + q] & 255) / 255f * (h / 2 - 3) * (q == 0 ? 1.15f : q == 1 ? .95f : .8f);
                rect(px, cy - a, pw, a * 2, BAND[d][q]);
            }
        }
        if (k.beat >= 0 && k.bpm > 0) {
            double p = 60 / k.bpm;
            for (double v = Math.ceil((from - k.beat) / p) * p + k.beat; v < from + span; v += p) {
                float a = x + (float) ((v - from) / per);
                rect(a, y, 1, 6, 0xCCFFFFFF);
                rect(a, y + h - 6, 1, 6, 0xCCFFFFFF);
            }
        }
        for (int i = 0; i < 5; i++) if (k.cues[i] >= 0 && (i < 4 || k.cues[4] > 0)) {
            float a = x + (float) ((k.cues[i] - from) / per);
            rect(a, y, 2, h, CUE[i]);
            rond(a, y, 13, 13, 2, CUE[i]);
            mid(i < 4 ? "" + (i + 1) : "C", a + 6.5f, y + 6.5f, 10, 700, 0xFF0B0C0E);
        }
        t.sort();
        rond(x + 4, y + 4, 20, 20, 4, COL[d]);
        mid("ABC".substring(d, d + 1), x + 14, y + 14, 14, 700, 0xFF0B0C0E);
    }

    private static final int[] CUE = {0xFFFF4D5E, 0xFFFFB02E, 0xFF38D66B, 0xFFB57BFF, 0xFFFF9F1C};

    // ------------------------------------------------------------------ platine

    private void deck(int d, int side, float x, float y, float w, float h) {
        Deck k = m.d[d];
        DeckLink.Deck l = k.link;
        int c = COL[d];
        panel(x, y, w, h);
        // Bandeau : titre, temps, tempo
        rond(x + 10, y + 10, 40, 40, 5, c);
        mid("ABC".substring(d, d + 1), x + 30, y + 30, 24, 700, 0xFF0B0C0E);
        text(cut(l.title.isEmpty() ? "Aucun morceau" : l.title, 15, 600, w - 250), x + 60, y + 20, 15, 600, l.title.isEmpty() ? DIM : TXT);
        double now = shownAt[d];
        text(time(now), x + 60, y + 41, 14, 600, TXT);
        if (l.dur > 0) text("reste " + time((l.dur - now) / (k.pitch / 1000)), x + 112, y + 41, 13, 400, l.dur - now < 30 && !l.paused && System.currentTimeMillis() % 800 < 400 ? 0xFFFF4D5E : DIM);
        else if (l.live()) text("en direct", x + 112, y + 41, 13, 400, DIM);
        String bpm = String.format(Locale.ROOT, "%.1f", k.bpm10 * k.pitch / 10000);
        end(bpm, x + w - 12, y + 22, 26, 600, c);
        end(String.format(Locale.ROOT, "BPM   %+.1f %%", (k.pitch - 1000) / 10), x + w - 12, y + 44, 12, 400, DIM);
        hit(x + w - 110, y + 6, 104, 46, "Tempo du morceau, mesuré tout seul. Clic : le taper en rythme. Molette : le corriger. Clic droit : le mesurer de nouveau.", new Act() {
            @Override public void press(int b, float px, float py) { host.act(b == 1 ? A.BPM_AUTO : A.TAP, d, 0); }
            @Override public void scroll(int q) { host.act(q > 0 ? A.BPM_UP : A.BPM_DOWN, d, 0); }
        });
        overview(d, x + 10, y + 60, w - 20, 30);

        float top = y + 100, ah = 232, pw = 46;
        float px = side == 0 ? x + 10 : x + w - 10 - pw, jx = side == 0 ? px + pw + 14 : px - 14 - ah, bx = side == 0 ? jx + ah + 14 : x + 10, bw = w - 20 - pw - ah - 28;
        fader(d, P.PITCH, px, top, pw, ah, true, true, 840, 1160, 1000, c, "Tempo du morceau, de -16 à +16 %. Maj pour régler au dixième, clic droit pour revenir à 0.");
        jog(d, jx + ah / 2, top + ah / 2, ah / 2 - 2);

        float g = 6, q = (bw - 3 * g) / 4, r = top;
        text("BOUCLE", bx, r + 5, 10, 600, OFF);
        pad(bx, r + 13, q, 34, "IN", 0xFF38D66B, false, "Pose le départ de la boucle ici.", () -> host.act(A.LOOP_IN, d, 0), null);
        pad(bx + q + g, r + 13, q, 34, "÷2", 0xFF38D66B, false, "Boucle deux fois plus courte.", () -> host.act(A.LOOP_HALF, d, 0), null);
        pad(bx + 2 * (q + g), r + 13, q, 34, k.loopName, 0xFF38D66B, k.loop, "Boucle de " + k.loopName + " temps : clic pour l'allumer ou la couper, clic droit pour repartir du début, molette pour la longueur.",
                () -> host.act(A.LOOP, d, 0), () -> host.act(A.LOOP_RESTART, d, 0), v -> host.act(v > 0 ? A.LOOP_DOUBLE : A.LOOP_HALF, d, 0));
        pad(bx + 3 * (q + g), r + 13, q, 34, "×2", 0xFF38D66B, false, "Boucle deux fois plus longue.", () -> host.act(A.LOOP_DOUBLE, d, 0), null);
        r += 57;
        text("TEMPO", bx, r + 5, 10, 600, OFF);
        pad(bx, r + 13, 2 * q + g, 34, "SYNC", c, l.sync, d == 2 ? "La vidéo n'a pas de son : rien à caler." : "Met ce morceau au tempo de l'autre platine et cale les temps. Reste actif jusqu'au prochain clic.", () -> host.act(A.SYNC, d, 0), null);
        nudge(d, bx + 2 * (q + g), r + 13, q, 34, "◀", -.04);
        nudge(d, bx + 3 * (q + g), r + 13, q, 34, "▶", .04);
        r += 57;
        text("REPÈRES", bx, r + 5, 10, 600, OFF);
        for (int i = 0; i < 4; i++) {
            int n = i;
            boolean set = l.cues[i] >= 0;
            pad(bx + i * (q + g), r + 13, q, 42, set ? time(l.cues[i]) : "" + (i + 1), CUE[i], set, set ? "Repère " + (i + 1) + " : clic pour y sauter, clic droit pour l'effacer." : "Pose le repère " + (i + 1) + " ici.",
                    () -> host.act(A.HOTCUE, d, n), () -> host.act(A.HOTCUE_CLEAR, d, n));
        }
        r += 65;
        text("SONS", bx, r + 5, 10, 600, OFF);
        for (int i = 0; i < 4; i++) {
            int n = side * 4 + i;
            pad(bx + i * (q + g), r + 13, q, 40, n < m.samples.length ? m.samples[n] : "", 0xFFB57BFF, false, "Joue ce son sur toutes les enceintes de la table.", () -> host.act(A.SAMPLE, d, n), null);
        }

        // Transport
        float ty = y + h - 44, cx = side == 0 ? x + 44 : x + w - 180;
        round(cx, ty, 32, "CUE", CUE[4], l.paused && l.live(), "En pause : pose le point CUE ici. En lecture : revient au point CUE et s'arrête. Clic droit : revenir au début.", () -> host.act(A.CUE, d, 0), () -> host.act(A.CUE_ZERO, d, 0));
        round(cx + 80, ty, 32, "", 0xFF38D66B, !l.paused && l.live(), "Lecture ou pause.", () -> host.act(A.PLAY, d, 0), null);
        float ox = side == 0 ? cx + 128 : x + 10, ow = w - 20 - (cx + 128 - x) + (side == 0 ? 10 : 0);
        if (side == 1) ow = cx - 48 - ox;
        int n = side == 0 ? 3 : 2;
        float e = (ow - (n - 1) * g) / n;
        pad(ox, ty - 19, e, 38, "−10 s", 0xFFB9BEC7, false, "Recule de 10 secondes.", () -> host.act(A.BACK, d, 0), null);
        pad(ox + e + g, ty - 19, e, 38, "+10 s", 0xFFB9BEC7, false, "Avance de 10 secondes.", () -> host.act(A.NEXT, d, 0), null);
        if (side == 0) pad(ox + 2 * (e + g), ty - 19, e, 38, d == 2 ? "Platine A" : "Vidéo C", COL[d == 2 ? 0 : 2], false, "Passe de la platine A (musique) à la platine C (vidéo des écrans).", () -> host.act(A.SWAP, d, 0), null);
    }

    private void nudge(int d, float x, float y, float w, float h, String label, double v) {
        boolean over = hit(x, y, w, h, v < 0 ? "Freine le morceau tant que tu appuies, pour caler les temps." : "Accélère le morceau tant que tu appuies, pour caler les temps.", new Act() {
            @Override public void press(int b, float px, float py) { host.bend(d, v); }
            @Override public void release() { host.bend(d, 0); }
        });
        rond(x, y, w, h, 6, 0xFF08090A);
        rond(x + 1, y + 1, w - 2, h - 2, 5, over ? 0xFF434850 : 0xFF33373E, 0xFF24272C);
        t.icone(v < 0 ? "gauche" : "droite", (x + w / 2) * s, (y + h / 2) * s, 20 * s, 2.2f, TXT);
    }

    private void overview(int d, float x, float y, float w, float h) {
        DeckLink.Deck k = m.d[d].link;
        rond(x, y, w, h, 4, WELL);
        if (k.dur <= 0) {
            if (k.live()) mid("Direct : pas de durée", x + w / 2, y + h / 2, 11, 400, OFF);
            return;
        }
        hit(x, y, w, h, "Tout le morceau. Clique pour sauter à un endroit.", (b, px, py) -> host.seek(d, (px - x) / w * k.dur));
        byte[] b = k.wave.data;
        int n = (int) (w / 2);
        float now = (float) (shownAt[d] / k.dur);
        for (int i = 0; i < n; i++) {
            int from = (int) (i * k.dur * Wave.RATE / n), to = (int) ((i + 1) * k.dur * Wave.RATE / n), top = 0, low = 0;
            for (int j = from; j < to && j * 3 + 3 <= b.length; j += 2) {
                low = Math.max(low, b[j * 3] & 255);
                top = Math.max(top, b[j * 3 + 1] & 255);
            }
            int dark = i / (float) n < now ? 0x99000000 : 0;
            float a = Math.max(low, top) / 255f * (h - 6), z = Math.min(low, top) / 255f * (h - 6);
            if (a <= 0) { rect(x + i * 2, y + h / 2, 1, 1, 0xFF33373E); continue; }
            rect(x + i * 2, y + h - 3 - a, 1.5f, a, dark == 0 ? BAND[d][1] : Toile.melange(BAND[d][1], WELL, .55f));
            rect(x + i * 2, y + h - 3 - z, 1.5f, z, dark == 0 ? BAND[d][0] : Toile.melange(BAND[d][0], WELL, .55f));
        }
        if (k.loopStart >= 0) rect(x + (float) (k.loopStart / k.dur) * w, y, Math.max(2, (float) (k.loopLen / k.dur) * w), h, 0x6638D66B);
        for (int i = 0; i < 5; i++) if (k.cues[i] > 0 || i < 4 && k.cues[i] == 0) rect(x + (float) (k.cues[i] / k.dur) * w - 1, y, 2, h, CUE[i]);
        rect(x + now * w - 1, y - 2, 2, h + 4, 0xFFFFFFFF);
    }

    /** Plateau : tourne à la vraie vitesse ; le bord freine ou pousse, le disque avance ou recule le morceau. */
    private void jog(int d, float cx, float cy, float r) {
        DeckLink.Deck k = m.d[d].link;
        int c = COL[d];
        float disk = r * .74f;
        boolean over = hit(cx - r, cy - r, r * 2, r * 2, "Disque : attrape-le pour avancer ou reculer dans le morceau. Bord : pousse ou freine doucement. Molette : un temps en avant ou en arrière.", new Act() {
            double last, turned;
            boolean plate, on;
            double angle(float x, float y) { return Math.atan2(y - cy, x - cx); }
            @Override public void press(int b, float x, float y) {
                double q = Math.hypot(x - cx, y - cy);
                on = q <= r;
                if (!on) return;
                plate = q < disk;
                last = angle(x, y);
                if (plate) host.scratch(d, 0, 0);
            }
            @Override public void drag(float x, float y) {
                if (!on) return;
                double a = angle(x, y), q = Math.IEEEremainder(a - last, 2 * Math.PI);
                last = a;
                turned += q;
                if (plate) host.scratch(d, 1, q / (2 * Math.PI) * TURN);
                else host.bend(d, Math.max(-.1, Math.min(.1, turned * .08)));
            }
            @Override public void release() {
                if (!on) return;
                if (plate) host.scratch(d, 2, 0);
                else host.bend(d, 0);
            }
            @Override public void scroll(int q) { host.seek(d, k.now() + q * (k.bpm > 0 ? 60 / k.bpm : .5)); }
        });
        double a = shownAt[d] / TURN * 2 * Math.PI;
        glow(cx - r + 6, cy - r + 10, r * 2 - 12, r * 2 - 12, r - 6, 12, 0xC0000000);
        disc(cx, cy, r, 0xFF6A707A, 0xFF1C1E22);
        disc(cx, cy, r - 2, 0xFF34383F, 0xFF1E2125);
        for (int i = 0; i < 48; i++) { // bord cranté, qui tourne avec le disque
            double q = a + i * Math.PI / 24;
            float ex = cx + (float) Math.cos(q) * (r - 8), ey = cy + (float) Math.sin(q) * (r - 8);
            disc(ex, ey + .8f, 3.2f, 0xFF0D0E10);
            disc(ex, ey, 2.6f, 0xFF4A4F58);
        }
        disc(cx, cy, r * .86f, 0xFF050506);
        int n = 60; // couronne lumineuse : place dans le tour
        double turn = a / (2 * Math.PI);
        turn -= Math.floor(turn);
        for (int i = 0; i < n; i++) {
            double q = -Math.PI / 2 + i * 2 * Math.PI / n;
            double back = (turn - i / (double) n + 1) % 1;
            float lum = k.live() ? (float) Math.max(.14, 1 - back * 2.2) : .1f;
            disc(cx + (float) Math.cos(q) * r * .8f, cy + (float) Math.sin(q) * r * .8f, 2.1f, Toile.melange(0xFF1A1C20, c, lum));
        }
        disc(cx, cy, disk, over ? 0xFF24272C : 0xFF1D1F23, 0xFF111215);
        for (int i = 1; i < 9; i++) disc(cx, cy, disk - i * (disk * .055f), i % 2 == 0 ? 0xFF1B1D21 : 0xFF141518, i % 2 == 0 ? 0xFF121316 : 0xFF0E0F11);
        for (int i = 0; i <= 16; i++) {
            float q = disk * (.56f + .41f * i / 16);
            disc(cx + (float) Math.sin(a) * q, cy - (float) Math.cos(a) * q, 2.4f, 0xFFF4F5F7);
        }
        // Écran central
        float e = disk * .5f;
        disc(cx, cy, e + 2, 0xFF4A4F58, 0xFF24272C);
        disc(cx, cy, e, WELL);
        float vu = to("j" + d, m.d[d].vu, m.d[d].vu > soft.getOrDefault("j" + d, 0f) ? 40 : 7);
        disc(cx, cy, e * (.55f + .4f * vu), Toile.voile(c, .12f + .3f * vu));
        mid(time(shownAt[d]), cx, cy - 4, 18, 600, TXT);
        mid(k.live() ? k.paused ? "PAUSE" : "LECTURE" : "VIDE", cx, cy + 14, 9.5f, 600, k.paused ? DIM : c);
    }

    // ------------------------------------------------------------------ mixeur

    private void mixer(float x, float y, float w, float h) {
        panel(x, y, w, h);
        for (int i0 = 0; i0 < 2; i0++) {
            int d = i0;
            Deck k = m.d[d];
            SoundFx f = k.fx;
            int c = COL[d];
            float a = d == 0 ? x + 44 : x + w - 44, b = d == 0 ? x + 116 : x + w - 116, r = 15;
            int gold = 0xFFFFC940, cyan = 0xFF35D0C5;
            mid("ABC".substring(d, d + 1), a, y + 12, 13, 700, c);
            float ky = y + 43;
            knob(d, P.TRIM, "TRIM", a, ky, r, f.gain, 0, 200, 100, c, f.gain + " %");
            knob(d, P.HI, "AIGUS", a, ky + 57, r, f.eq[4], -24, 6, 0, c, f.eq[4] + " dB");
            knob(d, P.MID, "MÉDIUMS", a, ky + 114, r, f.eq[2], -24, 6, 0, c, f.eq[2] + " dB");
            knob(d, P.LOW, "BASSES", a, ky + 171, r, f.eq[0], -24, 6, 0, c, f.eq[0] + " dB");
            knob(d, P.FILTER, "FILTRE", b, ky, r, f.filter, -100, 100, 0, gold, f.filter == 0 ? "coupé" : f.filter < 0 ? "graves seuls " + -f.filter : "aigus seuls " + f.filter);
            knob(d, P.ECHO, "ÉCHO", b, ky + 57, r, f.echo, 0, 90, 0, cyan, f.echo + " %");
            pad(b - 30, ky + 101, 60, 28, k.echoName, cyan, f.echo > 0, "Durée de l'écho, en temps.", () -> host.act(A.ECHO_TIME, d, 0), null);
            mid("DURÉE", b, ky + 140.5f, 10, 500, DIM);
            knob(d, P.REVERB, "RÉVERB", b, ky + 171, r, f.reverb, 0, 100, 0, cyan, f.reverb + " %");
            fader(d, P.VOL, a - 21, y + 252, 42, 116, true, false, 0, 100, 100, c, "Volume de la platine " + "AB".charAt(d) + " : " + k.volume + " %.");
            // Casque
            int white = 0xFFE9EBEE;
            pad(b - 34, y + 254, 68, 28, "CASQUE", c, m.ear[d], "Écoute la platine " + "AB".charAt(d) + " dans ton casque, même si son volume est à zéro. Personne d'autre ne l'entend.", () -> host.act(A.CUE_EAR, d, 0), null);
            boolean one = d == 0;
            pad(b - 34, y + 287, 68, 26, one ? "1 oreille" : "2 oreilles", white, m.one == one, one ? "La platine dans l'oreille gauche, la salle dans la droite." : "La platine dans les deux oreilles.", () -> host.act(A.ONE_EAR, d, one ? 1 : 0), null);
            if (one) knob(-1, P.PHONES, "NIVEAU", b, y + 339, 13, m.phones, 0, 100, 0, white, m.phones + " % dans le casque");
            else knob(-1, P.BLEND, "SALLE", b, y + 339, 13, m.blend, 0, 100, 0, white, m.blend + " % de la salle dans le casque");
            // Niveau
            float v = to("v" + d, Math.min(1, k.vu * k.volume / 100f * f.gain / 100f), k.vu > soft.getOrDefault("v" + d, 0f) ? 60 : 9);
            float peak = Math.max(v, soft.getOrDefault("q" + d, 0f) - dt * .35f);
            soft.put("q" + d, peak);
            float vx = d == 0 ? x + w / 2 - 26 : x + w / 2 + 12;
            rond(vx - 3, y + 26, 20, 342, 3, WELL);
            int n = 30;
            for (int i = 0; i < n; i++) {
                float q = i / (float) n;
                int col = q > .88f ? 0xFFFF4D5E : q > .68f ? 0xFFFFC940 : 0xFF38D66B;
                boolean on = v > q || (int) (peak * n) == i && peak > .02f;
                rect(vx, y + 363 - (i + 1) * 11.1f, 14, 8.6f, on ? col : Toile.melange(0xFF17191C, col, .1f));
            }
        }
        float fx = x + 36;
        text("A", x + 14, y + h - 28, 15, 700, COL[0]);
        end("B", x + w - 14, y + h - 28, 15, 700, COL[1]);
        fader(-1, P.CROSS, fx, y + h - 46, w - 72, 36, false, false, 0, 100, 50, 0xFFFFFFFF, "Crossfader : à gauche on entend la platine A, à droite la platine B. Clic droit pour le centre.");
    }

    // ------------------------------------------------------------------ pages web et effets

    private void view(int d, float x, float y, float w, float h) {
        Deck k = m.d[d];
        rond(x - 2, y - 2, w + 4, h + 4, 3, m.active == d ? COL[d] : EDGE);
        rect(x, y, w, h, 0xFF000000);
        window[d] = new float[]{x * s * t.u, y * s * t.u, w * s * t.u, h * s * t.u};
        hit(x, y, w, h, null, null);
        if (k.tex != null) t.image(k.tex, true, x * s, y * s, w * s, h * s, 0, 0, 1, 1, 0xFFFFFFFF);
        else mid(k.message == null ? "" : k.message, x + w / 2, y + h / 2, 13, 400, DIM);
        if (k.login > 0) {
            float bw = Math.min(330, w - 16), bx = x + (w - bw) / 2;
            if (k.login == 1) {
                rond(bx, y + h - 36, bw, 28, 6, 0xF01C1E22);
                mid("Connecte-toi dans la fenêtre, puis ferme-la", x + w / 2, y + h - 22, 12.5f, 500, TXT);
            } else pad(bx, y + h - 36, bw, 28, "Connexion bloquée ? Ouvrir dans le navigateur", 0xFF2F9BFF, true, "Ouvre la page dans une vraie fenêtre pour te connecter.", () -> host.act(A.LOGIN, d, 0), null);
        }
        if (m.radio == d) {
            float rw = Math.min(200, w - 16);
            rond(x + 6, y + 6, rw + 8, m.radios.length * 34 + 6, 6, 0xF2101113);
            hit(x + 6, y + 6, rw + 8, m.radios.length * 34 + 6, "", (b, px, py) -> {});
            for (int i = 0; i < m.radios.length; i++) {
                int n = i;
                pad(x + 10, y + 11 + i * 34, rw, 29, m.radios[i], COL[d], false, "Écouter " + m.radios[i] + " en direct.", () -> host.act(A.RADIO, d, n), null);
            }
        }
    }

    private void search(int d, float x, float y, float w) {
        Deck k = m.d[d];
        boolean on = k.caret >= 0, over = hit(x, y, w - 48, 30, "Tape un titre, un artiste ou une adresse, puis Entrée.", (b, px, py) -> host.act(A.SEARCH, d, 0));
        rond(x, y, w - 48, 30, 5, on ? COL[d] : over ? 0xFF3A3E46 : EDGE);
        rond(x + 1, y + 1, w - 50, 28, 4, WELL);
        t.icone("chercher", (x + 16) * s, (y + 15) * s, 16 * s, 2, DIM);
        t.entre((x + 28) * s, y * s, (w - 80) * s, 30 * s);
        if (k.search.isEmpty() && !on) text(d == 2 ? "Chercher une vidéo" : "Chercher un titre ou un artiste", x + 30, y + 15, 13, 400, OFF);
        else {
            float all = t.largeur(k.search.substring(0, on ? Math.min(k.caret, k.search.length()) : 0), 13 * s, 400) / s, slide = Math.max(0, all - (w - 90));
            text(k.search, x + 30 - slide, y + 15, 13, 400, TXT);
            if (on && System.currentTimeMillis() % 1000 < 500) rect(x + 31 + all - slide, y + 7, 1.5f, 16, TXT);
        }
        t.sort();
        pad(x + w - 42, y, 42, 30, "OK", COL[d], false, "Charger sur cette platine.", () -> host.act(A.FIND, d, 0), null);
    }

    private void browser(int d, float x, float y, float w, float h) {
        Deck k = m.d[d];
        panel(x, y, w, h);
        search(d, x + 10, y + 8, w - 20);
        float vh = h - 54, vw = vh * 16 / 9, col = w - 30 - vw;
        if (col < 104) { col = 104; vw = w - 30 - col; vh = vw * 9 / 16; }
        view(d, x + 10, y + 46, vw, vh);
        float bx = x + 20 + vw, bh = (h - 54 - 6 * 5) / 7;
        for (int i = 0; i < 4 && i < k.sites.length; i++) {
            int n = i;
            pad(bx, y + 46 + i * (bh + 5), col, bh, k.sites[i], COL[d], m.radio == d && k.sites[i].equals("Radio"), "Ouvrir " + k.sites[i] + " sur cette platine.", () -> host.act(A.SITE, d, n), null);
        }
        pad(bx, y + 46 + 4 * (bh + 5), col, bh, "Vidéo seule", 0xFF35D0C5, k.clean, "Cache le site et ne garde que la vidéo.", () -> host.act(A.CLEAN, d, 0), null);
        pad(bx, y + 46 + 5 * (bh + 5), col, bh, "Sur les écrans", 0xFF4CC26A, k.onScreen, k.onScreen ? "Cette vidéo passe sur les blocs Screen liés à la table." : "Envoyer cette vidéo sur les blocs Screen liés à la table.", () -> host.act(A.SCREEN, d, 0), null);
        pad(bx, y + 46 + 6 * (bh + 5), col, bh, "Agrandir", 0xFFB9BEC7, false, "Ouvrir cette page en grand.", () -> host.act(A.ZOOM, d, d), null);
    }

    private void big(int d) {
        Deck k = m.d[d];
        for (int i = 0; i < 3; i++) shownAt[i] = shown(i);
        pad(GAP, 40, 130, 32, "Retour à la table", COL[d], false, "Revenir aux platines.", () -> host.act(A.ZOOM, d, -1), null);
        for (int i = 0; i < k.sites.length; i++) {
            int n = i;
            pad(GAP + 142 + i * 112, 40, 106, 32, k.sites[i], COL[d], false, "Ouvrir " + k.sites[i] + ".", () -> host.act(A.SITE, d, n), null);
        }
        search(d, W - GAP - 440, 41, 440);
        float vh = H - 82 - 50, vw = vh * 16 / 9;
        if (vw > W - 20) { vw = W - 20; vh = vw * 9 / 16; }
        view(d, (W - vw) / 2, 82, vw, vh);
        float y = H - 40;
        pad(W / 2 - 236, y, 150, 32, "Lecture / pause", 0xFF38D66B, !k.link.paused, "Lecture ou pause.", () -> host.act(A.PLAY, d, 0), null);
        pad(W / 2 - 75, y, 150, 32, "Vidéo seule", 0xFF35D0C5, k.clean, "Cache le site et ne garde que la vidéo.", () -> host.act(A.CLEAN, d, 0), null);
        pad(W / 2 + 86, y, 150, 32, "Sur les écrans", 0xFF4CC26A, k.onScreen, "Envoyer cette vidéo sur les blocs Screen liés à la table.", () -> host.act(A.SCREEN, d, 0), null);
    }

    private static final String[] FX = {"FUMÉE", "CONFETTIS", "FLAMMES", "PYRO", "CO2", "STROBO"};
    private static final int[] FX_COL = {0xFFB9BEC7, 0xFFFF5FA2, 0xFFFF6B35, 0xFFFFC940, 0xFF9BE7FF, 0xFFFFFFFF};

    private void effects(float x, float y, float w, float h) {
        panel(x, y, w, h);
        text("SALLE", x + 14, y + 15, 10, 600, OFF);
        float ky = y + 52;
        knob(-1, P.SMOKE, "FUMÉE", x + w * .2f, ky, 20, m.smoke, 0, 100, 50, 0xFFB9BEC7, m.smoke + " %");
        knob(-1, P.RANGE, "PORTÉE", x + w * .5f, ky, 20, m.range, 2, 32, 10, 0xFFB9BEC7, m.range + " blocs");
        knob(-1, P.UV, "UV", x + w * .8f, ky, 20, m.uv, 0, 100, 0, 0xFF8F6BFF, m.uv + " %");
        float g = 8, pw = (w - 28 - 2 * g) / 3, top = y + 100, ph = (h - 114 - g) / 2;
        for (int i = 0; i < 6; i++) {
            int n = i;
            pad(x + 14 + i % 3 * (pw + g), top + i / 3 * (ph + g), pw, ph, FX[i], FX_COL[i], i == 5 && m.strobe,
                    i == 5 ? "Allume ou coupe les stroboscopes de la salle." : "Déclenche les machines de la salle, à moins de 40 blocs.", () -> host.act(n == 5 ? A.STROBE : A.FX, -1, n), null);
        }
    }
}
