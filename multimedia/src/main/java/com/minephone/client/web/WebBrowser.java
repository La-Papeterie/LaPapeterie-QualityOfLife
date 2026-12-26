package com.minephone.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minephone.MinePhone;
import com.minephone.client.MobileUa;
import com.mojang.blaze3d.platform.NativeImage;
import org.lwjgl.glfw.GLFW;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Un onglet du navigateur du joueur (voir {@link Web}), avec les mêmes méthodes que le navigateur MCEF d'avant :
 * l'image arrive par « screencast » (JPEG), les clics et touches partent en événements DevTools.
 */
public class WebBrowser implements Page {
    private final AtomicInteger ids = new AtomicInteger();
    private final Map<Integer, Consumer<JsonObject>> replies = new ConcurrentHashMap<>();
    private final List<String> queue = new ArrayList<>();
    private volatile WebSocket ws;
    private volatile String targetId, url;
    private volatile boolean closed, closing, canBack;
    private int w, h;
    private final int port;
    private final Renderer renderer = new Renderer();
    private int buttons;

    // ------------------------------------------------------------ profil isolé (une télé = une identité YouTube)

    private final String profile;
    private volatile String contextId;
    private volatile Cdp browserLink;
    private volatile java.util.concurrent.ScheduledFuture<?> saver;
    private static final java.util.concurrent.ScheduledExecutorService TIMER = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MinePhone-Web-Profils");
        t.setDaemon(true);
        return t;
    });

    /** Petite connexion DevTools au navigateur entier (création d'espaces isolés, cookies). */
    private static final class Cdp implements WebSocket.Listener {
        final AtomicInteger ids = new AtomicInteger();
        final Map<Integer, Consumer<JsonObject>> replies = new ConcurrentHashMap<>();
        final StringBuilder buf = new StringBuilder();
        volatile WebSocket ws;

        void send(String method, JsonObject params, Consumer<JsonObject> reply) {
            int id = ids.incrementAndGet();
            if (reply != null) replies.put(id, reply);
            JsonObject m = new JsonObject();
            m.addProperty("id", id);
            m.addProperty("method", method);
            m.add("params", params == null ? new JsonObject() : params);
            ws.sendText(m.toString(), true);
        }

        @Override
        public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean last) {
            buf.append(data);
            if (last) {
                try {
                    JsonObject m = JsonParser.parseString(buf.toString()).getAsJsonObject();
                    if (m.has("id")) {
                        var r = replies.remove(m.get("id").getAsInt());
                        if (r != null) r.accept(m.has("result") ? m.getAsJsonObject("result") : new JsonObject());
                    }
                } catch (Throwable ignored) {}
                buf.setLength(0);
            }
            s.request(1);
            return null;
        }
    }

    private java.nio.file.Path profileFile() {
        return java.nio.file.Path.of(System.getProperty("user.home"), ".minephone", "web", "tv", profile.replaceAll("[^A-Za-z0-9_.-]", "_") + ".json");
    }

    private JsonObject readProfile() {
        try {
            return JsonParser.parseString(java.nio.file.Files.readString(profileFile())).getAsJsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    /**
     * Sauve l'identité de la télé : stockage local de YouTube (association avec les téléphones) et cookies (compte).
     * L'espace isolé d'Edge s'efface à la fermeture : on le recrée à partir de ce fichier.
     */
    private void saveProfile(Runnable then) {
        Cdp b = browserLink;
        if (b == null || contextId == null) {
            if (then != null) then.run();
            return;
        }
        JsonObject data = readProfile();
        Runnable cookies = () -> b.send("Storage.getCookies", o("browserContextId", contextId), r -> {
            if (r.has("cookies")) data.add("cookies", r.get("cookies"));
            try {
                java.nio.file.Files.createDirectories(profileFile().getParent());
                java.nio.file.Files.writeString(profileFile(), data.toString());
            } catch (Exception e) {
                MinePhone.LOGGER.warn("MinePhone : profil de télé non sauvé", e);
            }
            if (then != null) then.run();
        });
        if (url != null && url.contains("youtube.com") && ws != null)
            send("Runtime.evaluate", o("expression", "JSON.stringify(Object.assign({},localStorage))", "returnByValue", true), r -> {
                try {
                    data.add("ls", JsonParser.parseString(r.getAsJsonObject("result").get("value").getAsString()));
                } catch (Exception ignored) {}
                cookies.run();
            });
        else cookies.run();
    }

    /** Télés dont la page a été ouverte dans une fenêtre : profil → site dont elles reprennent la session à leur retour. */
    private static final Map<String, String> IMPORT = new ConcurrentHashMap<>();

    /** Domaine principal d'une adresse (www.twitch.tv → twitch.tv), ou "" si ce n'est pas une page web. */
    private static String site(String u) {
        if (u == null || !u.startsWith("http")) return "";
        String host = URI.create(u.split("[?#]")[0]).getHost();
        if (host == null) return "";
        String[] p = host.split("[.]");
        return p.length < 2 ? host : p[p.length - 2] + "." + p[p.length - 1];
    }

    /** Cookie de ce site ? Un compte YouTube est un compte Google : les deux vont ensemble. */
    private static boolean cookieOf(String site, String domain) {
        String d = "." + domain;
        if (site.equals("youtube.com") || site.equals("google.com")) return d.endsWith(".youtube.com") || d.endsWith(".google.com");
        return d.endsWith("." + site);
    }

    /** Une page web est affichée (pas l'OS de la télé ni une vidéo locale) : on peut l'ouvrir dans une fenêtre. */
    public boolean canOpenWindow() {
        return !site(url).isEmpty();
    }

    /**
     * Ouvre la page dans une vraie fenêtre du navigateur du PC (voir {@link Web#login}). Une fois la fenêtre fermée,
     * la télé reprend la session de ce site : elle a son propre espace et ne verrait pas la connexion sans ça.
     */
    public void openWindow() {
        if (!canOpenWindow()) return;
        if (profile != null) IMPORT.put(profile, site(url));
        String u = url;
        if (tv(u)) { // l'interface télé est refusée à un navigateur normal
            var v = java.util.regex.Pattern.compile("[?&]v=([A-Za-z0-9_-]{6,})").matcher(u);
            u = v.find() ? "https://www.youtube.com/watch?v=" + v.group(1) : "https://www.youtube.com/";
        }
        String page = u;
        var done = new java.util.concurrent.atomic.AtomicBoolean();
        Runnable open = () -> {
            if (!done.getAndSet(true)) Web.login(page);
        };
        // L'identité de la télé est sauvée avant que le navigateur caché ne se ferme ; 3 s au plus
        saveProfile(() -> TIMER.execute(open));
        TIMER.schedule(open, 3, java.util.concurrent.TimeUnit.SECONDS);
    }

    /** Faux si le navigateur caché de cet onglet a été fermé ou relancé : l'onglet n'existe plus. */
    public boolean alive() {
        return Web.current(port);
    }

    /** Au retour d'une fenêtre : copie dans l'espace de la télé les cookies du site qui y était ouvert. */
    private void importSession(Cdp b, Runnable then) {
        String site = IMPORT.remove(profile);
        if (site == null) {
            then.run();
            return;
        }
        b.send("Storage.getCookies", null, r -> {
            JsonArray keep = new JsonArray();
            if (r.has("cookies"))
                for (var c : r.getAsJsonArray("cookies"))
                    if (cookieOf(site, c.getAsJsonObject().get("domain").getAsString())) keep.add(c);
            JsonObject p = new JsonObject();
            p.add("cookies", keep);
            p.addProperty("browserContextId", contextId);
            b.send("Storage.setCookies", p, x -> then.run());
        });
    }

    /** Remet le stockage local de YouTube avant que ses scripts ne démarrent. */
    private static String restoreJs(JsonObject ls) {
        return "(()=>{if(location.hostname!=='www.youtube.com'||sessionStorage.__mmR)return;sessionStorage.__mmR=1;const d=" + ls
                + ";for(const k in d)try{localStorage.setItem(k,d[k])}catch(e){}})()";
    }

    /** Télé : onglet dans son propre espace Edge (stockage et cookies à part), sous le nom du joueur pour YouTube. */
    WebBrowser(int port, String start, int w, int h, String profile) {
        this.port = port;
        this.w = w;
        this.h = h;
        this.url = start;
        this.profile = profile;
        LIVE.add(this);
        if (profile == null) {
            openDefault(start);
            return;
        }
        Web.HTTP.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/version")).build(), HttpResponse.BodyHandlers.ofString())
                .thenCompose(r -> {
                    Cdp b = new Cdp();
                    return Web.HTTP.newWebSocketBuilder().buildAsync(URI.create(JsonParser.parseString(r.body()).getAsJsonObject()
                            .get("webSocketDebuggerUrl").getAsString()), b).thenApply(s -> {
                        b.ws = s;
                        return b;
                    });
                }).thenAccept(b -> {
                    browserLink = b;
                    JsonObject saved = readProfile();
                    b.send("Target.createBrowserContext", o("disposeOnDetach", true), ctx -> {
                        contextId = ctx.get("browserContextId").getAsString();
                        if (saved.has("cookies")) {
                            JsonObject p = new JsonObject();
                            p.add("cookies", saved.get("cookies"));
                            p.addProperty("browserContextId", contextId);
                            b.send("Storage.setCookies", p, null);
                        }
                        if (saved.has("ls")) send("Page.addScriptToEvaluateOnNewDocument", o("source", restoreJs(saved.getAsJsonObject("ls"))));
                        importSession(b, () -> b.send("Target.createTarget", o("url", "about:blank", "browserContextId", contextId), t -> {
                            targetId = t.get("targetId").getAsString();
                            Web.HTTP.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + port + "/devtools/page/" + targetId), new Listener())
                                    .thenAccept(this::connected);
                            // l'adresse s'ouvre dans connected(), après l'UA
                            saver = TIMER.scheduleAtFixedRate(() -> saveProfile(null), 30, 30, java.util.concurrent.TimeUnit.SECONDS);
                        }));
                    });
                }).exceptionally(t -> {
                    MinePhone.LOGGER.warn("MinePhone : espace de télé impossible à ouvrir", t);
                    return null;
                });
    }

    WebBrowser(int port, String start, int w, int h) {
        this(port, start, w, h, null);
    }

    private void openDefault(String start) {
        String u = "http://127.0.0.1:" + port + "/json/new?" + URLEncoder.encode("about:blank", StandardCharsets.UTF_8); // l'adresse s'ouvre après l'UA (voir connected) : sinon YouTube Music voit « HeadlessChrome »
        Web.HTTP.sendAsync(HttpRequest.newBuilder(URI.create(u)).PUT(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString())
                .thenAccept(r -> {
                    JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
                    targetId = o.get("id").getAsString();
                    Web.HTTP.newWebSocketBuilder().buildAsync(URI.create(o.get("webSocketDebuggerUrl").getAsString()), new Listener())
                            .thenAccept(this::connected);
                }).exceptionally(t -> {
                    MinePhone.LOGGER.warn("MinePhone : onglet impossible à ouvrir", t);
                    return null;
                });
    }

    private void connected(WebSocket s) {
        if (closed) {
            s.abort();
            return;
        }
        send("Page.enable", null);
        send("Runtime.enable", null);
        // Masque les signes d'un navigateur piloté (navigator.webdriver…) avant toute page
        send("Page.addScriptToEvaluateOnNewDocument", o("source",
                "try{Object.defineProperty(navigator,'webdriver',{get:()=>false});}catch(e){}"
                        + "try{window.chrome=window.chrome||{runtime:{}};}catch(e){}"));
        pickUa(url);
        metrics();
        if (url != null && !url.isEmpty() && !url.equals("about:blank")) send("Page.navigate", o("url", url));
        synchronized (queue) {
            ws = s;
            for (String m : queue) s.sendText(m, true);
            queue.clear();
        }
        screencast();
    }

    // ------------------------------------------------------------ protocole

    private void send(String method, JsonObject params) {
        send(method, params, null);
    }

    private void send(String method, JsonObject params, Consumer<JsonObject> reply) { send(method, params, reply, null); }

    /** @param session cadre d'un autre site inclus dans la page (voir captureFrames), ou null. */
    private void send(String method, JsonObject params, Consumer<JsonObject> reply, String session) {
        if (closed) return;
        int id = ids.incrementAndGet();
        if (reply != null) replies.put(id, reply);
        JsonObject m = new JsonObject();
        m.addProperty("id", id);
        m.addProperty("method", method);
        if (session != null) m.addProperty("sessionId", session);
        m.add("params", params == null ? new JsonObject() : params);
        String txt = m.toString();
        synchronized (queue) {
            if (ws == null) queue.add(txt);
            else ws.sendText(txt, true);
        }
    }

    private static JsonObject o(Object... kv) {
        JsonObject j = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            Object v = kv[i + 1];
            if (v instanceof Number n) j.addProperty((String) kv[i], n);
            else if (v instanceof Boolean b) j.addProperty((String) kv[i], b);
            else j.addProperty((String) kv[i], String.valueOf(v));
        }
        return j;
    }

    private class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean last) {
            buf.append(data);
            if (last) {
                String m = buf.toString();
                buf.setLength(0);
                try {
                    handle(JsonParser.parseString(m).getAsJsonObject());
                } catch (Throwable t) {
                    MinePhone.LOGGER.debug("message DevTools", t);
                }
            }
            s.request(1);
            return null;
        }
    }

    private void handle(JsonObject m) {
        if (m.has("id")) {
            var r = replies.remove(m.get("id").getAsInt());
            if (r != null) r.accept(m.has("result") ? m.getAsJsonObject("result") : new JsonObject());
            return;
        }
        String method = m.has("method") ? m.get("method").getAsString() : "";
        JsonObject p = m.has("params") ? m.getAsJsonObject("params") : new JsonObject();
        if (method.equals("Target.attachedToTarget")) {
            attached(p.get("sessionId").getAsString(), p.getAsJsonObject("targetInfo").get("type").getAsString());
            return;
        }
        if (method.equals("Target.detachedFromTarget")) {
            frames.remove(p.get("sessionId").getAsString());
            return;
        }
        if (m.has("sessionId") && !method.equals("Runtime.bindingCalled")) return; // navigation d'un cadre : ce n'est pas celle de la page
        switch (method) {
            case "Page.screencastFrame" -> {
                send("Page.screencastFrameAck", o("sessionId", p.get("sessionId").getAsInt()));
                if (!castOff) try {
                    renderer.frame(NativeImage.read(new ByteArrayInputStream(Base64.getDecoder().decode(p.get("data").getAsString()))));
                } catch (Exception ignored) {}
            }
            case "Page.frameNavigated" -> {
                JsonObject f = p.getAsJsonObject("frame");
                if (!f.has("parentId")) {
                    String nu = f.get("url").getAsString();
                    if (device == Device.TV && tv(nu) != tv(url)) pickUa(nu);
                    boolean change = (device != Device.PHONE && wide(nu)) != desk();
                    url = nu;
                    if (change) {
                        pickUa(nu);
                        metrics();
                        screencast();
                    }
                    history();
                }
            }
            case "Page.navigatedWithinDocument" -> {
                url = p.get("url").getAsString();
                history();
            }
            case "Runtime.bindingCalled" -> {
                var msg = messages;
                if (msg != null && "__mmMsg".equals(p.get("name").getAsString())) {
                    msg.accept(p.get("payload").getAsString());
                    return;
                }
                var sink = audio;
                if (sink != null && "__mmAudio".equals(p.get("name").getAsString())) {
                    String v = p.get("payload").getAsString();
                    int bar = v.indexOf('|');
                    String[] head = v.substring(0, bar).split(":");
                    int ch = Integer.parseInt(head[1]);
                    byte[] b = Base64.getDecoder().decode(v.substring(bar + 1));
                    int frames = b.length / 2 / ch;
                    float[] data = new float[frames * ch]; // planaire : toute la voie gauche, puis la droite…
                    for (int i = 0; i < data.length; i++) data[i] = (short) ((b[i * 2] & 0xFF) | (b[i * 2 + 1] << 8)) / 32768f;
                    sink.accept(Integer.parseInt(head[0]), data, frames);
                }
            }
            case "Runtime.consoleAPICalled" -> {
                JsonArray args = p.getAsJsonArray("args");
                if (args != null && !args.isEmpty() && args.get(0).getAsJsonObject().has("value"))
                    Web.console(args.get(0).getAsJsonObject().get("value").getAsString());
            }
            default -> {}
        }
    }

    private void history() {
        send("Page.getNavigationHistory", null, r -> canBack = r.has("currentIndex") && r.get("currentIndex").getAsInt() > 0);
    }

    /** Clic à l'échelle de la page (plus large que l'image sur Netflix). */
    private int sc(int v) {
        return desk() ? v * Math.max(w, 1280) / w : v;
    }

    private boolean desk() {
        return device != Device.PHONE && wide(url);
    }

    /** Sites servis en grand format : Netflix (version PC) et YouTube TV (interface des télés). */
    private static boolean wide(String u) {
        return u != null && (u.contains("netflix.com") || tv(u));
    }

    private static boolean tv(String u) {
        return u != null && u.contains("youtube.com/tv");
    }

    /** Netflix : page large comme sur un PC (sinon il réclame son appli), réduite ensuite à la taille de l'écran. */
    private void metrics() {
        int vw = desk() ? Math.max(w, 1280) : w, vh = desk() ? h * vw / w : h;
        send("Emulation.setDeviceMetricsOverride", o("width", vw, "height", vh, "deviceScaleFactor", 1, "mobile", device == Device.PHONE));
    }

    private void screencast() {
        // Après un changement de taille, l'image ne repart qu'au prochain dessin de la page : on en force un
        java.util.concurrent.CompletableFuture.delayedExecutor(300, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() ->
                send("Runtime.evaluate", o("expression", "document.documentElement&&(document.documentElement.style.outline='1px solid transparent',requestAnimationFrame(()=>document.documentElement.style.outline=''))")));
        send("Page.stopScreencast", null);
        boolean eco = com.cinematv.ClientConfig.ECONOMY.get();
        // everyNthFrame=1 : avec 2, une vidéo à 30 images/s tombait à 15 (mesuré) ; mode économie : 15 images/s, JPEG plus léger
        send("Page.startScreencast", o("format", "jpeg", "quality", eco ? 55 : 92, "maxWidth", w, "maxHeight", h, "everyNthFrame", eco ? 4 : 1));
    }

    // ------------------------------------------------------------ mêmes méthodes que MCEF

    @Override
    public String getURL() {
        return url;
    }

    @Override
    public void executeJavaScript(String js, String u, int line) {
        send("Runtime.evaluate", o("expression", js, "userGesture", true));
    }

    /** Netflix refuse sa version mobile (« c'est mieux avec l'application ») : là, on se présente en navigateur de PC. */
    private static final String DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/@V@.0.0.0 Safari/537.36";
    private String ua;
    /** YouTube n'ouvre son interface télé (youtube.com/tv) qu'à une télé connectée : on s'annonce comme telle. */
    // Format Cobalt (moteur des applis YouTube TV) : la fin « (marque, modèle, connexion) » donne le nom vu au moment du Cast.
    // Si YouTube le refuse, revenir à : "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 TV Safari/537.36"
    private static final String TV = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 "
            + "Cobalt/25.lts.1 (unlike Gecko) v8/8.8.278.17-jit gles Starboard/15, LaPapeterie_TV_CinemaTV_2026/1.0 (La Papeterie, CinemaTV, Wired)";
    private String tvName = "CinemaTV";

    /** Nom de la télé tel qu'il apparaît dans le menu Cast des téléphones. */
    public void setTvName(String name) {
        String n = name == null || name.isBlank() ? "CinemaTV" : name.replaceAll("[(),;]", " ").strip();
        if (n.equals(tvName)) return;
        tvName = n;
        if (tv(url)) pickUa(url);
    }

    /** UA de Chrome (PC pour les sites qui l'exigent ou sans UA imposé, sinon celui du téléphone), à la vraie version, avec ses brands. */
    private void pickUa(String u) {
        if (device == Device.TV && tv(u)) { // interface télé de YouTube : identité de télé, au nom de l'écran
            send("Emulation.setUserAgentOverride", o("userAgent", TV.replace("CinemaTV, Wired", tvName + ", Wired"), "acceptLanguage", "fr-FR,fr"));
            return;
        }
        boolean desk = device != Device.PHONE || ua == null; // l'appareil décide : téléphone = mobile, ordinateur et télé = bureau
        String major = Web.chromeMajor();
        JsonObject brands = new JsonObject();
        JsonArray list = new JsonArray();
        for (String[] b : new String[][]{{"Chromium", major}, {"Google Chrome", major}, {"Not_A Brand", "24"}}) {
            JsonObject e = new JsonObject();
            e.addProperty("brand", b[0]);
            e.addProperty("version", b[1]);
            list.add(e);
        }
        JsonObject meta = new JsonObject();
        meta.add("brands", list);
        meta.addProperty("fullVersion", Web.chromeFull);
        meta.addProperty("platform", desk ? "Windows" : "Android");
        meta.addProperty("platformVersion", desk ? "10.0.0" : "14.0.0");
        meta.addProperty("architecture", desk ? "x86" : "");
        meta.addProperty("model", desk ? "" : "Pixel 8");
        meta.addProperty("mobile", !desk);
        JsonObject p = o("userAgent", desk ? DESKTOP.replace("@V@", major) : ua.replaceAll("Chrome/\\d+", "Chrome/" + major), "acceptLanguage", "fr-FR,fr");
        p.add("userAgentMetadata", meta);
        send("Emulation.setUserAgentOverride", p);
    }

    /** Reçoit le son capturé : fréquence, échantillons planaires (2 voies, ou 6 pour un film en 5.1), nombre d'images. */
    public interface AudioSink {
        void accept(int rate, float[] planar, int frames);
    }

    private volatile AudioSink audio;

    private volatile Consumer<String> messages;

    /** La page peut parler au jeu avec {@code __mmMsg(texte)}. À réserver aux pages du mod. L'appel arrive sur le fil réseau. */
    public void onMessage(Consumer<String> c) {
        messages = c;
        send("Runtime.addBinding", o("name", "__mmMsg"));
    }

    /** Récupère le son des vidéos de la page au lieu de le laisser sortir par le navigateur (l'appelant le joue où il veut). */
    private static final String AUDIO_JS = """
            (()=>{if(window.__mmA)return;window.__mmA=1;let ctx,dest;
            // 2 voies, ou les 6 d'un film en 5.1 (G, D, centre, caisson, arrière) : n'en prendre que 2 faisait perdre les voix, qui sont au centre
            const W="class P extends AudioWorkletProcessor{constructor(){super();this.c=2;this.b=new Float32Array(1920);this.n=0}"
            +"process(i){const x=i[0];if(x&&x.length){const c=x.length>=6?6:2;if(c!=this.c){this.c=c;this.b=new Float32Array(960*c);this.n=0}for(let k=0;k<x[0].length;k++){"
            +"for(let j=0;j<c;j++)this.b[this.n*c+j]=(x[j]||x[0])[k];if(++this.n==960){this.port.postMessage({c,f:this.b.slice()});this.n=0}}}return true}}registerProcessor('mm-tap',P)";
            function send({c,f}){const n=f.length/c;let s=0;for(let i=0;i<f.length;i+=5)s+=Math.abs(f[i]);if(s===0)return;
            const b=new Int16Array(n*c);for(let j=0;j<c;j++)for(let i=0;i<n;i++)b[j*n+i]=Math.max(-1,Math.min(1,f[i*c+j]))*32767;
            const u=new Uint8Array(b.buffer);let t='';for(let i=0;i<u.length;i+=8192)t+=String.fromCharCode.apply(null,u.subarray(i,i+8192));
            window.__mmAudio(ctx.sampleRate+':'+c+'|'+btoa(t));}
            function setup(){if(ctx)return;ctx=new AudioContext({latencyHint:'interactive',sampleRate:48000}); // la fréquence du mixeur, quelle que soit la carte son
            dest=ctx.createGain();
            ctx.audioWorklet.addModule(URL.createObjectURL(new Blob([W],{type:'application/javascript'}))).then(()=>{
            const t=new AudioWorkletNode(ctx,'mm-tap',{numberOfInputs:1,numberOfOutputs:1,outputChannelCount:[2]});
            t.port.onmessage=e=>send(e.data);dest.connect(t);t.connect(ctx.destination);});}
            function hook(m){if(!m||m.__mm)return;m.__mm=1;try{setup();ctx.resume();ctx.createMediaElementSource(m).connect(dest)}catch(e){}}
            const play=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){hook(this);return play.apply(this,arguments)};
            const scan=()=>document.querySelectorAll('video,audio').forEach(hook);
            const go=()=>{scan();new MutationObserver(scan).observe(document,{childList:true,subtree:true})};document.readyState==='loading'?document.addEventListener('DOMContentLoaded',go):go();})()
            """;


    public void captureAudio(AudioSink sink) {
        audio = sink;
        renderer.delayNanos = 60_000_000L; // l'image attend le son (≈ 60 ms de tampon audio) : les deux restent calés
        send("Page.setBypassCSP", o("enabled", true)); // YouTube interdit les modules « blob: » : la capture en a besoin
        send("Runtime.addBinding", o("name", "__mmAudio"));
        send("Page.addScriptToEvaluateOnNewDocument", o("source", AUDIO_JS));
        executeJavaScript(AUDIO_JS, "", 0);
    }

    /** Cadres d'autres sites (lecteurs vidéo inclus dans une page), chacun dans son processus. */
    private final java.util.Set<String> frames = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private volatile boolean framed;

    /** Capture aussi le son des lecteurs inclus d'un autre site : sans cela, il sortirait du navigateur, hors du jeu. */
    public void captureFrames() {
        if (framed) return;
        framed = true;
        send("Target.setAutoAttach", o("autoAttach", true, "waitForDebuggerOnStart", true, "flatten", true));
    }

    /** Chaque nouveau cadre attend notre feu vert : on y installe la capture avant son premier script. */
    private void attached(String session, String type) {
        if (type.equals("iframe")) {
            frames.add(session);
            send("Target.setAutoAttach", o("autoAttach", true, "waitForDebuggerOnStart", true, "flatten", true), null, session);
            send("Page.enable", null, null, session);
            send("Page.setBypassCSP", o("enabled", true), null, session);
            send("Runtime.enable", null, null, session);
            send("Runtime.addBinding", o("name", "__mmAudio"), null, session);
            send("Page.addScriptToEvaluateOnNewDocument", o("source", AUDIO_JS), null, session);
        }
        send("Runtime.runIfWaitingForDebugger", null, null, session);
    }

    public void executeInFrames(String js) { for (String s : frames) send("Runtime.evaluate", o("expression", js, "userGesture", true), null, s); }

    private volatile boolean framePlays;

    /** Une vidéo joue-t-elle dans un cadre d'un autre site ? (En pause et prête, elle est relancée.) Réponse de la dernière question, et pose la suivante. */
    public boolean framePlays() {
        boolean was = framePlays;
        framePlays = false;
        for (String s : frames) send("Runtime.evaluate", o("expression", "(()=>{const l=[...document.querySelectorAll('video')];if(l.some(v=>!v.paused&&v.videoWidth>0&&v.readyState>2))return true;"
                + "const v=l.sort((a,b)=>b.offsetWidth-a.offsetWidth)[0];if(v&&v.paused&&v.readyState>1){const r=v.play();if(r&&r.catch)r.catch(()=>{})}return false})()", "returnByValue", true, "userGesture", true), r -> {
            JsonObject v = r.has("result") ? r.getAsJsonObject("result") : null;
            if (v != null && v.has("value") && v.get("value").getAsBoolean()) framePlays = true;
        }, s);
        return was;
    }

    /** Exécute un script et rend sa valeur (texte), ou null. La réponse arrive sur le fil réseau. */
    public void evaluate(String js, Consumer<String> then) {
        send("Runtime.evaluate", o("expression", js, "returnByValue", true, "userGesture", true), r -> {
            JsonObject v = r.has("result") ? r.getAsJsonObject("result") : null;
            then.accept(v != null && v.has("value") && v.get("value").isJsonPrimitive() ? v.get("value").getAsString() : null);
        });
    }

    public void loadURL(String u) {
        boolean change = wide(u) != desk();
        url = u;
        rawAt = 0;
        pickUa(u);
        if (change) {
            metrics();
            screencast();
        }
        send("Page.navigate", o("url", u));
    }

    /** Appareil qui utilise ce navigateur : décide de l'identité (UA, métadonnées, taille de page). Par défaut : ordinateur. */
    public enum Device { PHONE, PC, TV }

    private volatile Device device = Device.PC;

    public void setDevice(Device d) {
        if (d == device) return;
        device = d;
        if (d == Device.PHONE && ua == null) ua = MobileUa.UA;
        pickUa(url);
        metrics();
    }

    public void setUserAgent(String ua) {
        this.ua = ua;
        device = Device.PHONE;
        pickUa(url);
        metrics();
    }

    public void goBack() {
        executeJavaScript("history.back()", "", 0);
    }

    public void goForward() {
        executeJavaScript("history.forward()", "", 0);
    }

    public boolean canGoBack() {
        return canBack;
    }

    public void reload() {
        send("Page.reload", null);
    }

    public void setFocus(boolean f) {
        if (f) send("Emulation.setFocusEmulationEnabled", o("enabled", true));
    }

    public void resize(int nw, int nh) {
        if (nw == w && nh == h) return;
        w = nw;
        h = nh;
        metrics();
        screencast();
    }

    public void close() {
        if (closed || closing) return;
        closing = true;
        if (saver != null) saver.cancel(false);
        var done = new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish = () -> {
            if (done.getAndSet(true)) return;
            closed = true;
            if (ws != null) ws.abort();
            if (targetId != null)
                Web.HTTP.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/close/" + targetId)).build(),
                        HttpResponse.BodyHandlers.discarding());
            Cdp b = browserLink;
            if (b != null && b.ws != null) b.ws.abort();
        };
        // Télé : on sauve son identité avant d'effacer son espace (la fermeture du lien l'efface) ; 3 s au plus
        saveProfile(finish);
        TIMER.schedule(finish, 3, java.util.concurrent.TimeUnit.SECONDS);
        LIVE.remove(this);
        VideoFeed.forget(token);
        renderer.release();
    }

    public Renderer getRenderer() {
        return renderer;
    }

    private static String button(int b) {
        return b == 1 ? "right" : b == 2 ? "middle" : "left";
    }

    private static int mask(int b) {
        return b == 1 ? 2 : b == 2 ? 4 : 1;
    }

    public void sendMouseMove(int x, int y) {
        touch();
        send("Input.dispatchMouseEvent", o("type", "mouseMoved", "x", sc(x), "y", sc(y), "buttons", buttons,
                "button", buttons == 0 ? "none" : buttons == 2 ? "right" : buttons == 4 ? "middle" : "left"));
    }

    public void sendMousePress(int x, int y, int b) {
        touch();
        buttons |= mask(b);
        send("Input.dispatchMouseEvent", o("type", "mousePressed", "x", sc(x), "y", sc(y), "button", button(b), "buttons", buttons, "clickCount", 1));
    }

    public void sendMouseRelease(int x, int y, int b) {
        buttons &= ~mask(b);
        send("Input.dispatchMouseEvent", o("type", "mouseReleased", "x", sc(x), "y", sc(y), "button", button(b), "buttons", buttons, "clickCount", 1));
    }

    public void sendMouseWheel(int x, int y, double amount, int mods) {
        touch();
        send("Input.dispatchMouseEvent", o("type", "mouseWheel", "x", sc(x), "y", sc(y), "deltaX", 0, "deltaY", -amount * 100));
    }

    private static int cdpMods(int glfw) {
        return ((glfw & GLFW.GLFW_MOD_ALT) != 0 ? 1 : 0) | ((glfw & GLFW.GLFW_MOD_CONTROL) != 0 ? 2 : 0)
                | ((glfw & GLFW.GLFW_MOD_SUPER) != 0 ? 4 : 0) | ((glfw & GLFW.GLFW_MOD_SHIFT) != 0 ? 8 : 0);
    }

    /** Touche GLFW vers code Windows (celui qu'attend DevTools). */
    private static int vk(int k) {
        if (k >= GLFW.GLFW_KEY_A && k <= GLFW.GLFW_KEY_Z || k >= GLFW.GLFW_KEY_0 && k <= GLFW.GLFW_KEY_9 || k == GLFW.GLFW_KEY_SPACE) return k;
        if (k >= GLFW.GLFW_KEY_F1 && k <= GLFW.GLFW_KEY_F12) return 112 + k - GLFW.GLFW_KEY_F1;
        return switch (k) {
            case GLFW.GLFW_KEY_BACKSPACE -> 8;
            case GLFW.GLFW_KEY_TAB -> 9;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> 13;
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> 16;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> 17;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> 18;
            case GLFW.GLFW_KEY_ESCAPE -> 27;
            case GLFW.GLFW_KEY_PAGE_UP -> 33;
            case GLFW.GLFW_KEY_PAGE_DOWN -> 34;
            case GLFW.GLFW_KEY_END -> 35;
            case GLFW.GLFW_KEY_HOME -> 36;
            case GLFW.GLFW_KEY_LEFT -> 37;
            case GLFW.GLFW_KEY_UP -> 38;
            case GLFW.GLFW_KEY_RIGHT -> 39;
            case GLFW.GLFW_KEY_DOWN -> 40;
            case GLFW.GLFW_KEY_INSERT -> 45;
            case GLFW.GLFW_KEY_DELETE -> 46;
            default -> 0;
        };
    }

    public void sendKeyPress(int key, long scan, int mods) {
        touch();
        int v = vk(key);
        if (v == 0) return;
        JsonObject p = o("type", "rawKeyDown", "windowsVirtualKeyCode", v, "modifiers", cdpMods(mods));
        if (v == 13) {
            p.addProperty("type", "keyDown");
            p.addProperty("text", "\r");
        }
        send("Input.dispatchKeyEvent", p);
    }

    public void sendKeyRelease(int key, long scan, int mods) {
        int v = vk(key);
        if (v != 0) send("Input.dispatchKeyEvent", o("type", "keyUp", "windowsVirtualKeyCode", v, "modifiers", cdpMods(mods)));
    }

    public void sendKeyTyped(char c, long mods) {
        if (c < 32 || c == 127) return;
        send("Input.dispatchKeyEvent", o("type", "char", "text", String.valueOf(c)));
    }

    // ------------------------------------------------------------ image

    /** Images de la page (JPEG) ou de sa vidéo (brutes), envoyées à la carte graphique une fois par image du jeu ({@link #renderTick}). */
    public static class Renderer {
        private record Frame(long at, NativeImage img) {}

        /** Retard des images brutes sur l'heure prévue par la page (ms) : le temps du trajet, calé sur le tampon du son. */
        private static final int VIDEO_DELAY = 90;
        /** En mode fluide, il faut aussi avoir déjà reçu l'image suivante du film. */
        private static final int SMOOTH_DELAY = 110;

        private final java.util.concurrent.ConcurrentLinkedDeque<Frame> queue = new java.util.concurrent.ConcurrentLinkedDeque<>();
        private final java.util.concurrent.ConcurrentLinkedDeque<VideoFeed.Frame> video = new java.util.concurrent.ConcurrentLinkedDeque<>();
        private final VideoSurface surface = new VideoSurface();
        volatile long delayNanos, askedAt = System.currentTimeMillis();
        private volatile boolean released;

        /** Image déjà décodée (fil réseau) : le rendu n'a plus qu'à l'envoyer à la carte graphique. */
        void frame(NativeImage img) {
            queue.add(new Frame(System.nanoTime(), img));
            while (queue.size() > 12 || released) { // le jeu ne suit pas : on jette les plus vieilles
                Frame f = queue.pollFirst();
                if (f == null) break;
                f.img.close();
            }
        }

        /** Image brute (fil de réception). Écran pas regardé : on ralentit la page au lieu de tout recevoir pour rien. */
        void frame(VideoFeed.Frame f) {
            if (released || !VideoFeed.valid(f)) {
                VideoFeed.free(f);
                return;
            }
            video.add(f);
            while (video.size() > 8) {
                VideoFeed.Frame old = video.pollFirst();
                if (old != null) VideoFeed.free(old);
            }
            if (System.currentTimeMillis() - askedAt > 1000) try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {}
        }

        /** Dernière image dont l'heure est venue (en retard de delayNanos pour rester calée sur le son). */
        private NativeImage due() {
            long limit = System.nanoTime() - delayNanos;
            NativeImage pick = null;
            for (Frame f = queue.peekFirst(); f != null && f.at <= limit; f = queue.peekFirst()) {
                queue.pollFirst();
                if (pick != null) pick.close();
                pick = f.img;
            }
            return pick;
        }

        private volatile Look look = Look.PLAIN;

        /** Rendu voulu par l'écran qui montre cette page (à chaque image). */
        public void look(Look l) {
            look = l;
        }

        /** Image du film en préparation : rendue une fois prête. */
        private VideoFeed.Frame making;

        /** Mode fluide : garde les deux images du film qui entourent l'instant montré, et calcule celle d'entre les deux. */
        private void smooth(Look l) {
            double t = clock() - SMOOTH_DELAY;
            boolean worked = false;
            while (true) {
                boolean late = surface.newest() < t; // l'image d'après est due : on finit de la préparer tout de suite
                if (late && surface.ready()) {
                    surface.advance();
                    continue;
                }
                if (surface.ready() || worked && !late) break;
                if (making == null) {
                    // En retard de plusieurs images : seules les deux dernières comptent
                    while (video.size() > 2 && video.stream().skip(2).findFirst().map(x -> x.time <= t).orElse(false)) VideoFeed.free(video.pollFirst());
                    making = video.pollFirst();
                    if (making == null) break;
                }
                if (surface.step(making, l)) {
                    VideoFeed.free(making);
                    making = null;
                }
                worked = true;
                if (!VideoSurface.usable()) break;
            }
            surface.blend(t);
        }

        private VideoFeed.Frame dueVideo() {
            double limit = clock() - VIDEO_DELAY;
            VideoFeed.Frame pick = null;
            for (VideoFeed.Frame f = video.peekFirst(); f != null && (f.time <= limit || f.time > limit + 1000); f = video.peekFirst()) {
                video.pollFirst();
                if (pick != null) VideoFeed.free(pick);
                pick = f;
            }
            return pick;
        }

        void update() {
            Look l = look;
            if (l.smooth() && !VideoSurface.slow()) {
                if (System.currentTimeMillis() - askedAt < 1000) smooth(l);
            } else {
                VideoFeed.Frame f = dueVideo();
                if (f != null) {
                    if (making != null) VideoFeed.free(making);
                    making = null;
                    surface.video(f, l);
                    VideoFeed.free(f);
                }
            }
            NativeImage img = due();
            if (img != null) surface.image(img);
        }

        public int getTextureID() {
            askedAt = System.currentTimeMillis();
            return surface.id();
        }

        /** Taille réelle de la texture (celle de la vidéo, jusqu'à 3840 x 2160). */
        public int width() {
            return surface.width();
        }

        public int height() {
            return surface.height();
        }

        void release() {
            released = true;
            for (Frame f; (f = queue.pollFirst()) != null; ) f.img.close();
            for (VideoFeed.Frame f; (f = video.pollFirst()) != null; ) VideoFeed.free(f);
            com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(() -> {
                if (making != null) VideoFeed.free(making);
                making = null;
                surface.delete();
            });
        }
    }

    // ------------------------------------------------------------ images brutes de la vidéo

    private static double clockShift = Double.NaN;

    /** Heure (ms) régulière au millième, calée doucement sur celle de Chrome : celle du système avance par sauts. */
    private static double clock() {
        double n = System.nanoTime() / 1e6, o = System.currentTimeMillis() - n;
        clockShift = Double.isNaN(clockShift) || Math.abs(o - clockShift) > 50 ? o : clockShift + (o - clockShift) * 0.01;
        return n + clockShift;
    }

    private static final java.util.Set<WebBrowser> LIVE = ConcurrentHashMap.newKeySet();
    private final String token = java.util.UUID.randomUUID().toString().replace("-", "");
    /** Dernière image brute reçue ; capture de la page coupée pendant ce temps ; page montrée jusque-là après un appui. */
    private volatile long rawAt, holdUntil;
    private volatile boolean castOff;

    /**
     * Télés, écrans et cinéma : quand une vidéo remplit la page, ses images arrivent sans compression, jusqu'en 4K, au lieu de la capture JPEG.
     * {@code max} : meilleure qualité demandée à YouTube (2160, 1440, 1080 ou 720).
     */
    public void fastVideo(int max) {
        fastVideo(max, false);
    }

    /**
     * À appeler dès la création de l'onglet : YouTube interdit la liaison avec le jeu aux pages ouvertes avant.
     * {@code demande} : images brutes seulement quand {@link com.minephone.client.Clip} les réclame.
     */
    public void fastVideo(int max, boolean demande) {
        int p = VideoSurface.usable() ? VideoFeed.start() : 0;
        if (p == 0) return;
        try (var in = WebBrowser.class.getResourceAsStream("/assets/multimedia/web/feed.js")) {
            String js = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("__PORT__", String.valueOf(p)).replace("__TOKEN__", token).replace("__MAX__", "hd" + max).replace("__SEUL__", String.valueOf(demande));
            VideoFeed.listen(token, f -> {
                if (!VideoSurface.usable()) {
                    VideoFeed.free(f);
                    return;
                }
                rawAt = System.currentTimeMillis();
                if (!castOff) {
                    castOff = true;
                    send("Page.stopScreencast", null);
                }
                renderer.frame(f);
            });
            send("Page.setBypassCSP", o("enabled", true));
            send("Page.addScriptToEvaluateOnNewDocument", o("source", js));
            executeJavaScript(js, "", 0);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("MinePhone : images brutes indisponibles", e);
        }
    }

    /** Une vidéo est déjà passée depuis le dernier changement de page. */
    public boolean seenVideo() {
        return rawAt != 0;
    }

    /** Une image de la vidéo est arrivée depuis moins de {@code ms}. */
    public boolean videoWithin(long ms) {
        return System.currentTimeMillis() - rawAt < ms;
    }

    /** Vidéo encodée de cette page (voir {@link #cast}), sur le fil de réception. */
    public void onCast(Consumer<byte[]> sink) {
        VideoFeed.onCast(token, sink);
    }

    /** À rappeler au moins toutes les 2 s tant que la vidéo doit être encodée pour les autres joueurs. */
    public void cast() {
        executeJavaScript("window.__mmV&&(__mmV.cast=Date.now())", "", 0);
    }

    /** Morceau reçu d'un autre joueur, à décoder par cette page (cinema/relay.html). */
    public boolean decode(byte[] coded) {
        return VideoFeed.give(token, coded);
    }

    /** Quelqu'un agit sur la page : on la montre en entier (menus, barre de lecture) pendant 4 s, puis la vidéo seule revient. */
    public void touch() {
        if (castOff && holdUntil == 0) executeJavaScript("window.__mmV&&(__mmV.hold=true)", "", 0);
        if (castOff || holdUntil != 0) holdUntil = System.currentTimeMillis() + 4000;
    }

    /** Une fois par image du jeu, sur le fil de rendu. */
    public static void renderTick() {
        long now = System.currentTimeMillis();
        for (WebBrowser b : LIVE) {
            b.renderer.update();
            if (b.holdUntil != 0 && now > b.holdUntil) {
                b.holdUntil = 0;
                b.executeJavaScript("window.__mmV&&(__mmV.hold=false)", "", 0);
            }
            if (b.castOff && now - b.rawAt > 700 && now - b.renderer.askedAt < 1000) { // plus de vidéo plein écran : la capture reprend
                b.castOff = false;
                b.screencast();
            }
        }
    }
}
