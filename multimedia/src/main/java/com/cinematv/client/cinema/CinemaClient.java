package com.cinematv.client.cinema;

import com.cinematv.CinemaTV;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.cinema.CineTime;
import com.cinematv.cinema.CinemaRoom;
import com.cinematv.cinema.CinemaServer;
import com.cinematv.client.BrowserManager;
import com.cinematv.ClientConfig;
import com.cinematv.client.MediaCache;
import com.cinematv.network.CinemaPacket;
import com.cinematv.network.ModNetwork;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minephone.client.web.WebBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Salles de cinéma, côté joueur. Chacun télécharge les vidéos et les lit chez lui, calé sur l'heure du serveur :
 * personne n'a besoin de rester à la régie, et tout le monde voit et entend la même chose au même moment.
 */
public final class CinemaClient {
    /** Écrans, enceintes et équipements de chaque salle, recherchés toutes les 2 s. */
    private static final class Seen {
        final List<BlockPos> screens = new ArrayList<>();
        long at = Long.MIN_VALUE;
    }

    private static final Map<BlockPos, Seen> ROOMS = new HashMap<>();
    /** Dernier état envoyé à la page de chaque salle. */
    private static final Map<WebBrowser, String> SENT = new java.util.WeakHashMap<>();
    private static final Set<String> TOLD = new HashSet<>();
    private static long ticks;

    // ------------------------------------------------------------------ heure du serveur

    /** Heure du serveur - heure d'ici, mesurée sur l'aller-retour le plus court des derniers essais. */
    private static long offset, countdown, bestRtt = Long.MAX_VALUE;
    private static int pings;

    public static long now() {
        return System.currentTimeMillis() + offset;
    }

    public static long offset() {
        return offset;
    }

    public static boolean clockReady() {
        return bestRtt != Long.MAX_VALUE;
    }

    public static void clock(String json) {
        JsonObject j = JsonParser.parseString(json).getAsJsonObject();
        long here = System.currentTimeMillis(), sent = j.get("t").getAsLong(), rtt = here - sent;
        if (pings % 20 == 0) bestRtt = Long.MAX_VALUE; // de temps en temps on repart de zéro : les horloges dérivent
        pings++;
        if (rtt > bestRtt) return;
        bestRtt = rtt;
        offset = j.get("s").getAsLong() - (sent + rtt / 2);
    }

    private static void ping(BlockPos room) {
        JsonObject j = new JsonObject();
        j.addProperty("a", "ping");
        j.addProperty("t", System.currentTimeMillis());
        send(room, j);
    }

    public static void send(BlockPos room, JsonObject j) {
        ModNetwork.CHANNEL.sendToServer(new CinemaPacket(room, j.toString()));
    }

    /** Demande sur la page web de la salle, avec une valeur au plus. */
    public static void web(BlockPos room, String action, String key, Object value) {
        JsonObject j = new JsonObject();
        j.addProperty("a", action);
        if (value instanceof Boolean b) j.addProperty(key, b);
        else if (value != null) j.addProperty(key, value.toString());
        send(room, j);
    }

    // ------------------------------------------------------------------ salles proches

    private static Seen seen(ClubDeviceBlockEntity pc) {
        Seen s = ROOMS.computeIfAbsent(pc.getBlockPos(), k -> new Seen());
        if (ticks - s.at < 40 || pc.getLevel() == null) return s;
        s.at = ticks;
        s.screens.clear();
        for (BlockEntity be : CinemaServer.around(pc.getLevel(), pc.getBlockPos()))
            if ((be instanceof VideoScreenBlockEntity || be instanceof ScreenBlockEntity) && pc.getBlockPos().equals(CinemaServer.linked(be)))
                s.screens.add(be.getBlockPos());
        s.screens.sort(Comparator.comparingDouble(p -> p.distSqr(pc.getBlockPos())));
        return s;
    }

    /** Distance du joueur à l'écran de la salle le plus proche (à l'ordinateur s'il n'y en a pas). */
    public static double distance(ClubDeviceBlockEntity pc) {
        var me = Minecraft.getInstance().player;
        if (me == null) return Double.MAX_VALUE;
        double best = Double.MAX_VALUE;
        for (BlockPos p : seen(pc).screens) best = Math.min(best, Math.sqrt(p.distToCenterSqr(me.position())));
        return best == Double.MAX_VALUE ? Math.sqrt(pc.getBlockPos().distToCenterSqr(me.position())) : best;
    }

    /** Sans enceinte, le son vient de l'écran. */
    public static BlockPos soundPos(BlockPos room) {
        Seen s = ROOMS.get(room);
        return s == null || s.screens.isEmpty() ? room : s.screens.get(0);
    }

    /** Écran principal d'une salle (visé par les projecteurs, habillé par les rideaux), ou null. */
    public static BlockPos screen(BlockPos room) {
        Seen s = ROOMS.get(room);
        return s == null || s.screens.isEmpty() ? null : s.screens.get(0);
    }

    /** Full HD au format de l'écran principal. */
    public static int[] resolution(ClubDeviceBlockEntity pc) {
        float w = 16, h = 9;
        for (BlockPos p : seen(pc).screens) {
            BlockEntity be = pc.getLevel().getBlockEntity(p);
            if (be instanceof VideoScreenBlockEntity v) { w = v.width; h = v.height; }
            else if (be instanceof ScreenBlockEntity s && !(s.getBlockState().getBlock() instanceof com.cinematv.block.TvBlock)) { w = s.getWidth(); h = s.getHeight(); }
            break;
        }
        int width = ClientConfig.ECONOMY.get() ? 1280 : 1920;
        float k = Math.min(width / w, width * 9 / 16f / h);
        return new int[]{Math.max(64, Math.round(w * k) & ~1), Math.max(64, Math.round(h * k) & ~1)};
    }

    public static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean clock = ticks - clockAt < 100;
        // Deux salles au plus à la fois : dans un multiplexe, on ne charge pas les films des voisines
        List<ClubDeviceBlockEntity> near = new ArrayList<>();
        for (BlockPos p : ClubDeviceBlockEntity.CLIENT_CINEMA)
            if (mc.level.getBlockEntity(p) instanceof ClubDeviceBlockEntity pc && pc.cinema != null && pc.cinema.enabled
                    && distance(pc) <= ClientConfig.LOAD_DISTANCE.get()) near.add(pc);
        if (near.isEmpty()) Motion4D.strength = 0;
        if (near.isEmpty() && !clock) return;
        near.sort(Comparator.comparingDouble(CinemaClient::distance));
        if (!near.isEmpty()) Motion4D.strength = near.get(0).cinema.rumble / 100f;
        if (near.size() > 2) near = near.subList(0, 2);

        BlockPos first = near.isEmpty() ? mc.player.blockPosition() : near.get(0).getBlockPos();
        if (pings < 5 ? ticks % 10 == 0 : ticks % 200 == 0) ping(first);
        if (!MediaCache.get().listed() && ticks % 100 == 1) MediaCache.get().refresh();

        for (ClubDeviceBlockEntity pc : near) {
            if (pc.cinemaHost.browserActive()) BrowserManager.get().request(pc.cinemaHost); // le son continue sans regarder l'écran
            if (pc.webHost.browserActive()) BrowserManager.get().request(pc.webHost); // rien ne s'ouvre chez les autres joueurs
            if (ticks % 10 != 0 || !MediaCache.get().listed()) continue;
            boolean waiting = false;
            for (String f : pc.cinema.wanted(now(), CineTime.now(pc.getLevel()))) {
                if (waiting) break;
                if (!known(f)) continue;
                if (MediaCache.get().prefetch(f)) told(pc.getBlockPos(), f);
                else waiting = true; // dans l'ordre : la première vidéo d'abord
            }
        }
    }

    private static boolean known(String file) {
        for (MediaCache.Item i : MediaCache.get().list()) if (i.name().equals(file)) return true;
        if (ticks % 200 == 0) MediaCache.get().refresh(); // ajoutée depuis
        return false;
    }

    private static void told(BlockPos room, String file) {
        if (!TOLD.add(file)) return;
        JsonObject j = new JsonObject();
        j.addProperty("a", "ready");
        j.addProperty("f", file);
        send(room, j);
    }

    public static void clear() {
        ROOMS.clear();
        TOLD.clear();
        OWN.clear();
        bestRtt = Long.MAX_VALUE;
        pings = 0;
    }

    // ------------------------------------------------------------------ télés : chacun lit la vidéo chez lui

    private static long clockAt = -1000;

    /** Ce que regarde celui qui contrôle l'écran : vidéo, position, pause. Rien pendant une publicité, un direct ou une vitesse changée. */
    private static final String REPORT_JS = """
            (function(){if(!window.__mmMsg)return;var v=null,a=0;document.querySelectorAll('video').forEach(function(m){var s=m.offsetWidth*m.offsetHeight;if(m.duration>0&&s>=a){v=m;a=s}});
            var id='';if(/(^|\\.)youtube\\.com$/.test(location.hostname)){var p=document.getElementById('movie_player');try{id=p.getVideoData().video_id}catch(e){}if(!id){var q=/[?&]v=([\\w-]{6,})/.exec(location.href);id=q?q[1]:''}}
            var ok=v&&isFinite(v.duration)&&a>.5*innerWidth*innerHeight&&!document.querySelector('.ad-showing')&&Math.abs(v.playbackRate-1)<.01;
            __mmMsg('tv|'+(ok?id||'-':'')+'|'+(ok?Math.round(v.currentTime*1000):0)+'|'+(ok&&v.paused?1:0)+'|'+Date.now())})()""";

    /** Chez un spectateur de YouTube : {@code t0} = heure d'ici où la vidéo était à 0, {@code p} = position si pause. */
    private static final String FOLLOW_JS = """
            (function(t0,p){var S=window.__mmS=window.__mmS||{seek:0,bias:.3};
            var no=[].find.call(document.querySelectorAll('button'),function(b){return /Tout refuser|Reject all/i.test((b.innerText||'')+(b.ariaLabel||''))});if(no)no.click();
            var sk=document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');if(sk)sk.click();
            var v=document.querySelector('video[data-ctv-main]')||document.querySelector('video');if(!v||v.readyState<1)return;var ad=!!document.querySelector('.ad-showing');
            window.__mmV&&(__mmV.hold=ad);v.muted=ad;v.volume=1;if(ad){if(v.paused)v.play().catch(function(){});return}
            var at=(p>=0?p:Date.now()-t0)/1000;if(at>v.duration-.3){if(!v.paused)v.pause();return}
            if(p>=0){if(!v.paused)v.pause();if(Math.abs(v.currentTime-at)>.1&&!v.seeking)v.currentTime=at;return}
            if(v.paused)v.play().catch(function(){});if(v.seeking)return;var d=v.currentTime-at,n=Date.now();
            if(Math.abs(d)>.8){if(n-S.seek>5000){if(S.seek&&n-S.seek<12000)S.bias=Math.max(0,Math.min(3,S.bias-d));S.seek=n;v.playbackRate=1;v.currentTime=Math.max(0,at+S.bias)}}
            else v.playbackRate=Math.abs(d)<.03?1:1-Math.max(-.06,Math.min(.06,d*.4))})(%d,%d)""";

    private static boolean mine(ScreenBlockEntity s) {
        var me = Minecraft.getInstance().player;
        return me != null && me.getUUID().equals(s.getController());
    }

    /** Vrai si ce joueur lit lui-même la vidéo de l'écran (les images arrivent) : la diffusion est alors ignorée. */
    public static boolean replaying(ScreenBlockEntity s) {
        if (mine(s) || !s.replayHost.browserActive()) return false;
        BrowserManager.Entry e = BrowserManager.get().browser(s.getBlockPos(), ScreenBlockEntity.ReplayHost.SLOT);
        Own o = OWN.get(s.getBlockPos());
        return e != null && o != null && o.good;
    }

    /** Lecture locale d'un écran : {@code good} si elle tient depuis {@link #SURE}. Un accroc : on garde l'image partagée jusqu'à la vidéo suivante. */
    private static final class Own {
        String key = "";
        long since, goodSince, pausedAt;
        boolean good;
        int fails;
    }

    private static final Map<BlockPos, Own> OWN = new HashMap<>();
    /** Sans image au bout de ce temps, la vidéo ne viendra pas (YouTube la refuse souvent à un joueur sans compte). */
    private static final long GIVE_UP = 60_000;
    /** YouTube laisse parfois passer quelques secondes avant de couper : on attend plus longtemps que ça. */
    private static final long SURE = 15_000;

    /** Suit l'état de la lecture locale ; faux s'il faut y renoncer pour cette vidéo. */
    private static boolean follow(ScreenBlockEntity s, BrowserManager.Entry e) {
        Own o = OWN.computeIfAbsent(s.getBlockPos().immutable(), k -> new Own());
        long now = System.currentTimeMillis();
        if (!o.key.equals(s.replay)) {
            o.key = s.replay;
            o.since = now;
            o.good = false;
            o.goodSince = 0;
            o.fails = 0;
        }
        if (e == null) return o.fails < 2;
        if (s.replayPaused >= 0) { // en pause : rien à juger, le compte repart à la reprise
            o.goodSince = 0;
            o.since = now;
            o.pausedAt = now;
            return o.fails < 2;
        }
        if (now - o.pausedAt < 3000) return o.fails < 2; // reprise : la première image met un instant
        boolean live = e.browser.seenVideo() && e.browser.videoWithin(o.good ? 2500 : 700);
        if (live) {
            if (o.goodSince == 0) o.goodSince = now;
            if (now - o.goodSince > SURE) o.good = true;
        } else {
            if (o.good) {
                o.fails = s.replay.startsWith("yt:") ? 2 : o.fails + 1;
                o.since = now;
            }
            o.good = false;
            o.goodSince = 0;
            if (now - o.since > GIVE_UP && s.replay.startsWith("yt:")) o.fails = 2;
        }
        return o.fails < 2;
    }

    /** Lance ou garde la lecture locale d'un écran que quelqu'un d'autre contrôle ; renvoie son image si elle est prête. */
    public static net.minecraft.resources.ResourceLocation replay(ScreenBlockEntity s) {
        if (mine(s) || !s.replayHost.browserActive()) return null;
        clockAt = ticks;
        if (!clockReady()) return null;
        if (s.replay.startsWith("media:")) {
            String f = s.replay.substring(6);
            MediaCache c = MediaCache.get();
            if (!c.listed() || !known(f)) return null;
            if (c.cachedUri(f) == null) {
                if (ticks % 20 == 0) c.prefetch(f);
                return null;
            }
        }
        Own had = OWN.get(s.getBlockPos());
        if (had != null && had.fails >= 2 && had.key.equals(s.replay)) return null; // la page n'est plus demandée : elle se ferme seule
        BrowserManager.Entry e = BrowserManager.get().request(s.replayHost);
        if (!follow(s, e) || e == null) return null;
        if (OWN.get(s.getBlockPos()).good) return e.texture;
        // Pas encore sûre : l'image partagée d'abord, sinon la dernière image connue plutôt que du noir
        return e.browser.seenVideo() && com.cinematv.client.BroadcastManager.get().getTexture(s.getBlockPos(), 0) == null ? e.texture : null;
    }

    public static void report(BrowserManager.Entry e) {
        clockAt = ticks;
        e.browser.executeJavaScript(REPORT_JS, "", 0);
    }

    /** Réponse de {@link #REPORT_JS} chez celui qui contrôle l'écran. */
    public static void reported(BlockPos pos, String m) {
        String[] c = m.split("\\|");
        var level = Minecraft.getInstance().level;
        if (c.length != 5 || level == null || !clockReady() || !(level.getBlockEntity(pos) instanceof ScreenBlockEntity s) || !mine(s)) return;
        String key = c[1].isEmpty() ? "" : s.getUrl().startsWith("media:") ? s.getUrl() : c[1].equals("-") ? "" : "yt:" + c[1];
        long at = Long.parseLong(c[2]);
        JsonObject j = new JsonObject();
        j.addProperty("a", "tv");
        j.addProperty("k", key);
        j.addProperty("t0", Long.parseLong(c[4]) + offset - at);
        j.addProperty("p", c[3].equals("1") ? at : -1);
        send(pos, j);
    }

    private static void driveReplay(BrowserManager.Entry e, ScreenBlockEntity s) {
        clockAt = ticks;
        if (ticks % 20 == 0 && replaying(s)) {
            JsonObject j = new JsonObject();
            j.addProperty("a", "tvok");
            send(s.getBlockPos(), j);
        }
        if (ticks % 5 != 0) return;
        long t0 = s.replayT0 - Math.round(offset / 10.0) * 10;
        if (s.replay.startsWith("yt:")) {
            e.browser.executeJavaScript(String.format(java.util.Locale.ROOT, FOLLOW_JS, t0, s.replayPaused), "", 0);
            return;
        }
        String f = s.replay.substring(6);
        JsonObject j = new JsonObject();
        j.addProperty("t0", t0);
        j.addProperty("paused", s.replayPaused);
        j.addProperty("gap", 0);
        j.addProperty("room", "");
        j.addProperty("msg", "");
        JsonArray items = new JsonArray();
        long dur = MediaCache.get().list().stream().filter(i -> i.name().equals(f)).mapToLong(MediaCache.Item::dur).findFirst().orElse(-1);
        items.add(item(f, dur > 0 ? dur : 86_400_000L));
        j.add("items", items);
        push(e, j);
    }

    // ------------------------------------------------------------------ page qui passe à l'écran

    /** Copie une page du mod dans le cache et renvoie son adresse locale. */
    public static String page(String name) {
        try (InputStream in = CinemaClient.class.getResourceAsStream("/assets/multimedia/cinema/" + name + ".html")) {
            Path f = MediaCache.cacheDir().resolve("cinema_" + name + ".html");
            Files.write(f, in.readAllBytes());
            return f.toUri().toString();
        } catch (Exception e) {
            CinemaTV.LOGGER.warn("Cinéma : page {} : {}", name, e.toString());
            return "about:blank";
        }
    }

    public static void opened(WebBrowser b, ClubDeviceBlockEntity pc) {
        BlockPos room = pc.getBlockPos();
        b.onMessage(m -> Minecraft.getInstance().execute(() -> {
            if (!m.startsWith("error|")) return;
            CinemaTV.LOGGER.warn("Cinéma : vidéo illisible : {}", m);
            JsonObject j = new JsonObject();
            j.addProperty("a", "error");
            j.addProperty("f", m.substring(6));
            send(room, j);
        }));
    }

    /** Envoie à la page ce qu'elle doit montrer, quand ça change. Elle calcule seule sa position avec l'heure. */
    public static void drive(BrowserManager.Entry e, com.cinematv.block.BrowserHost h) {
        if (h instanceof ScreenBlockEntity.ReplayHost r) driveReplay(e, r.screen());
        else if (h instanceof ClubDeviceBlockEntity.CinemaHost c && ticks % 5 == 0) push(e, state(c.computer()));
    }

    private static void push(BrowserManager.Entry e, JsonObject state) {
        String s = state.toString();
        // Renvoyé aussi toutes les 2 s : la page a pu se charger entre-temps (elle ignore un état identique)
        if (s.equals(SENT.get(e.browser)) && ticks % 40 != 0) return;
        SENT.put(e.browser, s);
        e.browser.executeJavaScript("window.cine&&cine(" + s + ")", "", 0);
    }

    private static JsonObject state(ClubDeviceBlockEntity pc) {
        CinemaRoom r = pc.cinema;
        JsonObject j = new JsonObject();
        j.addProperty("cover", r.cover);
        j.addProperty("test", r.test);
        j.addProperty("room", roomName(pc));
        j.addProperty("msg", r.message);
        j.addProperty("gap", CinemaRoom.GAP);
        // Heures ramenées à l'horloge de ce PC, celle de la page ; arrondies pour ne pas renvoyer l'état à chaque mesure
        long shift = Math.round(offset / 10.0) * 10;
        j.addProperty("t0", r.start == 0 ? 0 : r.start - shift);
        j.addProperty("paused", r.pausedAt);
        j.addProperty("ads", r.hasAds ? r.queue.size() - 1 : 0);
        JsonArray items = new JsonArray();
        for (int i = 0; i < r.queue.size(); i++) items.add(item(r.queue.get(i), r.durs[i]));
        j.add("items", items);
        long world = CineTime.now(pc.getLevel());
        CinemaRoom.Show next = r.shows.stream().filter(s -> s.on && s.next > world).min(Comparator.comparingLong(s -> s.next)).orElse(null);
        if (next != null) {
            // Compte à rebours en temps réel ; l'estimation bouge un peu à chaque tick, on garde la précédente tant qu'elle reste juste
            long at = System.currentTimeMillis() + CineTime.real(next.next - world);
            if (Math.abs(at - countdown) > 1500) countdown = at;
            j.addProperty("next", countdown);
            j.addProperty("nextAt", CineTime.day(next.next, world) + " à " + CineTime.hour(next.next));
            j.addProperty("nextTitle", title(next.film));
        }
        return j;
    }

    private static JsonObject item(String file, long dur) {
        JsonObject o = new JsonObject();
        MediaCache c = MediaCache.get();
        String uri = c.listed() ? c.cachedUri(file) : null;
        o.addProperty("f", file);
        o.addProperty("n", title(file));
        o.addProperty("d", dur);
        o.addProperty("u", uri == null ? "" : uri);
        o.addProperty("p", uri != null ? 100 : Math.max(0, Math.round(c.downloadProgress(file) * 100)));
        return o;
    }

    public static String title(String file) {
        return com.cinematv.media.MediaNames.label(file);
    }

    public static String roomName(ClubDeviceBlockEntity pc) {
        return pc.getDeviceName().isEmpty() ? "Cinéma" : pc.getDeviceName();
    }

    private CinemaClient() {}
}
