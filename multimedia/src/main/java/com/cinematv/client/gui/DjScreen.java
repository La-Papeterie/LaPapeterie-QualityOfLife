package com.cinematv.client.gui;

import com.cinematv.CinemaTV;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.SoundFx;
import com.cinematv.client.BrowserManager;
import com.cinematv.client.DeckLink;
import com.cinematv.client.DeckLoop;
import com.cinematv.client.audio.AudioEngine;
import com.cinematv.client.audio.Phones;
import com.cinematv.client.audio.Samples;
import com.cinematv.network.DjActionPacket;
import com.cinematv.network.DjUpdatePacket;
import com.cinematv.network.ModNetwork;
import com.minephone.client.gui.SoftwareUpdate;
import com.minephone.client.web.Web;
import com.minephone.client.web.WebBrowser;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Table DJ : relie {@link DjView} (dessin et gestes) au bloc, au serveur et aux pages web des platines.
 * Platines A et B : musique. Platine C : vidéo muette des écrans, affichée à la place de A.
 */
public class DjScreen extends Screen implements DjView.Host {
    private static final String[][] MUSIC_SITES = {
            {"YouTube", "https://www.youtube.com"}, {"Music", "https://music.youtube.com"},
            {"SoundCloud", "https://soundcloud.com"}, {"Radio", ""}};
    private static final String[][] VIDEO_SITES = {
            {"YouTube", "https://www.youtube.com"}, {"Twitch", "https://www.twitch.tv"},
            {"Vimeo", "https://vimeo.com"}, {"Médias", ""}};
    /** Radios (flux directs quand ils existent, sinon le lecteur du site). */
    public static final String[][] RADIOS = {
            {"Skyrock", "http://icecast.skyrock.net/s/natio_mp3_128k"},
            {"Fun Radio", "https://www.funradio.fr/direct"},
            {"NRJ", "https://scdn.nrjaudio.fm/adwz2/fr/30001/mp3_128.mp3"},
            {"RFM", "https://stream.rfm.fr/rfm.mp3"},
            {"Mouv'", "https://icecast.radiofrance.fr/mouv-midfi.mp3"},
            {"France Inter", "https://icecast.radiofrance.fr/franceinter-midfi.mp3"}};
    private static final int[] ECHO_TIMES = {125, 250, 375, 500, 750};
    private static final String[] ECHO_NAMES = {"1/4", "1/2", "3/4", "1", "3/2"};
    private static final int[] FX = {DjActionPacket.SMOKE_BURST, DjActionPacket.CONFETTI, DjActionPacket.FLAMES, DjActionPacket.PYRO, DjActionPacket.CO2};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final BlockPos pos;
    private final DjView view = new DjView();
    private final DjView.Model model = new DjView.Model();
    private final EditBox[] search = new EditBox[ClubDeviceBlockEntity.DECKS];
    private final boolean[] deckDirty = new boolean[ClubDeviceBlockEntity.DECKS];
    private boolean mixerDirty, smokeDirty, uvDirty, smokeRangeDirty;
    private int ticks;
    private long frame;
    /** Réglages touchés ici : gardés un instant, sinon la réponse du serveur ferait revenir le bouton en arrière. */
    private final Map<String, Held> holds = new HashMap<>();
    /** Frappes du tempo, par platine. */
    private final long[][] taps = new long[ClubDeviceBlockEntity.DECKS][8];
    private final int[] tapCount = new int[ClubDeviceBlockEntity.DECKS];
    /** Main sur le plateau : le morceau jouait-il, où est-il, dernier envoi à la page. */
    private boolean wasPlaying;
    private double hand;
    private long handSent;
    /** Page qui a reçu l'appui de la souris : elle suit le curseur jusqu'au relâchement. */
    private int webHeld = -1;
    private SoftwareUpdate update = SoftwareUpdate.pending("dj", "Logiciel DJ", 0xFF26C6DA);

    private record Held(Runnable set, long until) {}

    public DjScreen(BlockPos pos) {
        super(Component.literal("Table de mixage"));
        this.pos = pos;
        model.samples = Samples.NAMES;
        model.radios = new String[RADIOS.length];
        for (int i = 0; i < RADIOS.length; i++) model.radios[i] = RADIOS[i][0];
        Phones.State s = Phones.state;
        if (s != null && s.booth().equals(pos)) { // le casque est resté branché, table fermée
            model.ear[0] = s.a();
            model.ear[1] = s.b();
            model.one = s.one();
            model.phones = Math.round(s.level() * 100);
            model.blend = Math.round(s.blend() * 100);
        }
    }

    private ClubDeviceBlockEntity dj() {
        return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof ClubDeviceBlockEntity b ? b : null;
    }

    private static String[][] sites(int d) { return d == 2 ? VIDEO_SITES : MUSIC_SITES; }

    @Override
    protected void init() {
        ClubDeviceBlockEntity b = dj();
        if (b == null) {
            onClose();
            return;
        }
        var me = minecraft.player;
        if (me != null && !me.getUUID().equals(b.djController)) {
            b.djController = me.getUUID();
            sendMixer(); // ouvrir la table = en devenir le DJ
        }
        for (int d = 0; d < search.length; d++) {
            if (search[d] != null) continue;
            search[d] = new EditBox(font, 0, 0, 4000, 20, Component.literal("Recherche")); // jamais dessiné : DjView s'en charge
            search[d].setMaxLength(ScreenBlockEntity.MAX_URL);
        }
    }

    // ------------------------------------------------------------------ envoi au serveur

    private void sendDeck(int d) {
        ClubDeviceBlockEntity b = dj();
        if (b != null) ModNetwork.CHANNEL.sendToServer(new DjUpdatePacket(pos, d, b.deckUrl[d], b.deckVolume[d], b.deckClean[d],
                b.crossfader, b.deckSpeed[d], b.deckFx[d]));
    }

    private void sendMixer() {
        ClubDeviceBlockEntity b = dj();
        if (b != null) ModNetwork.CHANNEL.sendToServer(new DjUpdatePacket(pos, -1, "", 0, false, b.crossfader));
    }

    private void action(int action, int value) {
        ModNetwork.CHANNEL.sendToServer(new DjActionPacket(pos, action, value));
    }

    private void hold(String id, Runnable set) {
        set.run();
        holds.put(id, new Held(set, System.currentTimeMillis() + 700));
    }

    private void keepHolds() {
        long now = System.currentTimeMillis();
        holds.values().removeIf(h -> h.until < now);
        holds.values().forEach(h -> h.set.run());
    }

    private void flush() {
        keepHolds();
        ClubDeviceBlockEntity b = dj();
        for (int d = 0; d < deckDirty.length; d++) if (deckDirty[d]) sendDeck(d);
        java.util.Arrays.fill(deckDirty, false);
        if (mixerDirty) sendMixer();
        if (b != null && smokeDirty) action(DjActionPacket.SMOKE_LEVEL, b.smokeLevel);
        if (b != null && smokeRangeDirty) action(DjActionPacket.SMOKE_RANGE, b.smokeRange);
        if (b != null && uvDirty) action(DjActionPacket.UV, b.uvLevel);
        mixerDirty = smokeDirty = smokeRangeDirty = uvDirty = false;
    }

    @Override
    public void tick() {
        if (++ticks % 2 != 0) return;
        ClubDeviceBlockEntity b = dj();
        if (b == null) {
            onClose();
            return;
        }
        keepHolds();
        for (int d = 0; d < 2; d++) {
            int speed = b.deckSpeed[d], bpm = DeckLink.tick(b, d, ticks / 2);
            if (bpm > 0) setBpm(d, bpm);
            if (b.deckSpeed[d] != speed) {
                int deck = d, v = b.deckSpeed[d];
                hold("speed" + d, () -> { if (dj() != null) dj().deckSpeed[deck] = v; });
                deckDirty[d] = true;
            }
        }
        flush();
    }

    // ------------------------------------------------------------------ gestes sur la table

    @Override public boolean fine() { return hasShiftDown(); }

    @Override
    public void set(int d, DjView.P p, int v) {
        ClubDeviceBlockEntity now = dj();
        if (now == null) return;
        if (p == DjView.P.PHONES || p == DjView.P.BLEND) {
            if (p == DjView.P.PHONES) model.phones = v;
            else model.blend = v;
            phones();
            return;
        }
        if (p == DjView.P.PITCH) {
            DeckLink.of(pos, d).sync = false;
            DeckLink.pitch(now, d, v);
        }
        hold(p + "" + d, () -> {
            ClubDeviceBlockEntity b = dj();
            if (b == null) return;
            SoundFx f = b.deckFx[Math.max(0, d)];
            switch (p) {
                case TRIM -> f.gain = v;
                // Trois bandes de la table sur les cinq de l'égaliseur : les intermédiaires suivent leurs voisines
                case HI -> { f.eq[4] = v; f.eq[3] = (f.eq[2] + v) / 2; }
                case MID -> { f.eq[2] = v; f.eq[1] = (f.eq[0] + v) / 2; f.eq[3] = (v + f.eq[4]) / 2; }
                case LOW -> { f.eq[0] = v; f.eq[1] = (v + f.eq[2]) / 2; }
                case FILTER -> f.filter = v;
                case ECHO -> f.echo = v;
                case REVERB -> f.reverb = v;
                case VOL -> b.deckVolume[d] = v;
                case PITCH -> b.deckSpeed[d] = Math.round(v / 10f);
                case CROSS -> b.crossfader = v;
                case SMOKE -> b.smokeLevel = v;
                case RANGE -> b.smokeRange = v;
                case UV -> b.uvLevel = v;
                default -> {}
            }
        });
        switch (p) {
            case CROSS -> mixerDirty = true;
            case SMOKE -> smokeDirty = true;
            case RANGE -> smokeRangeDirty = true;
            case UV -> uvDirty = true;
            default -> deckDirty[d] = true;
        }
    }

    @Override
    public void seek(int d, double t) { DeckLink.seek(pos, d, t, -1); }

    @Override
    public void bend(int d, double v) {
        ClubDeviceBlockEntity b = dj();
        if (b == null) return;
        DeckLink.of(pos, d).sync = false;
        DeckLink.bend(b, d, v);
    }

    @Override
    public void scratch(int d, int phase, double dt) {
        DeckLink.Deck k = DeckLink.of(pos, d);
        if (!k.live()) return;
        long now = System.currentTimeMillis();
        if (phase == 0) {
            wasPlaying = !k.paused;
            hand = k.now();
            handSent = now;
            DeckLink.seek(pos, d, hand, 0);
        } else if (phase == 1) {
            hand = Math.max(0, k.dur > 0 ? Math.min(hand + dt, k.dur) : hand + dt);
            if (now - handSent < 60) return; // une page ne suit pas plus de sauts par seconde
            handSent = now;
            DeckLink.seek(pos, d, hand, 0);
        } else DeckLink.seek(pos, d, hand, wasPlaying ? 1 : 0);
    }

    @Override
    public void act(DjView.A a, int d, int i) {
        ClubDeviceBlockEntity b = dj();
        if (b == null) return;
        DeckLink.Deck k = d >= 0 ? DeckLink.of(pos, d) : null;
        switch (a) {
            case CLOSE -> onClose();
            case CUE_EAR -> { model.ear[d] = !model.ear[d]; phones(); }
            case ONE_EAR -> { model.one = i == 1; phones(); }
            case PLAY -> {
                if (k.live()) DeckLink.toggle(pos, d);
                else js(d, BrowserManager.TOGGLE_JS);
            }
            case CUE -> {
                if (!k.live()) return;
                if (k.paused) k.cues[4] = k.now();
                else DeckLink.seek(pos, d, k.cues[4], 0);
            }
            case CUE_ZERO -> {
                k.cues[4] = 0;
                if (k.live()) DeckLink.seek(pos, d, 0, 0);
            }
            case BACK -> { if (k.live()) DeckLink.seek(pos, d, k.now() - 10, -1); }
            case NEXT -> { if (k.live()) DeckLink.seek(pos, d, k.now() + 10, -1); }
            case HOTCUE -> {
                if (!k.live()) return;
                if (k.cues[i] < 0) k.cues[i] = k.now();
                else DeckLink.seek(pos, d, k.cues[i], 1);
            }
            case HOTCUE_CLEAR -> k.cues[i] = -1;
            case SAMPLE -> action(DjActionPacket.SAMPLE, i);
            case SWAP -> {
                model.left = model.left == 2 ? 0 : 2;
                model.radio = -1;
                focus(-1);
            }
            case LOOP -> { b.deckLoop[d] = !b.deckLoop[d]; sendLoop(b, d, DeckLoop.CMD_NONE); }
            case LOOP_IN -> sendLoop(b, d, DeckLoop.CMD_IN);
            case LOOP_RESTART -> { if (b.deckLoop[d]) sendLoop(b, d, DeckLoop.CMD_RESTART); }
            case LOOP_HALF, LOOP_DOUBLE -> {
                b.deckLoopBeats[d] = Mth.clamp(b.deckLoopBeats[d] + (a == DjView.A.LOOP_DOUBLE ? 1 : -1), 0, ClubDeviceBlockEntity.LOOP_BEATS.length - 1);
                sendLoop(b, d, DeckLoop.CMD_NONE);
            }
            case SYNC -> {
                if (d > 1) return;
                k.sync = !k.sync;
                DeckLink.of(pos, 1 - d).sync = false; // une seule platine suit l'autre
                DeckLink.bend(b, d, 0);
            }
            case TAP -> tap(b, d);
            case BPM_AUTO -> { k.auto = true; k.bpm = 0; k.beat = -1; }
            case BPM_UP, BPM_DOWN -> {
                int v = b.deckBpm[d] + (a == DjView.A.BPM_UP ? 1 : -1) * (hasShiftDown() ? 1 : 10);
                setBpm(d, v);
                DeckLink.manual(pos, d, b.deckBpm[d]);
            }
            case ECHO_TIME -> {
                int next = ECHO_TIMES[(echo(b, d) + 1) % ECHO_TIMES.length];
                hold("echoMs" + d, () -> { if (dj() != null) dj().deckFx[d].echoMs = next; });
                deckDirty[d] = true;
            }
            case SITE -> {
                String[] s = sites(d)[i];
                if (!s[1].isEmpty()) open(d, s[1]);
                else if (s[0].equals("Médias")) minecraft.setScreen(new MediaLibraryScreen(this, path -> open(d, path)));
                else model.radio = model.radio == d ? -1 : d;
            }
            case RADIO -> open(d, RADIOS[i][1]);
            case FIND -> load(d);
            case SEARCH -> {
                focus(d);
                search[d].setFocused(true);
                model.active = -1;
            }
            case CLEAN -> {
                b.deckClean[d] = !b.deckClean[d];
                sendDeck(d);
            }
            case SCREEN -> screen(b, d);
            case ZOOM -> {
                model.zoom = i;
                model.radio = -1;
                model.active = d;
            }
            case FX -> action(FX[i], 0);
            case STROBE -> {
                b.strobeHold = !b.strobeHold; // aperçu immédiat
                action(DjActionPacket.STROBE_BLAST, b.strobeHold ? 1 : 0);
            }
            case LOGIN -> {
                WebBrowser w = browser(d);
                if (w != null) Web.login(w.getURL());
            }
        }
    }

    private void phones() {
        Phones.state = model.ear[0] || model.ear[1] ? new Phones.State(pos.immutable(), model.ear[0], model.ear[1], model.one, model.phones / 100f, model.blend / 100f) : null;
    }

    /** Montre la vidéo de cette platine sur les blocs Screen de la table (deuxième clic : retour à la platine C). */
    private void screen(ClubDeviceBlockEntity b, int d) {
        int target = b.screenDeck == d && d != 2 ? 2 : d;
        b.screenDeck = target;
        if (target == d && !b.deckClean[d]) {
            b.deckClean[d] = true; // les Screens ne montrent que la vidéo
            sendDeck(d);
        }
        action(DjActionPacket.SCREEN_DECK, target);
    }

    private void open(int d, String url) {
        ClubDeviceBlockEntity b = dj();
        if (b == null || url.isEmpty()) return;
        b.deckUrl[d] = url; // aperçu immédiat
        b.deckClean[d] = false;
        if (b.deckLoop[d]) {
            b.deckLoop[d] = false;
            sendLoop(b, d, DeckLoop.CMD_NONE);
        }
        sendDeck(d);
        BrowserManager.Entry e = BrowserManager.get().getDeck(pos, d);
        if (e != null && !url.equals(e.loadedUrl)) {
            e.loadedUrl = url;
            e.browser.loadURL(com.cinematv.client.MediaUrls.resolve(url));
        }
        model.active = d;
        model.radio = -1;
    }

    private void load(int d) {
        String in = search[d].getValue().trim();
        if (in.isEmpty()) return;
        String low = in.toLowerCase(Locale.ROOT);
        String url = low.startsWith("http://") || low.startsWith("https://") || low.startsWith("media:") ? in
                : !in.contains(" ") && in.contains(".") ? "https://" + in
                : (d == 2 ? "https://www.youtube.com/results?search_query=" : "https://music.youtube.com/search?q=")
                + URLEncoder.encode(in, StandardCharsets.UTF_8);
        focus(-1);
        open(d, url);
    }

    private void sendLoop(ClubDeviceBlockEntity b, int d, int cmd) {
        action(DjActionPacket.LOOP, d | (b.deckLoop[d] ? 4 : 0) | b.deckLoopBeats[d] << 3);
        DeckLoop.apply(browser(d), b, d, cmd); // effet immédiat chez le DJ
    }

    private void setBpm(int d, int bpm10) {
        ClubDeviceBlockEntity b = dj();
        if (b == null) return;
        b.deckBpm[d] = Mth.clamp(bpm10, 400, 2500);
        action(DjActionPacket.BPM, d | b.deckBpm[d] << 2);
        DeckLoop.apply(browser(d), b, d);
    }

    /** Tempo tapé : ce qu'on entend (vitesse comprise) est ramené au tempo d'origine du morceau. */
    private void tap(ClubDeviceBlockEntity b, int d) {
        long now = System.currentTimeMillis();
        long[] t = taps[d];
        if (tapCount[d] > 0 && now - t[(tapCount[d] - 1) % t.length] > 2000) tapCount[d] = 0;
        t[tapCount[d]++ % t.length] = now;
        int n = Math.min(tapCount[d], t.length);
        if (n < 3) return;
        double heard = 60000.0 * (n - 1) / Math.max(1, now - t[(tapCount[d] - n) % t.length]);
        setBpm(d, (int) Math.round(heard * 10000 / DeckLink.pitch(b, d)));
        DeckLink.manual(pos, d, b.deckBpm[d]);
    }

    private static int echo(ClubDeviceBlockEntity b, int d) {
        for (int i = 0; i < ECHO_TIMES.length; i++) if (ECHO_TIMES[i] == b.deckFx[d].echoMs) return i;
        return 2;
    }

    private void js(int d, String code) {
        WebBrowser w = browser(d);
        if (w != null) w.executeJavaScript(code, w.getURL(), 0);
    }

    // ------------------------------------------------------------------ dessin

    private void fill(ClubDeviceBlockEntity b) {
        model.cross = b.crossfader;
        model.smoke = b.smokeLevel;
        model.range = b.smokeRange;
        model.uv = b.uvLevel;
        model.strobe = b.strobeHold;
        model.clock = LocalTime.now().format(CLOCK);
        for (int d = 0; d < ClubDeviceBlockEntity.DECKS; d++) {
            DjView.Deck k = model.d[d];
            BrowserManager.Entry e = BrowserManager.get().request(b.decks[d]); // garde les platines ouvertes
            k.link = DeckLink.of(pos, d);
            k.fx = b.deckFx[d];
            k.volume = b.deckVolume[d];
            k.bpm10 = b.deckBpm[d];
            k.pitch = DeckLink.pitch(b, d);
            k.loop = b.deckLoop[d];
            k.loopName = ClubDeviceBlockEntity.LOOP_NAMES[b.deckLoopBeats[d]];
            k.echoName = ECHO_NAMES[echo(b, d)];
            k.clean = b.deckClean[d];
            k.onScreen = b.screenDeck == d;
            if (k.sites.length == 0) k.sites = java.util.Arrays.stream(sites(d)).map(s -> s[0]).toArray(String[]::new);
            k.search = search[d].getValue();
            k.caret = search[d].isFocused() ? search[d].getCursorPosition() : -1;
            k.tex = e == null ? null : e.texture;
            String why = BrowserManager.get().lastRefusal;
            k.message = e != null ? "" : b.deckUrl[d].isEmpty() ? d == 2 ? "Choisis un site ou une vidéo" : "Choisis un site ou une radio" : why.isEmpty() ? "Chargement…" : why;
            // Google refuse les navigateurs pilotés : connexion dans une vraie fenêtre (même profil), comme sur le téléphone
            String url = e == null ? null : e.browser.getURL();
            k.login = e == null ? 0 : Web.loggingIn() ? 1 : url != null && url.contains("accounts.google.com") ? 2 : 0;
            BrowserManager.Entry a = AudioEngine.get().analysis(new BrowserManager.Key(pos, d + 1));
            k.vu = a == null || System.currentTimeMillis() - a.lastAudioMs > 400 ? 0 : Mth.clamp(Math.max(a.bass, a.voice), 0, 1);
        }
    }

    private double scale() { return minecraft.getWindow().getGuiScale(); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (update != null && update.done()) update = null;
        ClubDeviceBlockEntity b = dj();
        if (b == null) return;
        keepHolds();
        long now = System.nanoTime();
        float dt = frame == 0 ? 0 : (now - frame) / 1e9f;
        frame = now;
        try {
            fill(b);
            Toile t = Rendu.toile();
            t.debut(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
            // Position exacte de la souris : celle donnée par Minecraft est arrondie à la taille de l'interface
            view.draw(t, model, this, minecraft.mouseHandler.xpos() * minecraft.getWindow().getWidth() / Math.max(1, minecraft.getWindow().getScreenWidth()),
                    minecraft.mouseHandler.ypos() * minecraft.getWindow().getHeight() / Math.max(1, minecraft.getWindow().getScreenHeight()), dt);
            Rendu.envoie(g, t);
        } catch (Exception e) {
            CinemaTV.LOGGER.error("Table DJ", e);
            minecraft.execute(this::onClose);
            return;
        }
        if (update != null) update.render(g, width, height, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ souris et clavier

    private WebBrowser browser(int d) {
        BrowserManager.Entry e = BrowserManager.get().getDeck(pos, d);
        return e == null ? null : e.browser;
    }

    private int deckAt(double mx, double my) {
        double x = mx * scale(), y = my * scale();
        for (int d = 0; d < view.window.length; d++) {
            float[] r = view.window[d];
            if (r[2] > 0 && x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]) return d;
        }
        return -1;
    }

    /** Point de la page sous la souris. */
    private int[] at(int d, double mx, double my) {
        BrowserManager.Entry e = BrowserManager.get().getDeck(pos, d);
        float[] r = view.window[d];
        if (e == null || r[2] <= 0) return new int[2];
        return new int[]{(int) ((mx * scale() - r[0]) * e.resW / r[2]), (int) ((my * scale() - r[1]) * e.resH / r[3])};
    }

    private void focus(int d) {
        for (int i = 0; i < search.length; i++) if (search[i] != null) search[i].setFocused(i == d);
    }

    private int typing() {
        for (int d = 0; d < search.length; d++) if (search[d] != null && search[d].isFocused()) return d;
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (update != null) {
            update.click(mx, my, width, height);
            return true;
        }
        focus(-1);
        int menu = model.radio;
        boolean used = view.press(mx * scale(), my * scale(), button);
        if (menu >= 0 && model.radio == menu) {
            model.radio = -1;
            return true;
        }
        if (used) return true;
        int d = deckAt(mx, my);
        WebBrowser w = d < 0 ? null : browser(d);
        if (w == null) return false;
        model.active = webHeld = d;
        w.setFocus(true);
        int[] p = at(d, mx, my);
        w.sendMousePress(p[0], p[1], button);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (view.release()) return true;
        WebBrowser w = webHeld < 0 ? null : browser(webHeld);
        if (w != null) {
            int[] p = at(webHeld, mx, my);
            w.sendMouseRelease(p[0], p[1], button);
        }
        webHeld = -1;
        return true;
    }

    @Override
    public void mouseMoved(double mx, double my) {
        int d = webHeld >= 0 ? webHeld : model.radio >= 0 ? -1 : deckAt(mx, my);
        WebBrowser w = d < 0 ? null : browser(d);
        if (w == null) return;
        int[] p = at(d, mx, my);
        w.sendMouseMove(p[0], p[1]);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!view.drag(mx * scale(), my * scale())) mouseMoved(mx, my);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (update != null) {
            update.scroll(delta);
            return true;
        }
        if (view.scroll(mx * scale(), my * scale(), delta)) return true;
        int d = deckAt(mx, my);
        WebBrowser w = d < 0 ? null : browser(d);
        if (w == null) return false;
        int[] p = at(d, mx, my);
        w.sendMouseWheel(p[0], p[1], delta, 0);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int field = typing();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (field >= 0) focus(-1);
            else if (model.radio >= 0) model.radio = -1;
            else if (model.zoom >= 0) model.zoom = -1;
            else onClose();
            return true;
        }
        if (field >= 0) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) load(field);
            else search[field].keyPressed(key, scan, mods);
            return true;
        }
        WebBrowser w = model.active < 0 ? null : browser(model.active);
        if (w == null) return super.keyPressed(key, scan, mods);
        w.sendKeyPress(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        WebBrowser w = model.active < 0 || typing() >= 0 ? null : browser(model.active);
        if (w == null) return super.keyReleased(key, scan, mods);
        w.sendKeyRelease(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (c == 0) return false;
        int field = typing();
        if (field >= 0) return search[field].charTyped(c, mods);
        WebBrowser w = model.active < 0 ? null : browser(model.active);
        if (w == null) return super.charTyped(c, mods);
        w.sendKeyTyped(c, mods);
        return true;
    }

    @Override
    public void removed() {
        view.release(); // une main encore posée sur le plateau ne doit pas laisser le morceau en pause
        ClubDeviceBlockEntity b = dj();
        if (b != null) for (int d = 0; d < 2; d++) {
            DeckLink.of(pos, d).sync = false; // le calage a besoin de la table ouverte
            DeckLink.bend(b, d, 0);
        }
        flush();
        for (int d = 0; d < ClubDeviceBlockEntity.DECKS; d++) {
            WebBrowser w = browser(d);
            if (w != null) w.setFocus(false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
