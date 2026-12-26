package com.cinematv.cinema;

import com.cinematv.CinemaTV;
import com.cinematv.item.TicketItem;
import com.minephone.api.BusinessApi;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerBusiness;
import com.minephone.server.ServerEco;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Billetterie des cinémas : copie du programme de chaque salle (consultable de partout, même salle non chargée)
 * et places vendues. L'argent est crédité à l'entreprise à l'achat, et rendu si la séance n'a pas lieu.
 */
public final class CinemaBook extends SavedData {
    /** Heures du calendrier ({@link CineTime}). Une place peut être annulée jusqu'à 2 h avant ; un billet passe au contrôle de 6 h avant à la fin du film. */
    public static final long CANCEL_MS = 2 * CineTime.HOUR, EARLY_MS = 6 * CineTime.HOUR;
    public static final int MAX_SEATS = 6;

    static final class Room {
        String company = "", name = "";
        int rows, cols;
        long adsMs;
        final List<CinemaRoom.Show> shows = new ArrayList<>();
        final Map<String, Long> durs = new TreeMap<>();
        /** Séance en cours à la dernière nouvelle de la salle, ou null. */
        CompoundTag live;

        CinemaRoom.Show show(int id) {
            for (CinemaRoom.Show s : shows) if (s.id == id) return s;
            return null;
        }

        /** Salle vide et pas chargée : la séance programmée qui y passe à cette heure, ou null. */
        CompoundTag away(long now) {
            if (live != null && live.contains("dur") && (live.contains("paused") || System.currentTimeMillis() < live.getLong("t0") + live.getLong("dur"))) return live.copy();
            for (CinemaRoom.Show s : shows) {
                long at = s.next, len = length(s);
                if (!s.on || at > now || len <= 0) continue;
                if ((s.days & 0x7F) != 0) for (long n = s.after(at); n <= now; n = s.after(n)) at = n;
                long end = at + CineTime.world(len);
                if (end <= now) continue;
                CompoundTag x = new CompoundTag();
                x.putBoolean("run", true);
                x.putString("f", title(s.film));
                x.putLong("t0", System.currentTimeMillis() - CineTime.real(now - at));
                x.putLong("dur", len);
                x.putLong("end", end);
                return x;
            }
            return null;
        }

        long length(CinemaRoom.Show s) {
            return durs.getOrDefault(s.film, 0L) + (s.ads ? adsMs : 0);
        }
    }

    public static final class Seat {
        public String room, film, code, holder;
        public int show, seat;
        public long at, end, paid;
        public UUID player;
        public boolean printed;
    }

    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final List<Seat> seats = new ArrayList<>();

    public static CinemaBook get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(CinemaBook::load, CinemaBook::new, "multimedia_cinemas");
    }

    public static String key(Level level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.asLong();
    }

    /** Heure du calendrier, la même dans toutes les dimensions. */
    private static long now(MinecraftServer s) {
        return CineTime.now(s.overworld());
    }

    private static String title(String file) {
        return com.cinematv.media.MediaNames.label(file);
    }

    /** « C7 » : rangée C, place 7. */
    public static String seatName(int seat, int cols) {
        return (char) ('A' + seat / cols) + String.valueOf(seat % cols + 1);
    }

    // ------------------------------------------------------------------ programme

    /** Recopie le programme d'une salle, et rembourse les places dont la séance n'existe plus. */
    static void publish(Level level, BlockPos pos, String name, CinemaRoom r) {
        MinecraftServer s = level.getServer();
        CinemaBook b = get(s);
        String k = key(level, pos);
        if (r.company.isEmpty()) {
            if (b.rooms.containsKey(k)) b.remove(s, k);
            return;
        }
        Room o = b.rooms.computeIfAbsent(k, x -> new Room());
        o.company = r.company;
        o.name = name;
        o.rows = r.rows;
        o.cols = r.cols;
        o.shows.clear();
        o.durs.clear();
        for (CinemaRoom.Show x : r.shows) {
            o.shows.add(CinemaRoom.Show.load(x.save()));
            o.durs.put(x.film, Math.max(0, com.cinematv.media.MediaStore.durationMs(x.film)));
        }
        o.adsMs = r.ads.stream().mapToLong(com.cinematv.media.MediaStore::durationMs).filter(d -> d > 0).map(d -> d + CinemaRoom.GAP).sum();
        o.live = live(r);
        if (r.failedShow >= 0) {
            int id = r.failedShow;
            long at = r.failedAt;
            r.failedShow = -1;
            b.refund(s, x -> x.room.equals(k) && x.show == id && x.at == at, "séance annulée");
        }
        long now = now(s);
        b.refund(s, x -> {
            if (!x.room.equals(k) || x.at <= now) return false;
            CinemaRoom.Show sh = o.show(x.show);
            return sh == null || !sh.dates(now).contains(x.at);
        }, "séance annulée");
        b.setDirty();
    }

    /** La salle n'existe plus. */
    static void removed(Level level, BlockPos pos) {
        get(level.getServer()).remove(level.getServer(), key(level, pos));
    }

    private void remove(MinecraftServer s, String k) {
        if (rooms.remove(k) == null) return;
        long now = now(s);
        refund(s, x -> x.room.equals(k) && x.at > now, "salle fermée");
        setDirty();
    }

    /** L'entreprise ferme : à appeler avant la suppression de son compte. */
    public static void companyClosed(MinecraftServer s, String id) {
        CinemaBook b = get(s);
        for (var e : new ArrayList<>(b.rooms.entrySet())) if (e.getValue().company.equals(id)) b.remove(s, e.getKey());
    }

    private void refund(MinecraftServer s, java.util.function.Predicate<Seat> which, String why) {
        for (Seat x : new ArrayList<>(seats)) if (which.test(x)) giveBack(s, x, why);
    }

    private void giveBack(MinecraftServer s, Seat x, String why) {
        seats.remove(x);
        setDirty();
        Room r = rooms.get(x.room);
        String label = "Remboursement " + title(x.film);
        if (x.paid > 0) {
            if (r != null) ServerBusiness.credit(s, r.company, -x.paid, label);
            ServerEco.credit(PhoneData.get(s), x.player, x.paid, label);
        }
        ServerPlayer p = s.getPlayerList().getPlayer(x.player);
        if (p == null) return;
        toast(p, title(x.film) + " : " + why + (x.paid > 0 ? ", " + ServerEco.money(x.paid) + " remboursés" : ""));
        ServerEco.sync(p);
        sync(p);
    }

    // ------------------------------------------------------------------ achat

    /** Moyen de paiement : renvoie null si payé, sinon la raison du refus. */
    public interface Payment {
        String pay(long cents, String label);
    }

    /**
     * Réserve des places. {@code price} : prix d'une place, ou -1 pour celui de la séance. Tout est vérifié avant de payer.
     * Renvoie null si c'est fait, sinon la raison du refus.
     */
    public static String buy(ServerPlayer p, String company, String room, int show, long at, int[] wanted, long price, boolean print, Payment how) {
        MinecraftServer s = p.server;
        CinemaBook b = get(s);
        Room r = b.rooms.get(room);
        long now = now(s);
        CinemaRoom.Show sh = r == null ? null : r.show(show);
        if (sh == null || !sh.sell || !company.isEmpty() && !r.company.equals(company) || !sh.dates(now).contains(at)) return "Cette séance n'est plus en vente";
        if (BusinessApi.get(s, r.company) == null) return "Ce cinéma est fermé";
        Set<Integer> want = new HashSet<>();
        for (int i : wanted) if (i >= 0 && i < r.rows * r.cols) want.add(i);
        if (want.isEmpty() || want.size() > MAX_SEATS || want.size() != wanted.length) return "Choisis de 1 à " + MAX_SEATS + " places";
        for (Seat x : b.seats) if (x.room.equals(room) && x.show == show && x.at == at && want.contains(x.seat)) return "Une de ces places vient d'être prise";
        long each = price >= 0 ? price : sh.price, total = each * want.size();
        String label = want.size() + (want.size() > 1 ? " places · " : " place · ") + title(sh.film);
        // Un joueur en créatif ne paie pas aux caisses : rien n'est alors versé, ni remboursable
        boolean free = print && p.getAbilities().instabuild;
        if (total > 0 && !free) {
            String err = how.pay(total, label);
            if (err != null) return err;
            ServerBusiness.sale(s, r.company, "cinema:Billets", total, label);
        }
        String holder = com.minephone.compat.Names.of(p);
        for (int i : want) {
            Seat x = new Seat();
            x.room = room;
            x.show = show;
            x.at = at;
            x.end = at + CineTime.world(r.length(sh));
            x.film = sh.film;
            x.seat = i;
            x.paid = free ? 0 : each;
            x.player = p.getUUID();
            x.holder = holder;
            x.code = code();
            b.seats.add(x);
            if (print) print(p, r, x);
        }
        b.setDirty();
        sync(p);
        return null;
    }

    private static String code() {
        String abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder c = new StringBuilder();
        Random rnd = new java.security.SecureRandom();
        for (int i = 0; i < 6; i++) c.append(abc.charAt(rnd.nextInt(abc.length())));
        return c.toString();
    }

    private static void print(ServerPlayer p, Room r, Seat x) {
        ItemStack t = TicketItem.cinema(x.holder, BusinessApi.name(p.server, r.company), title(x.film), x.at, x.end, x.room, r.name, seatName(x.seat, r.cols), x.code);
        x.printed = true;
        if (!p.addItem(t)) p.drop(t, false);
    }

    /** Imprime les billets réservés sur le téléphone, au distributeur du cinéma. Renvoie leur nombre. */
    public static int printMine(ServerPlayer p, String company) {
        CinemaBook b = get(p.server);
        int n = 0;
        for (Seat x : b.seats) {
            Room r = b.rooms.get(x.room);
            if (!x.player.equals(p.getUUID()) || x.printed || r == null || !r.company.equals(company) || x.end < now(p.server)) continue;
            print(p, r, x);
            n++;
        }
        b.setDirty();
        return n;
    }

    // ------------------------------------------------------------------ contrôle

    /**
     * Contrôle à l'entrée d'une salle, sans billet papier : la réservation du téléphone suffit.
     * Renvoie « film · place » si elle est valable maintenant, sinon null.
     */
    public static String admit(ServerPlayer p, String room) {
        CinemaBook b = get(p.server);
        long now = now(p.server);
        for (Seat x : b.seats) {
            Room r = b.rooms.get(x.room);
            if (x.player.equals(p.getUUID()) && r != null && (room == null || room.equals(x.room)) && now >= x.at - EARLY_MS && now <= x.end)
                return title(x.film) + " · place " + seatName(x.seat, r.cols);
        }
        return null;
    }

    /** Un billet papier annulé ou remboursé ne vaut plus rien. */
    public static boolean known(MinecraftServer s, String code) {
        for (Seat x : get(s).seats) if (x.code.equals(code)) return true;
        return false;
    }

    // ------------------------------------------------------------------ téléphone

    private static void toast(ServerPlayer p, String text) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "minecine");
        t.putString("text", text);
        Net.toPlayer(p, t);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        switch (t.getString("a")) {
            case "cine_sync" -> sync(p);
            case "cine_book" -> {
                PhoneData d = PhoneData.get(p.server);
                String err = buy(p, "", t.getString("room"), t.getInt("show"), t.getLong("at"), t.getIntArray("seats"), -1, false, (cents, label) -> {
                    if (ServerEco.balance(d, p.getUUID()) < cents) return "Solde insuffisant";
                    ServerEco.credit(d, p.getUUID(), -cents, "Mineciné · " + label);
                    return null;
                });
                toast(p, err != null ? err : "Réservation confirmée. Présente-toi au contrôle, ou imprime ton billet au distributeur.");
                ServerEco.sync(p);
                if (err != null) sync(p);
            }
            case "cine_cancel" -> {
                CinemaBook b = get(p.server);
                for (Seat x : new ArrayList<>(b.seats)) {
                    if (!x.code.equals(t.getString("code")) || !x.player.equals(p.getUUID())) continue;
                    if (x.at - now(p.server) < CANCEL_MS) toast(p, "Trop tard pour annuler cette place");
                    else b.giveBack(p.server, x, "place annulée");
                }
            }
            default -> {}
        }
    }

    /** Cinémas, séances en vente et billets du joueur. */
    public static void sync(ServerPlayer p) {
        CinemaBook b = get(p.server);
        long now = now(p.server);
        if (b.seats.removeIf(x -> x.end < now - CineTime.DAY)) b.setDirty();
        CompoundTag out = new CompoundTag();
        out.putString("a", "cine");
        out.putLong("now", now);
        PhoneData d = PhoneData.get(p.server);
        Map<String, CompoundTag> cinemas = new LinkedHashMap<>();
        for (var e : b.rooms.entrySet()) {
            Room r = e.getValue();
            CompoundTag biz = ServerBusiness.get(d, r.company);
            if (biz == null || BusinessApi.get(p.server, r.company) == null) continue;
            CompoundTag c = cinemas.computeIfAbsent(r.company, k -> {
                CompoundTag x = new CompoundTag();
                x.putString("id", k);
                x.putString("name", biz.getString("name"));
                x.put("addr", biz.getCompound("addr").copy());
                x.put("shows", new ListTag());
                return x;
            });
            ListTag shows = c.getList("shows", Tag.TAG_COMPOUND);
            for (CinemaRoom.Show s : r.shows) {
                if (!s.sell) continue;
                for (long at : s.dates(now)) {
                    if (shows.size() >= 80) break;
                    CompoundTag x = new CompoundTag();
                    x.putString("room", e.getKey());
                    x.putString("hall", r.name);
                    x.putInt("show", s.id);
                    x.putLong("at", at);
                    x.putString("film", title(s.film));
                    x.putLong("dur", r.durs.getOrDefault(s.film, 0L));
                    x.putLong("price", s.price);
                    x.putInt("rows", r.rows);
                    x.putInt("cols", r.cols);
                    x.putIntArray("taken", b.seats.stream().filter(q -> q.room.equals(e.getKey()) && q.show == s.id && q.at == at).mapToInt(q -> q.seat).toArray());
                    shows.add(x);
                }
            }
        }
        ListTag l = new ListTag();
        cinemas.values().forEach(l::add);
        out.put("cinemas", l);
        ListTag mine = new ListTag();
        for (Seat x : b.seats) {
            Room r = b.rooms.get(x.room);
            if (!x.player.equals(p.getUUID()) || r == null || x.end < now) continue;
            CompoundTag q = new CompoundTag();
            q.putString("code", x.code);
            q.putString("film", title(x.film));
            q.putString("cinema", BusinessApi.name(p.server, r.company));
            q.putString("company", r.company);
            q.putString("hall", r.name);
            q.putString("seat", seatName(x.seat, r.cols));
            q.putLong("at", x.at);
            q.putLong("paid", x.paid);
            mine.add(q);
        }
        out.put("mine", mine);
        Net.toPlayer(p, out);
    }

    // ------------------------------------------------------------------ panneaux

    /** Salles de la même dimension, de la plus proche à la plus lointaine (256 blocs). */
    private static List<Map.Entry<String, Room>> near(Level level, BlockPos pos) {
        String dim = level.dimension().location() + "|";
        return get(level.getServer()).rooms.entrySet().stream()
                .filter(e -> e.getKey().startsWith(dim) && at(e.getKey()).distSqr(pos) < 256 * 256)
                .sorted(java.util.Comparator.comparingDouble(e -> at(e.getKey()).distSqr(pos))).toList();
    }

    public static BlockPos at(String key) {
        return BlockPos.of(Long.parseLong(key.substring(key.lastIndexOf('|') + 1)));
    }

    /** Salle d'un panneau qu'on vient de poser : celle où il est, sinon la plus proche. "" s'il n'y en a pas. */
    public static String nearest(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        BlockPos in = CinemaServer.roomAt(level, pos, false);
        if (in != null && get(level.getServer()).rooms.containsKey(key(level, in))) return key(level, in);
        var l = near(level, pos);
        return l.isEmpty() ? "" : l.get(0).getKey();
    }

    /**
     * Contenu d'un panneau : la salle {@code room}, ou toutes celles du même cinéma ({@code all}). Lisible même si la salle n'est
     * pas chargée : la séance en cours est alors déduite du programme. Heures du calendrier, sauf {@code t0} (horloge du serveur).
     */
    public static CompoundTag board(net.minecraft.server.level.ServerLevel level, BlockPos pos, String room, boolean all) {
        CinemaBook b = get(level.getServer());
        long now = now(level.getServer());
        CompoundTag out = new CompoundTag();
        ListTag choices = new ListTag(), shows = new ListTag();
        var near = near(level, pos);
        Room chosen = b.rooms.get(room);
        String company = chosen != null ? chosen.company : near.isEmpty() ? "" : near.get(0).getValue().company;
        for (var e : near) {
            if (choices.size() < 24) {
                CompoundTag c = new CompoundTag();
                c.putString("k", e.getKey());
                c.putString("n", e.getValue().name);
                choices.add(c);
            }
            Room r = e.getValue();
            if (all ? !r.company.equals(company) : r != chosen) continue;
            CinemaRoom loaded = CinemaServer.isRoom(level, at(e.getKey())) ? ((com.cinematv.block.ClubDeviceBlockEntity) level.getBlockEntity(at(e.getKey()))).cinema : null;
            if (r == chosen && loaded != null && loaded.webOn()) { // titre et affiche, réglables depuis le panneau
                CompoundTag web = new CompoundTag();
                web.putString("webname", loaded.webName);
                web.putString("webimage", loaded.webImage);
                out.put("web", web);
            }
            CompoundTag live = loaded != null ? live(loaded) : r.away(now);
            if (live != null) {
                live.putString("h", r.name);
                shows.add(live);
            }
            for (CinemaRoom.Show s : r.shows) {
                int n = 0;
                for (long t : s.dates(now)) {
                    if (++n > 3 || t > now + CineTime.DAY * (all ? 1 : 8)) break;
                    CompoundTag x = new CompoundTag();
                    x.putString("h", r.name);
                    x.putString("f", title(s.film));
                    x.putLong("at", t);
                    x.putInt("left", !s.sell ? -1 : r.rows * r.cols - (int) b.seats.stream().filter(q -> q.room.equals(e.getKey()) && q.show == s.id && q.at == t).count());
                    shows.add(x);
                }
            }
        }
        shows.sort(java.util.Comparator.comparingLong(x -> ((CompoundTag) x).getLong("at")));
        while (shows.size() > (all ? 30 : 4)) shows.remove(shows.size() - 1);
        out.put("rooms", choices);
        out.put("shows", shows);
        out.putString("name", chosen == null ? "" : chosen.name);
        out.putString("cinema", company.isEmpty() || BusinessApi.get(level.getServer(), company) == null ? "" : BusinessApi.name(level.getServer(), company));
        return out;
    }

    /** Ce qui passe en ce moment dans une salle, ou null. */
    private static CompoundTag live(CinemaRoom r) {
        CompoundTag x = new CompoundTag();
        x.putBoolean("run", true);
        if (r.webLive()) {
            x.putString("f", r.webName.isEmpty() ? "Projection en direct" : r.webName);
            if (!r.webImage.isEmpty()) x.putString("img", r.webImage);
            return x;
        }
        if (!r.running() || r.start == 0 && r.pausedAt < 0) return null;
        x.putString("f", title(r.queue.get(r.queue.size() - 1)));
        x.putLong("t0", r.start);
        x.putLong("dur", r.offset(r.durs.length));
        x.putLong("end", r.end);
        if (r.pausedAt >= 0) x.putLong("paused", r.pausedAt);
        return x;
    }

    /** Places vendues d'une salle pour les séances à venir ; {@code show} = -1 : toutes les séances. */
    static int sold(Level level, BlockPos pos, int show) {
        String k = key(level, pos);
        long now = now(level.getServer());
        int n = 0;
        for (Seat x : get(level.getServer()).seats) if (x.room.equals(k) && x.at > now && (show < 0 || x.show == show)) n++;
        return n;
    }

    // ------------------------------------------------------------------ sauvegarde

    static CinemaBook load(CompoundTag t) {
        CinemaBook b = new CinemaBook();
        for (Tag x : t.getList("Rooms", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Room r = new Room();
            r.company = c.getString("Biz");
            r.name = c.getString("Name");
            r.rows = c.getInt("Rows");
            r.cols = c.getInt("Cols");
            r.adsMs = c.getLong("Ads");
            if (c.contains("Live")) r.live = c.getCompound("Live");
            for (Tag s : c.getList("Shows", Tag.TAG_COMPOUND)) r.shows.add(CinemaRoom.Show.load((CompoundTag) s));
            CompoundTag d = c.getCompound("Durs");
            for (String f : d.getAllKeys()) r.durs.put(f, d.getLong(f));
            b.rooms.put(c.getString("Key"), r);
        }
        for (Tag x : t.getList("Seats", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Seat s = new Seat();
            s.room = c.getString("Room");
            s.film = c.getString("Film");
            s.code = c.getString("Code");
            s.holder = c.getString("Holder");
            s.show = c.getInt("Show");
            s.seat = c.getInt("Seat");
            s.at = c.getLong("At");
            s.end = c.getLong("End");
            s.paid = c.getLong("Paid");
            s.player = c.getUUID("Player");
            s.printed = c.getBoolean("Printed");
            b.seats.add(s);
        }
        return b;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        rooms.forEach((k, r) -> {
            CompoundTag c = new CompoundTag();
            c.putString("Key", k);
            c.putString("Biz", r.company);
            c.putString("Name", r.name);
            c.putInt("Rows", r.rows);
            c.putInt("Cols", r.cols);
            c.putLong("Ads", r.adsMs);
            if (r.live != null) c.put("Live", r.live.copy());
            ListTag sh = new ListTag();
            for (CinemaRoom.Show s : r.shows) sh.add(s.save());
            c.put("Shows", sh);
            CompoundTag d = new CompoundTag();
            r.durs.forEach(d::putLong);
            c.put("Durs", d);
            l.add(c);
        });
        t.put("Rooms", l);
        ListTag q = new ListTag();
        for (Seat s : seats) {
            CompoundTag c = new CompoundTag();
            c.putString("Room", s.room);
            c.putString("Film", s.film);
            c.putString("Code", s.code);
            c.putString("Holder", s.holder);
            c.putInt("Show", s.show);
            c.putInt("Seat", s.seat);
            c.putLong("At", s.at);
            c.putLong("End", s.end);
            c.putLong("Paid", s.paid);
            c.putUUID("Player", s.player);
            c.putBoolean("Printed", s.printed);
            q.add(c);
        }
        t.put("Seats", q);
        return t;
    }

    private CinemaBook() {}
}
