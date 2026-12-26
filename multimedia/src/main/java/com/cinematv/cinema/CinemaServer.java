package com.cinematv.cinema;

import com.cinematv.block.CinemaDeviceBlock;
import com.cinematv.block.CinemaDeviceBlockEntity;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.NamedDevice;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.media.MediaStore;
import com.cinematv.network.CinemaPacket;
import com.cinematv.network.ModNetwork;
import com.cinematv.forge.PacketDistributor;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Côté serveur : fait vivre les salles (séances, lumières, rideau) et applique les demandes du logiciel de gestion. */
public final class CinemaServer {
    /** Rayon d'une salle autour de son ordinateur (blocs). */
    public static final int RANGE = 48, RANGE_Y = 32;
    /** Vidéos déjà téléchargées par chaque joueur. */
    private static final Map<UUID, Set<String>> READY = new ConcurrentHashMap<>();
    private static final int LIGHT_TICKS = 8;

    /** Appareils de tout type autour d'un ordinateur (serveur comme client). */
    public static List<BlockEntity> around(Level level, BlockPos pos) {
        List<BlockEntity> out = new ArrayList<>();
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4, r = RANGE / 16 + 1;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (!level.hasChunk(cx + dx, cz + dz)) continue;
                for (BlockEntity be : level.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (Math.abs(p.getX() - pos.getX()) <= RANGE && Math.abs(p.getZ() - pos.getZ()) <= RANGE
                            && Math.abs(p.getY() - pos.getY()) <= RANGE_Y) out.add(be);
                }
            }
        return out;
    }

    /** Ordinateur auquel un appareil est relié, ou null. */
    public static BlockPos linked(BlockEntity be) {
        if (be instanceof CinemaDeviceBlockEntity d) return d.room;
        if (be instanceof VideoScreenBlockEntity v) return v.booth;
        if (be instanceof ScreenBlockEntity s) return s.hasSource() ? s.sourceBooth : null;
        if (be instanceof ClubDeviceBlockEntity c && c.kind().isSpeaker()) return c.linkedSource;
        return null;
    }

    private static boolean linkable(BlockEntity be) {
        return be instanceof CinemaDeviceBlockEntity || be instanceof VideoScreenBlockEntity || be instanceof ScreenBlockEntity
                || be instanceof ClubDeviceBlockEntity c && c.kind().isSpeaker();
    }

    private static void link(BlockEntity be, BlockPos room) {
        if (be instanceof CinemaDeviceBlockEntity d) d.setRoom(room);
        else if (be instanceof VideoScreenBlockEntity v) v.configure(v.width, v.height, room);
        else if (be instanceof ScreenBlockEntity s) {
            if (room != null) s.setSource(room, 0);
            else {
                s.setSource(null, -1);
                s.apply(s.getUrl(), s.getWidth(), s.getHeight(), s.getVolume(), false, null);
            }
        } else if (be instanceof ClubDeviceBlockEntity c) c.setLinkedSource(room);
    }

    /** Cet ordinateur gère une salle ouverte. */
    public static boolean isRoom(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled;
    }

    /**
     * Salle que devrait avoir un appareil quand on demande de relier {@code room}, ou null s'il n'y a rien à changer : libre dans
     * cette salle, posé ici mais relié à une autre, ou relié ici mais posé devant l'écran d'une autre.
     */
    public static BlockPos wanted(Level level, BlockPos room, BlockPos device, BlockPos linked) {
        CinemaZone zone = CinemaZone.of(level, room);
        BlockPos at = zone.room(device);
        if (at == null || at.equals(linked)) return null;
        if (linked == null) return at.equals(room) ? room : null;
        return zone.hall(device) && (at.equals(room) || room.equals(linked)) && isRoom(level, linked) ? at : null;
    }

    /** Relie à la salle les appareils posés dedans, et l'écran « Screen » le plus proche si elle n'en a pas. */
    static int detect(Level level, BlockPos room) {
        int n = 0;
        BlockEntity screen = null;
        boolean hasScreen = false;
        List<BlockEntity> all = around(level, room);
        for (BlockEntity be : all) {
            if (!(be instanceof ScreenBlockEntity || be instanceof VideoScreenBlockEntity)) continue;
            BlockPos l = linked(be);
            hasScreen |= room.equals(l);
            if (l == null && be instanceof VideoScreenBlockEntity
                    && (screen == null || be.getBlockPos().distSqr(room) < screen.getBlockPos().distSqr(room))) screen = be;
        }
        if (!hasScreen && screen != null) {
            link(screen, room);
            n++;
        }
        CinemaZone.forget();
        for (BlockEntity be : all) {
            if (!linkable(be) || be instanceof ScreenBlockEntity || be instanceof VideoScreenBlockEntity) continue;
            BlockPos to = wanted(level, room, be.getBlockPos(), linked(be));
            if (to == null) continue;
            link(be, to);
            n++;
        }
        return n;
    }

    /** L'ordinateur devient la régie d'une salle, avec ce qui est déjà posé autour. */
    public static void enable(Level level, BlockPos pos, ClubDeviceBlockEntity be) {
        be.cinema.enabled = true;
        detect(level, pos);
        be.cinemaChanged();
    }

    /** L'ordinateur est retiré : ses appareils redeviennent libres. */
    public static void release(Level level, BlockPos pos) {
        for (BlockEntity be : around(level, pos)) if (linkable(be) && pos.equals(linked(be))) link(be, null);
        CinemaBook.removed(level, pos);
    }

    /** Salle la plus proche d'un contrôle de billets (clé de {@link CinemaBook}), ou null. */
    public static String roomKey(Level level, BlockPos pos) {
        ClubDeviceBlockEntity best = null;
        for (BlockEntity be : around(level, pos))
            if (be instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled
                    && (best == null || c.getBlockPos().distSqr(pos) < best.getBlockPos().distSqr(pos))) best = c;
        return best == null ? null : CinemaBook.key(level, best.getBlockPos());
    }

    /** Salle où se trouve cet endroit, d'après les murs ; {@code hall} : seulement devant un écran. */
    public static BlockPos roomAt(Level level, BlockPos p, boolean hall) {
        BlockPos best = null;
        for (BlockEntity be : around(level, p))
            if (be instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled
                    && (best == null || c.getBlockPos().distSqr(p) < best.distSqr(p))) best = c.getBlockPos();
        if (best == null) return null;
        CinemaZone zone = CinemaZone.of(level, best);
        return hall && !zone.hall(p) ? null : zone.room(p);
    }

    /** Une lumière qu'on vient de poser rejoint la salle où elle est ; hors d'une salle, elle reste libre. */
    public static void join(Level level, CinemaDeviceBlockEntity d) {
        BlockPos room = roomAt(level, d.getBlockPos(), false);
        if (room != null) d.setRoom(room);
    }

    // ------------------------------------------------------------------ chaque tick

    public static void tick(Level level, BlockPos pos, ClubDeviceBlockEntity be) {
        CinemaRoom room = be.cinema;
        if (room == null || !room.enabled || !(level instanceof ServerLevel sl)) return;
        long t = level.getGameTime() + pos.hashCode();
        long now = System.currentTimeMillis();
        if (t % 5 == 0) {
            String first = room.running() ? room.queue.get(0) : "";
            int players = 0, ready = 0;
            for (ServerPlayer p : sl.players()) {
                if (p.isSpectator() || p.distanceToSqr(pos.getCenter()) > RANGE * RANGE) continue;
                players++;
                if (READY.getOrDefault(p.getUUID(), Set.of()).contains(first)) ready++;
            }
            // Le gérant est parti : plus personne n'envoie la page
            boolean left = room.webBy != null && !(level.getPlayerByUUID(room.webBy) instanceof ServerPlayer w && w.distanceToSqr(pos.getCenter()) < 96 * 96);
            if (left) room.closeWeb();
            if (room.update(now, CineTime.now(level), players, ready, MediaStore::durationMs) | left) {
                be.cinemaChanged();
                CinemaBook.publish(level, pos, name(be), room);
            }
        }
        if (t % 100 == 0) {
            boolean changed = false;
            for (CinemaRoom.Show s : room.shows) {
                int n = s.sell ? CinemaBook.sold(level, pos, s.id) : 0;
                changed |= n != s.sold;
                s.sold = n;
            }
            if (changed) be.cinemaChanged();
        }
        if (t % LIGHT_TICKS == 0) lights(sl, pos, be, room, now);
    }

    private static String name(ClubDeviceBlockEntity be) {
        return be.getDeviceName().isEmpty() ? "Salle" : be.getDeviceName();
    }

    private static void lights(ServerLevel level, BlockPos pos, ClubDeviceBlockEntity be, CinemaRoom room, long now) {
        if (be.cinemaDevices == null || level.getGameTime() - be.cinemaScanAt > 60) {
            be.cinemaScanAt = level.getGameTime();
            be.cinemaDevices = new ArrayList<>();
            for (BlockEntity x : around(level, pos))
                if (x instanceof CinemaDeviceBlockEntity d && pos.equals(d.room)) be.cinemaDevices.add(d.getBlockPos());
        }
        boolean beam = room.phase == CinemaRoom.Phase.ADS || room.phase == CinemaRoom.Phase.FILM || room.phase == CinemaRoom.Phase.CREDITS;
        for (BlockPos p : be.cinemaDevices) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof CinemaDeviceBlockEntity d && room.group(d.zone) != d.zone)
                d.setLight(CinemaRoom.HALL, d.trim, d.rgb); // son groupe a été supprimé
            if (!level.isLoaded(p) || !(level.getBlockEntity(p) instanceof CinemaDeviceBlockEntity d) || !pos.equals(d.room)) continue;
            int want = switch (d.kind()) {
                case PROJECTOR -> beam ? 15 : 0;
                case CURTAIN -> room.curtain ? 15 : 0;
                default -> Math.round(room.light(room.group(d.zone), now) * d.trim / 100f * 0.15f);
            };
            // Voisins non prévenus : seule la lumière change
            if (d.getBlockState().getValue(CinemaDeviceBlock.LEVEL) != want)
                level.setBlock(p, d.getBlockState().setValue(CinemaDeviceBlock.LEVEL, want), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    // ------------------------------------------------------------------ demandes

    public static void handle(ServerPlayer player, CinemaPacket p) {
        try {
            JsonObject j = JsonParser.parseString(p.json()).getAsJsonObject();
            String a = str(j, "a", 16);
            if (a.equals("ping")) {
                JsonObject r = new JsonObject();
                r.addProperty("t", j.get("t").getAsLong());
                r.addProperty("s", System.currentTimeMillis());
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CinemaPacket(p.pos(), r.toString()));
                return;
            }
            if (a.equals("tv") || a.equals("tvok")) {
                tv(player, p.pos(), j, a.equals("tvok"));
                return;
            }
            if (a.equals("shop") || a.equals("shopset")) {
                com.cinematv.shop.CineShop.handle(player, p.pos(), j, a.equals("shopset"));
                return;
            }
            if (a.equals("ready")) {
                Set<String> s = READY.computeIfAbsent(player.getUUID(), k -> new HashSet<>());
                if (s.size() < 500) s.add(str(j, "f", 256));
                return;
            }
            Level level = player.level();
            if (!level.isLoaded(p.pos()) || player.distanceToSqr(p.pos().getCenter()) > 96 * 96
                    || !(level.getBlockEntity(p.pos()) instanceof ClubDeviceBlockEntity be) || be.cinema == null) return;
            if (a.equals("error")) { // signalé par un spectateur dont le navigateur ne lit pas la vidéo
                String f = str(j, "f", 256);
                if (!be.cinema.queue.contains(f)) return;
                be.cinema.note = "« " + f + " » ne peut pas être lu par le navigateur d'un joueur (format non pris en charge : préfère le MP4 H.264/AAC ou le WebM).";
                be.cinemaChanged();
                return;
            }
            if (!allowed(player, be.cinema)) return;
            if (!be.cinema.enabled) enable(level, p.pos(), be);
            if (a.equals("company")) {
                String id = str(j, "id", 32);
                if (!member(player, id)) return;
                if (!id.equals(be.cinema.company) && CinemaBook.sold(level, p.pos(), -1) > 0) be.cinema.note = "Des places sont vendues : impossible de changer d'entreprise.";
                else be.cinema.company = id;
            } else if (a.startsWith("web")) {
                if (a.equals("weburl")) { // navigation : rien d'autre ne change
                    String u = web(j);
                    if (!player.getUUID().equals(be.cinema.webBy) || u.isEmpty()) return;
                    be.cinema.web = u;
                } else web(player, be.cinema, a, j);
            } else action(level, p.pos(), be, a, j);
            be.cinemaChanged();
            if (PROGRAMME.contains(a)) CinemaBook.publish(level, p.pos(), name(be), be.cinema);
        } catch (RuntimeException e) {
            com.cinematv.CinemaTV.LOGGER.warn("Cinéma : demande refusée de {} : {}", player.getName().getString(), e.toString());
        }
    }

    /** Adresse d'une vraie page web, sinon "". */
    private static String web(JsonObject j) {
        String u = ScreenBlockEntity.sanitizeUrl(str(j, "url", ScreenBlockEntity.MAX_URL + 1));
        return u.toLowerCase(java.util.Locale.ROOT).startsWith("http") ? u : "";
    }

    private static void web(ServerPlayer player, CinemaRoom r, String a, JsonObject j) {
        switch (a) {
            case "web" -> {
                String u = web(j);
                if (u.isEmpty()) return;
                if (r.running()) {
                    r.note = "Une séance est en cours : arrête-la avant d'ouvrir une page.";
                    return;
                }
                boolean mine = player.getUUID().equals(r.webBy);
                r.web = u;
                r.webBy = player.getUUID();
                if (!mine) r.webShow = false;
            }
            case "webshow" -> { if (r.webOn()) r.webShow = j.get("on").getAsBoolean(); }
            case "webclean" -> r.webClean = j.get("on").getAsBoolean();
            case "webname" -> { if (r.webOn()) r.webName = str(j, "v", CinemaRoom.MAX_NAME).replaceAll("[\\p{Cntrl}§]", "").strip(); }
            case "webimage" -> {
                String u = str(j, "v", com.cinematv.block.CineSignBlockEntity.MAX_URL + 1).strip();
                if (r.webOn()) r.webImage = com.cinematv.block.CineSignBlockEntity.url(u.contains(".") && !u.contains("://") ? "https://" + u : u);
            }
            case "webstop" -> r.closeWeb();
            default -> {}
        }
    }

    /** Télés : dernier signe de chaque spectateur qui lit la vidéo chez lui. */
    private static final Map<String, Map<UUID, Long>> WATCHING = new ConcurrentHashMap<>();

    /** Celui qui contrôle l'écran dit où en est sa vidéo (toutes les 2 s) ; les spectateurs disent s'ils la lisent eux-mêmes. */
    private static void tv(ServerPlayer p, BlockPos pos, JsonObject j, boolean ok) {
        ServerLevel level = (ServerLevel) p.level();
        if (!level.isLoaded(pos) || p.distanceToSqr(pos.getCenter()) > 160 * 160 || !(level.getBlockEntity(pos) instanceof ScreenBlockEntity s)) return;
        long now = System.currentTimeMillis();
        Map<UUID, Long> seen = WATCHING.computeIfAbsent(CinemaBook.key(level, pos), k -> new ConcurrentHashMap<>());
        if (ok) {
            seen.put(p.getUUID(), now);
            return;
        }
        if (!p.getUUID().equals(s.getController())) return;
        seen.values().removeIf(t -> now - t > 4_000);
        String key = ScreenBlockEntity.cleanReplay(str(j, "k", 300));
        long t0 = j.get("t0").getAsLong(), paused = j.get("p").getAsLong();
        boolean relay = false;
        for (ServerPlayer o : level.players())
            relay |= o != p && o.distanceToSqr(pos.getCenter()) < 128 * 128 && (key.isEmpty() || !seen.containsKey(o.getUUID()));
        if (!key.equals(s.replay) || relay != s.relay || (paused >= 0) != (s.replayPaused >= 0) || Math.abs(t0 - s.replayT0) > 250 && paused < 0
                || paused >= 0 && Math.abs(paused - s.replayPaused) > 250) s.setReplay(key, t0, paused, relay);
    }

    /** Demandes qui changent ce que voit la billetterie. */
    private static final Set<String> PROGRAMME = Set.of("company", "addshow", "delshow", "onshow", "ads", "seats", "name");

    /** Le joueur fait partie de cette entreprise de cinéma, acceptée par la mairie. */
    private static boolean member(ServerPlayer p, String id) {
        return com.minephone.api.BusinessApi.businessesOf(p.server, p.getUUID()).stream().anyMatch(b -> b.id().equals(id) && b.type().equals("cinema"));
    }

    /**
     * Gérer une salle demande une entreprise de cinéma. Une salle sans entreprise (ou dont l'entreprise a fermé) prend la seule
     * que le joueur possède ; s'il en a plusieurs, il choisit dans le logiciel. Un admin peut dépanner une salle déjà attribuée.
     */
    private static boolean allowed(ServerPlayer p, CinemaRoom r) {
        if (!r.company.isEmpty() && com.minephone.api.BusinessApi.get(p.server, r.company) != null)
            return member(p, r.company) || p.hasPermissions(2);
        var mine = com.minephone.api.BusinessApi.businessesOf(p.server, p.getUUID()).stream().filter(b -> b.type().equals("cinema")).toList();
        if (mine.isEmpty()) return false;
        r.company = mine.get(0).id();
        return true;
    }

    public static void forget(UUID player) {
        READY.remove(player);
    }

    private static String str(JsonObject j, String k, int max) {
        String s = j.has(k) ? j.get(k).getAsString() : "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static int num(JsonObject j, String k, int min, int max) {
        return Mth.clamp(j.get(k).getAsInt(), min, max);
    }

    private static void action(Level level, BlockPos pos, ClubDeviceBlockEntity be, String a, JsonObject j) {
        CinemaRoom r = be.cinema;
        long now = System.currentTimeMillis();
        switch (a) {
            case "hello" -> {}
            // séance
            case "launch" -> {
                if (r.begin(str(j, "film", 256), j.get("ads").getAsBoolean(), 0, now, MediaStore::durationMs)) r.note = MediaStore.silentWarning(str(j, "film", 256));
            }
            case "stop" -> r.cancel(CineTime.now(level));
            case "pause" -> r.pause(now);
            case "resume" -> r.resume(now);
            case "seek" -> r.seek(j.get("v").getAsLong(), now);
            case "note" -> r.note = "";
            // programme
            case "ads" -> {
                List<String> l = new ArrayList<>();
                for (JsonElement e : j.getAsJsonArray("list")) {
                    String n = MediaStore.clean(e.getAsString());
                    if (n != null && l.size() < CinemaRoom.MAX_ADS && MediaStore.durationMs(n) > 0) l.add(n);
                }
                r.ads.clear();
                r.ads.addAll(l);
            }
            case "addshow" -> {
                String f = MediaStore.clean(str(j, "film", 256));
                r.note = f == null || MediaStore.durationMs(f) <= 0 ? "Cette vidéo n'a pas de durée lisible : elle ne peut pas être programmée."
                        : r.addShow(f, j.get("ads").getAsBoolean(), j.get("day").getAsLong(), num(j, "min", 0, 1439), num(j, "days", 0, 127),
                                j.get("sell").getAsBoolean(), num(j, "price", 0, 1_000_000), CineTime.now(level));
                if (r.note.isEmpty()) r.note = MediaStore.silentWarning(f);
            }
            case "delshow" -> r.shows.removeIf(s -> s.id == j.get("id").getAsInt());
            case "onshow" -> r.shows.stream().filter(s -> s.id == j.get("id").getAsInt()).forEach(s -> s.on = j.get("on").getAsBoolean());
            case "seats" -> {
                if (CinemaBook.sold(level, pos, -1) > 0) r.note = "Des places sont déjà vendues : le plan de salle ne peut pas changer.";
                else {
                    r.rows = num(j, "rows", 1, 12);
                    r.cols = num(j, "cols", 1, 16);
                }
            }
            // lumières
            case "dim" -> { // salle et allées ensemble (application « Ambiance » du téléphone)
                int[] goal = r.to.clone();
                goal[CinemaRoom.HALL] = num(j, "h", 0, 100);
                goal[CinemaRoom.AISLE] = num(j, "l", 0, 100);
                r.dim(goal, num(j, "ms", 1, 30_000), now);
            }
            case "gdim" -> r.dim(num(j, "z", 0, CinemaRoom.GROUPS - 1), num(j, "v", 0, 100), 400, now);
            case "gadd" -> {
                int z = r.addGroup(str(j, "n", NamedDevice.MAX_NAME), now);
                if (z < 0) r.note = "Pas plus de " + CinemaRoom.GROUPS + " groupes.";
                else {
                    j.addProperty("z", z);
                    lamps(level, pos, be, j);
                }
            }
            case "gname" -> {
                String n = str(j, "n", NamedDevice.MAX_NAME).strip();
                if (!n.isEmpty()) r.groups[num(j, "z", CinemaRoom.AISLE + 1, CinemaRoom.GROUPS - 1)] = n;
            }
            case "gdel" -> r.groups[num(j, "z", CinemaRoom.AISLE + 1, CinemaRoom.GROUPS - 1)] = "";
            case "lights" -> lamps(level, pos, be, j);
            case "scene" -> r.scene(CinemaRoom.Phase.values()[num(j, "p", 0, 4)], now);
            case "setscene" -> {
                int i = num(j, "p", 0, 4);
                for (int z = 0; z < CinemaRoom.GROUPS; z++) r.scenes[i][z] = Mth.clamp(j.getAsJsonArray("l").get(z).getAsInt(), 0, 100);
                r.curtains = j.get("c").getAsBoolean() ? r.curtains | 1 << i : r.curtains & ~(1 << i);
                if (r.auto && r.phase.ordinal() == i) {
                    r.dim(r.scenes[i], 800, now);
                    r.curtain = j.get("c").getAsBoolean();
                }
            }
            case "auto" -> {
                r.auto = j.get("on").getAsBoolean();
                if (r.auto) r.scene(r.phase, now);
            }
            case "fade" -> r.fade = num(j, "v", 0, 30);
            case "credits" -> r.credits = num(j, "v", 0, 900);
            case "curtain" -> r.curtain = j.get("on").getAsBoolean();
            // son
            case "vol" -> r.volume = num(j, "v", 0, 100);
            case "adsvol" -> r.adsVolume = num(j, "v", 0, 100);
            case "eq" -> {
                for (int i = 0; i < r.fx.eq.length; i++) r.fx.eq[i] = j.getAsJsonArray("eq").get(i).getAsInt();
                r.fx.reverb = num(j, "rev", 0, 100);
                r.fx.clamp();
            }
            case "atmos" -> r.atmos[num(j, "i", 0, 3)] = num(j, "v", 0, num(j, "i", 0, 3) == 3 ? 100 : 200);
            case "rumble" -> r.rumble = num(j, "v", 0, 100);
            // écran
            case "slate" -> r.slate = j.get("on").getAsBoolean();
            case "msg" -> r.message = str(j, "v", 80);
            case "cover" -> r.cover = j.get("on").getAsBoolean();
            case "test" -> r.test = j.get("on").getAsBoolean();
            // appareils
            case "detect" -> {
                int n = detect(level, pos);
                r.note = n == 0 ? "Aucun nouvel appareil à relier." : n + (n > 1 ? " appareils reliés à la salle." : " appareil relié à la salle.");
                be.cinemaDevices = null;
            }
            case "name" -> be.setDeviceName(str(j, "v", NamedDevice.MAX_NAME));
            default -> device(level, pos, be, a, j);
        }
    }

    /** Même réglage pour plusieurs lampes de la salle : {@code l} leurs positions, et ce qui change parmi groupe, intensité, couleur. */
    private static void lamps(Level level, BlockPos pos, ClubDeviceBlockEntity be, JsonObject j) {
        int n = 0;
        for (JsonElement e : j.getAsJsonArray("l")) {
            if (++n > 400) break;
            JsonObject o = new JsonObject();
            for (String k : new String[]{"z", "t", "rgb"}) if (j.has(k)) o.add(k, j.get(k));
            o.add("d", e);
            device(level, pos, be, "light", o);
        }
    }

    private static void device(Level level, BlockPos pos, ClubDeviceBlockEntity be, String a, JsonObject j) {
        BlockPos p = BlockPos.of(j.get("d").getAsLong());
        if (!level.isLoaded(p) || Math.abs(p.getX() - pos.getX()) > RANGE || Math.abs(p.getZ() - pos.getZ()) > RANGE
                || Math.abs(p.getY() - pos.getY()) > RANGE_Y) return;
        BlockEntity x = level.getBlockEntity(p);
        if (x == null || !linkable(x)) return;
        switch (a) {
            case "link" -> {
                link(x, j.get("on").getAsBoolean() ? pos : null);
                CinemaZone.forget();
                be.cinemaDevices = null;
            }
            case "dname" -> ((NamedDevice) x).setDeviceName(str(j, "v", NamedDevice.MAX_NAME));
            case "size" -> {
                int w = j.get("w").getAsInt(), h = j.get("h").getAsInt();
                if (x instanceof VideoScreenBlockEntity v) v.configure(w, h, v.booth);
                else if (x instanceof ScreenBlockEntity s) s.apply(s.getUrl(), w, h, s.getVolume(), s.isPowered(), null);
                else if (x instanceof CinemaDeviceBlockEntity d) d.setSize(w, h);
            }
            case "picture" -> {
                if (x instanceof VideoScreenBlockEntity v) v.setPicture(num(j, "curve", 0, 100), num(j, "oled", 0, 100), num(j, "vivid", 0, 100),
                        num(j, "sharp", 0, 100), j.get("smooth").getAsBoolean());
            }
            case "light" -> {
                if (x instanceof CinemaDeviceBlockEntity d) d.setLight(j.has("z") ? num(j, "z", 0, CinemaRoom.GROUPS - 1) : d.zone,
                        j.has("t") ? num(j, "t", 0, 100) : d.trim, j.has("rgb") ? num(j, "rgb", 0, 0xFFFFFF) : d.rgb);
            }
            case "spk" -> {
                if (x instanceof ClubDeviceBlockEntity c) c.setSound(num(j, "v", 0, ClubDeviceBlockEntity.MAX_SPK_VOLUME), c.zone(), c.fadeDist, c.speakerFx);
            }
            default -> {}
        }
    }

    private CinemaServer() {}
}
