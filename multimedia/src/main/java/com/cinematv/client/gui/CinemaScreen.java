package com.cinematv.client.gui;

import com.cinematv.CinemaTV;
import com.cinematv.block.CinemaDeviceBlockEntity;
import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.NamedDevice;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.cinema.CineTime;
import com.cinematv.cinema.CinemaRoom;
import com.cinematv.cinema.CinemaServer;
import com.cinematv.client.BrowserTexture;
import com.cinematv.client.MediaCache;
import com.cinematv.client.cinema.CinemaClient;
import com.cinematv.media.MediaNames;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minephone.client.web.Web;
import com.minephone.client.web.WebBrowser;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Logiciel de gestion du cinéma : une page HTML (assets/multimedia/cinema/pc.html) affichée en plein écran.
 * Le jeu lui envoie l'état de la salle, elle renvoie les demandes de l'utilisateur en JSON.
 */
public class CinemaScreen extends Screen {
    private static final ResourceLocation TEX = new ResourceLocation(CinemaTV.MODID, "browser/cinema_pc");

    private final Screen parent;
    /** Ordinateur utilisé, et salle affichée (une autre salle proche peut être choisie). */
    private final BlockPos pc;
    private BlockPos room;
    private WebBrowser browser;
    private int resW, resH, ticks;
    private String sent = "";
    /** PC de gestion : cinéma et boîte de nuit. La régie n'a que le cinéma. Le dernier côté ouvert est retenu. */
    private static boolean club = true;
    private boolean general;
    /** Bouton de souris enfoncé sur la page : elle suit le curseur même s'il sort. */
    private boolean dragging;

    public CinemaScreen(Screen parent, BlockPos pc) {
        super(Component.literal("Gestion du cinéma"));
        this.parent = parent;
        this.pc = pc.immutable();
        this.room = this.pc;
    }

    private ClubDeviceBlockEntity computer(BlockPos p) {
        return minecraft.level != null && minecraft.level.getBlockEntity(p) instanceof ClubDeviceBlockEntity c && c.cinema != null ? c : null;
    }

    /** Salles proches. Un PC de gestion n'en devient une lui-même que s'il n'y a aucune régie. */
    private List<ClubDeviceBlockEntity> rooms() {
        List<ClubDeviceBlockEntity> out = new ArrayList<>();
        for (BlockPos p : ClubDeviceBlockEntity.CLIENT_CINEMA) {
            ClubDeviceBlockEntity c = computer(p);
            if (c != null && c.cinema.enabled && p.distSqr(pc) <= 64 * 64) out.add(c);
        }
        out.sort(Comparator.comparingDouble(c -> c.getBlockPos().distSqr(pc)));
        return out;
    }

    @Override
    protected void init() {
        general = minecraft.level.getBlockState(pc).getBlock() instanceof ClubDeviceBlock b && b.kind == ClubDeviceBlock.Kind.COMPUTER;
        if (browser == null) {
            MediaCache.get().refresh();
            com.minephone.client.ClientBiz.request();
            List<ClubDeviceBlockEntity> rooms = rooms();
            if (rooms.isEmpty()) { // PC de gestion sans aucune salle autour : rien à choisir
                if (!general) ask("hello");
            } else if (rooms.stream().noneMatch(c -> c.getBlockPos().equals(room))) room = rooms.get(0).getBlockPos();
        }
        open();
        if (browser == null)
            addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(width / 2 - 50, height - 30, 100, 20).build());
    }

    private void ask(String action) {
        JsonObject j = new JsonObject();
        j.addProperty("a", action);
        CinemaClient.send(room, j);
    }

    /** La page est rendue aux pixels de la fenêtre (1920 au plus) : texte net. */
    private void open() {
        int fw = minecraft.getWindow().getWidth(), fh = minecraft.getWindow().getHeight();
        double k = Math.min(1, 1920.0 / Math.max(1, fw));
        int w = Math.max(640, (int) (fw * k)), h = Math.max(360, (int) (fh * k));
        if (browser != null) {
            if (w != resW || h != resH) browser.resize(resW = w, resH = h);
            return;
        }
        if (!Web.isInitialized()) return;
        resW = w;
        resH = h;
        browser = Web.createBrowser(CinemaClient.page("pc"), false, w, h);
        browser.onMessage(m -> minecraft.execute(() -> message(m)));
        browser.setFocus(true);
        minecraft.getTextureManager().register(TEX, new BrowserTexture(browser.getRenderer()));
        clearWidgets();
    }

    @Override
    public void tick() {
        ticks++;
        if (browser != null && !browser.alive()) shut(); // navigateur relancé
        if (browser == null) open();
        if (browser == null || ticks % 4 != 0) return;
        String s = state().toString();
        if (s.equals(sent) && ticks % 40 != 0) return;
        sent = s;
        browser.executeJavaScript("window.pcState&&pcState(" + s + ")", "", 0);
    }

    // ------------------------------------------------------------------ page -> jeu

    private void message(String m) {
        if (minecraft.screen != this) return;
        try {
            JsonObject j = JsonParser.parseString(m).getAsJsonObject();
            switch (j.get("a").getAsString()) {
                case "close" -> onClose();
                case "room" -> room = BlockPos.of(Long.parseLong(j.get("d").getAsString()));
                case "webopen" -> {
                    ClubDeviceBlockEntity c = computer(room);
                    if (c == null) return;
                    if (c.cinema.running()) c.cinema.note = "Une séance est en cours : arrête-la avant d'ouvrir une page.";
                    else minecraft.setScreen(new CinemaWebScreen(this, room, j.has("q") ? j.get("q").getAsString() : null));
                }
                case "import" -> MediaCache.get().pickAndUpload();
                case "refresh" -> MediaCache.get().refresh();
                case "view" -> {
                    club = j.get("club").getAsBoolean();
                    if (!club && rooms().isEmpty()) ask("hello");
                }
                case "vox" -> blocks();
                case "c_cfg", "c_name", "c_spk", "c_open" -> ClubPanel.handle(this, j);
                default -> CinemaClient.send(room, j);
            }
        } catch (RuntimeException e) {
            CinemaTV.LOGGER.warn("Gestion du cinéma : {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ jeu -> page

    /** Les blocs autour des enceintes, à la demande de la page : trop lourds pour repartir avec chaque état. */
    private void blocks() {
        BlockPos from = general && club ? pc : room;
        JsonObject o = RoomBlocks.scan(minecraft.level, from, RoomBlocks.sources(minecraft.level, from, general && club));
        o.addProperty("k", general && club ? "club" : Long.toString(room.asLong()));
        browser.executeJavaScript("window.pcVox&&pcVox(" + o + ")", "", 0);
    }

    private JsonObject state() {
        JsonObject j = new JsonObject();
        j.addProperty("general", general);
        j.addProperty("club", general && club);
        if (general && club) {
            boolean member = !com.minephone.client.ClientBiz.of("club").isEmpty();
            j.addProperty("clubBiz", member);
            if (member) j.add("dev", ClubPanel.devices(minecraft.level, pc));
            return j;
        }
        JsonArray rs = new JsonArray();
        for (ClubDeviceBlockEntity c : rooms()) {
            JsonObject o = new JsonObject();
            o.addProperty("d", Long.toString(c.getBlockPos().asLong()));
            o.addProperty("n", CinemaClient.roomName(c));
            o.addProperty("on", c.cinema.running());
            rs.add(o);
        }
        j.add("rooms", rs);
        j.addProperty("room", Long.toString(room.asLong()));
        long shift = Math.round(CinemaClient.offset() / 10.0) * 10;

        JsonArray lib = new JsonArray();
        for (MediaCache.Item i : MediaCache.get().list()) {
            if (!MediaNames.video(i.name())) continue;
            JsonObject o = new JsonObject();
            String uri = MediaCache.get().cachedUri(i.name());
            o.addProperty("f", i.name());
            String series = MediaNames.series(i.name()), season = MediaNames.season(i.name());
            o.addProperty("n", CinemaClient.title(i.name()));
            o.addProperty("e", MediaNames.title(i.name())); // titre court, sous le nom de son groupe
            o.addProperty("g", series.isEmpty() ? "Films" : series + (season.isEmpty() ? "" : " · " + season));
            o.addProperty("d", i.dur());
            o.addProperty("s", i.size());
            o.addProperty("u", uri == null ? "" : uri);
            lib.add(o);
        }
        j.add("lib", lib);
        j.addProperty("upload", MediaCache.get().uploadStatus());

        ClubDeviceBlockEntity c = computer(room);
        boolean biz = !com.minephone.client.ClientBiz.of("cinema").isEmpty();
        j.addProperty("biz", biz);
        // Réservé aux membres de l'entreprise de la salle (le serveur vérifie chaque demande) ; un admin peut dépanner
        boolean ok = c != null && c.cinema.enabled && !c.cinema.company.isEmpty()
                && (com.minephone.client.ClientBiz.of("cinema").stream().anyMatch(b -> b.getString("id").equals(c.cinema.company)) || minecraft.player.hasPermissions(2));
        if (!ok) {
            if (biz && ticks % 20 == 0 && (c == null || !c.cinema.enabled || c.cinema.company.isEmpty())) ask("hello");
            return j;
        }
        CinemaRoom r = c.cinema;
        j.addProperty("name", CinemaClient.roomName(c));
        j.addProperty("rows", r.rows);
        j.addProperty("cols", r.cols);
        j.addProperty("start", r.start == 0 ? 0 : r.start - shift);
        j.addProperty("paused", r.pausedAt);
        j.addProperty("phase", r.phase.ordinal());
        j.addProperty("gap", CinemaRoom.GAP);
        j.addProperty("ready", r.ready);
        j.addProperty("present", r.present);
        if (r.webOn()) {
            JsonObject w = new JsonObject();
            String host = r.web.replaceFirst("(?i)^https?://(www\\.)?", "").replaceFirst("[/?#].*$", "");
            w.addProperty("n", host);
            w.addProperty("show", r.webShow);
            w.addProperty("clean", r.webClean);
            w.addProperty("name", r.webName);
            w.addProperty("image", r.webImage);
            w.addProperty("mine", minecraft.player.getUUID().equals(r.webBy));
            j.add("web", w);
        }
        j.addProperty("note", r.note);
        JsonArray q = new JsonArray();
        for (int i = 0; i < r.queue.size(); i++) {
            JsonObject o = new JsonObject();
            o.addProperty("n", CinemaClient.title(r.queue.get(i)));
            o.addProperty("d", r.durs[i]);
            q.add(o);
        }
        j.add("queue", q);
        JsonArray ads = new JsonArray();
        r.ads.forEach(ads::add);
        j.add("ads", ads);
        long world = CineTime.now(minecraft.level);
        JsonArray shows = new JsonArray();
        for (CinemaRoom.Show s : r.shows) {
            JsonObject o = new JsonObject();
            o.addProperty("id", s.id);
            o.addProperty("f", s.film);
            o.addProperty("n", CinemaClient.title(s.film));
            o.addProperty("ads", s.ads);
            o.addProperty("on", s.on);
            o.addProperty("when", CineTime.day(s.next, world) + " à " + CineTime.hour(s.next));
            o.addProperty("days", s.days);
            o.addProperty("sell", s.sell);
            o.addProperty("price", s.price);
            o.addProperty("sold", s.sold);
            shows.add(o);
        }
        j.add("shows", shows);
        // Calendrier du monde : jours à venir, semaine et heure affichée
        JsonArray days = new JsonArray(), week = new JsonArray();
        long today = Math.floorDiv(world, CineTime.DAY);
        for (long d = today; d < today + 60; d++) {
            JsonObject o = new JsonObject();
            o.addProperty("v", d);
            o.addProperty("n", d == today ? "Aujourd'hui" : CineTime.date(d * CineTime.DAY).weekdayName() + " " + CineTime.date(d * CineTime.DAY).day() + " " + CineTime.date(d * CineTime.DAY).monthName());
            days.add(o);
        }
        for (String w : fr.lapapeterie.temps.WorldCalendar.cfg.weekdays) if (week.size() < 7) week.add(w);
        j.add("cal", days);
        j.add("week", week);
        j.addProperty("clock", CineTime.date(world).full() + ", " + CineTime.hour(world));

        JsonArray scenes = new JsonArray();
        for (int[] s : r.scenes) {
            JsonArray a = new JsonArray();
            for (int v : s) a.add(v);
            scenes.add(a);
        }
        JsonArray groups = new JsonArray();
        for (int z = 0; z < CinemaRoom.GROUPS; z++) {
            if (r.groups[z].isEmpty()) continue;
            JsonObject o = new JsonObject();
            o.addProperty("z", z);
            o.addProperty("n", r.groups[z]);
            o.addProperty("v", r.to[z]);
            groups.add(o);
        }
        j.add("groups", groups);
        j.addProperty("maxGroups", CinemaRoom.GROUPS);
        j.add("scenes", scenes);
        j.addProperty("curtains", r.curtains);
        j.addProperty("curtain", r.curtain);
        j.addProperty("auto", r.auto);
        j.addProperty("fade", r.fade);
        j.addProperty("credits", r.credits);

        j.addProperty("vol", r.volume);
        j.addProperty("adsVol", r.adsVolume);
        JsonArray eq = new JsonArray();
        for (int v : r.fx.eq) eq.add(v);
        j.add("eq", eq);
        j.addProperty("rev", r.fx.reverb);
        JsonArray atmos = new JsonArray();
        for (int v : r.atmos) atmos.add(v);
        j.add("atmos", atmos);
        j.addProperty("rumble", r.rumble);
        j.addProperty("slate", r.slate);
        j.addProperty("msg", r.message);
        j.addProperty("cover", r.cover);
        j.addProperty("test", r.test);
        devices(j);
        return j;
    }

    public static final int HERE = 0, AWAY = 1, ELSEWHERE = 2;

    /** Où est un appareil pour cette salle : à elle ou dedans, libre et hors de toute salle, ou dans une autre salle (jamais montré). */
    public static int place(net.minecraft.world.level.Level level, BlockPos room, BlockPos p, BlockPos linked) {
        if (room.equals(linked)) return HERE;
        BlockPos at = com.cinematv.cinema.CinemaZone.of(level, room).room(p);
        return room.equals(at) ? HERE : at == null && linked == null ? AWAY : ELSEWHERE;
    }

    /** Nom de l'autre salle à laquelle un appareil est relié, "" s'il est libre ou à celle-ci. */
    public static String other(BlockPos room, BlockPos linked) {
        if (linked == null || linked.equals(room)) return "";
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(linked) instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled ? CinemaClient.roomName(c) : "autre source";
    }

    private void devices(JsonObject j) {
        JsonArray lights = new JsonArray(), speakers = new JsonArray(), screens = new JsonArray(), stage = new JsonArray();
        List<BlockEntity> all = CinemaServer.around(minecraft.level, room);
        boolean screen = all.stream().anyMatch(b -> (b instanceof ScreenBlockEntity || b instanceof VideoScreenBlockEntity) && room.equals(CinemaServer.linked(b)));
        int far = 0;
        all.sort(Comparator.comparingDouble((BlockEntity b) -> b.getBlockPos().distSqr(room)).thenComparingLong(b -> b.getBlockPos().asLong()));
        for (BlockEntity be : all) {
            JsonObject o = new JsonObject();
            BlockPos p = be.getBlockPos(), l = CinemaServer.linked(be);
            o.addProperty("d", Long.toString(p.asLong()));
            o.addProperty("at", p.getX() + ", " + p.getY() + ", " + p.getZ());
            int place = place(minecraft.level, room, p, l);
            // Salle sans écran : on peut encore choisir le sien parmi ceux qui sont libres
            if (place == AWAY && !screen && l == null && (be instanceof ScreenBlockEntity || be instanceof VideoScreenBlockEntity)) place = HERE;
            if (place == ELSEWHERE || place == AWAY && ++far > 60) continue;
            o.addProperty("in", room.equals(l));
            o.addProperty("out", place == AWAY);
            o.addProperty("other", other(room, l));
            if (be instanceof CinemaDeviceBlockEntity c) {
                o.addProperty("k", c.kind().name());
                if (c.kind().light()) {
                    o.addProperty("z", c.zone);
                    o.addProperty("t", c.trim);
                    o.addProperty("rgb", c.rgb);
                    lights.add(o);
                } else {
                    o.addProperty("w", c.width);
                    o.addProperty("h", c.height);
                    stage.add(o);
                }
            } else if (be instanceof ClubDeviceBlockEntity c && c.kind().isSpeaker()) {
                o.addProperty("v", c.spkVolume);
                o.addProperty("atmos", c.kind().atmos());
                o.addProperty("f", c.fadeDist);
                JsonArray z = new JsonArray();
                for (int i : c.zone()) z.add(i);
                o.add("zone", z);
                xyz(o, p);
                speakers.add(o);
            } else if (be instanceof VideoScreenBlockEntity v) {
                o.addProperty("w", v.width);
                o.addProperty("h", v.height);
                o.addProperty("max", v.maxSize());
                JsonObject pic = new JsonObject();
                pic.addProperty("curve", v.curve);
                pic.addProperty("oled", v.look.oled());
                pic.addProperty("vivid", v.look.vivid());
                pic.addProperty("sharp", v.look.sharp());
                pic.addProperty("smooth", v.look.smooth());
                o.add("pic", pic);
                xyz(o, p);
                screens.add(o);
            } else if (be instanceof ScreenBlockEntity s) {
                boolean tv = s.getBlockState().getBlock() instanceof com.cinematv.block.TvBlock;
                o.addProperty("w", s.getWidth());
                o.addProperty("h", s.getHeight());
                o.addProperty("max", tv ? 0 : ScreenBlockEntity.MAX_SIZE);
                xyz(o, p);
                screens.add(o);
            } else continue;
            o.addProperty("n", NamedDevice.displayName(minecraft.level, p));
        }
        j.add("lights", lights);
        j.add("speakers", speakers);
        j.add("screens", screens);
        j.add("stage", stage);
        JsonArray me = new JsonArray();
        var at = minecraft.player.position();
        for (double v : new double[]{at.x - room.getX() - 0.5, at.y - room.getY(), at.z - room.getZ() - 0.5}) me.add(Math.round(v * 10) / 10.0);
        j.add("me", me);
    }

    /** Place par rapport à l'ordinateur ; {@code side} : l'écran s'étend du nord au sud. */
    private void xyz(JsonObject o, BlockPos p) {
        o.addProperty("x", p.getX() - room.getX());
        o.addProperty("y", p.getY() - room.getY());
        o.addProperty("z", p.getZ() - room.getZ());
        var st = minecraft.level.getBlockState(p);
        if (st.hasProperty(com.cinematv.block.ScreenBlock.FACING)) o.addProperty("side", st.getValue(com.cinematv.block.ScreenBlock.FACING).getAxis() == net.minecraft.core.Direction.Axis.X);
    }

    // ------------------------------------------------------------------ souris, clavier, dessin

    private int px(double x) {
        return (int) (x * resW / width);
    }

    private int py(double y) {
        return (int) (y * resH / height);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (browser == null) return super.mouseClicked(mx, my, b);
        dragging = true;
        browser.sendMouseMove(px(mx), py(my));
        browser.sendMousePress(px(mx), py(my), b);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (browser == null || !dragging) return super.mouseReleased(mx, my, b);
        dragging = false;
        browser.sendMouseRelease(px(mx), py(my), b);
        return true;
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (browser != null) browser.sendMouseMove(px(mx), py(my));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (browser != null) browser.sendMouseMove(px(mx), py(my));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (browser != null) browser.sendMouseWheel(px(mx), py(my), d, 0);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (browser == null) return super.keyPressed(key, scan, mods);
        browser.sendKeyPress(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (browser != null) browser.sendKeyRelease(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (browser != null && c != 0) browser.sendKeyTyped(c, mods);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xFF0E0C0B);
        if (browser != null) {
            g.blit(TEX, 0, 0, width, height, 0f, 0f, resW, resH, resW, resH);
            return;
        }
        String s = Web.loggingIn() ? "Ferme d'abord la fenêtre du navigateur ouverte sur ton PC."
                : ticks < 200 ? "Démarrage du logiciel…" : "Il faut Chrome, Edge ou un navigateur équivalent sur ce PC pour ouvrir le logiciel.";
        g.drawCenteredString(font, s, width / 2, height / 2 - 4, 0xFFD8CFC6);
        super.render(g, mx, my, pt);
    }

    private void shut() {
        if (browser == null) return;
        minecraft.getTextureManager().release(TEX);
        browser.close();
        browser = null;
        sent = "";
    }

    @Override
    public void removed() {
        shut();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
