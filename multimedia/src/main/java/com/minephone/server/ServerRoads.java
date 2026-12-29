package com.minephone.server;

import com.minephone.gps.Trace;
import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Réseau de rues du GPS, tracé à l'outil « Voirie » : des points (nœuds) reliés par des voies (rue, avenue,
 * autoroute…) avec un sens de circulation, une vitesse et un péage éventuel. Les ponts et les tunnels sont posés
 * dessus, entre deux distances (clé « ov ») : la route reste une seule et même route.
 * <p>
 * Les nœuds sont en 3D : un pont qui passe au-dessus d'une rue ne crée pas de carrefour, seuls les points
 * cliqués au même endroit (à 2 blocs près en hauteur) sont reliés. Rangé dans PhoneData.eco["gpsRoads"].
 */
public final class ServerRoads {
    private ServerRoads() {}

    /** Distance d'accroche à un point existant (horizontale) et écart de hauteur toléré. */
    private static final double SNAP = 2.5, SNAP_Y = 2.5;

    static CompoundTag root(PhoneData d) {
        if (!d.eco.contains("gpsRoads")) d.eco.put("gpsRoads", new CompoundTag());
        CompoundTag r = d.eco.getCompound("gpsRoads");
        if (!r.contains("nodes")) r.put("nodes", new ListTag());
        if (!r.contains("ways")) r.put("ways", new ListTag());
        if (!r.getBoolean("ov")) { // avant la 2.29, une route entière était un pont ou un tunnel
            r.putBoolean("ov", true);
            for (Tag x : r.getList("ways", Tag.TAG_COMPOUND)) {
                CompoundTag w = (CompoundTag) x;
                String k = w.getString("kind");
                w.remove("kind");
                if (!k.isEmpty()) ecris(w, List.of(new Trace.Ouvrage(k, 0, longueur(r, w))));
            }
        }
        return r;
    }

    private static int longueur(CompoundTag root, CompoundTag w) {
        java.util.Map<Long, CompoundTag> by = new java.util.HashMap<>();
        for (Tag x : root.getList("nodes", Tag.TAG_COMPOUND)) by.put(((CompoundTag) x).getLong("id"), (CompoundTag) x);
        List<int[]> l = new ArrayList<>();
        for (long id : w.getLongArray("n")) if (by.get(id) != null) l.add(new int[]{by.get(id).getInt("x"), 0, by.get(id).getInt("z")});
        return l.size() < 2 ? 0 : (int) Math.ceil(Trace.distances(l)[l.size() - 1]);
    }

    private static List<Trace.Ouvrage> ouvrages(CompoundTag w) {
        List<Trace.Ouvrage> l = new ArrayList<>();
        for (Tag x : w.getList("ov", Tag.TAG_COMPOUND)) {
            CompoundTag o = (CompoundTag) x;
            if (l.size() < 40) l.add(new Trace.Ouvrage(o.getString("k"), o.getInt("a"), o.getInt("b")));
        }
        return l;
    }

    private static void ecris(CompoundTag w, List<Trace.Ouvrage> l) {
        ListTag t = new ListTag();
        for (Trace.Ouvrage o : l) {
            CompoundTag c = new CompoundTag();
            c.putString("k", o.kind());
            c.putInt("a", o.a());
            c.putInt("b", o.b());
            t.add(c);
        }
        w.put("ov", t);
    }

    /** Rues ouvertes aux voitures dans ce monde. */
    public static List<fr.lapapeterie.vehicules.livraison.Places.Voie> voies(PhoneData d, String dim) {
        java.util.Map<Long, CompoundTag> points = new java.util.HashMap<>();
        for (Tag x : nodes(d)) points.put(((CompoundTag) x).getLong("id"), (CompoundTag) x);
        List<fr.lapapeterie.vehicules.livraison.Places.Voie> l = new ArrayList<>();
        for (Tag x : ways(d)) {
            CompoundTag w = (CompoundTag) x;
            if (!w.getString("dim").equals(dim) || w.getBoolean("nocar")) continue;
            List<double[]> p = new ArrayList<>();
            for (long id : w.getLongArray("n")) {
                CompoundTag n = points.get(id);
                if (n != null) p.add(new double[]{n.getInt("x") + .5, n.getInt("y"), n.getInt("z") + .5});
            }
            int sens = w.getInt("dir"), large = w.getInt("width");
            l.add(new fr.lapapeterie.vehicules.livraison.Places.Voie(p.toArray(new double[0][]), large > 0 ? large : sens == 0 ? 6 : 3, sens)); // largeur par défaut de Roads
        }
        return l;
    }

    static ListTag nodes(PhoneData d) {
        return root(d).getList("nodes", Tag.TAG_COMPOUND);
    }

    static ListTag ways(PhoneData d) {
        return root(d).getList("ways", Tag.TAG_COMPOUND);
    }

    public static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_roads");
        CompoundTag r = root(PhoneData.get(p.server));
        t.put("nodes", r.getList("nodes", Tag.TAG_COMPOUND).copy());
        t.put("ways", r.getList("ways", Tag.TAG_COMPOUND).copy());
        Net.toPlayer(p, t);
    }

    static void broadcast(MinecraftServer s) {
        for (ServerPlayer o : s.getPlayerList().getPlayers()) send(o);
    }

    private static CompoundTag node(PhoneData d, long id) {
        for (Tag x : nodes(d)) if (((CompoundTag) x).getLong("id") == id) return (CompoundTag) x;
        return null;
    }

    /** Point existant à moins de {@link #SNAP} blocs (même dimension), sinon null. */
    public static CompoundTag near(PhoneData d, String dim, double x, double y, double z) {
        CompoundTag best = null;
        double bd = SNAP * SNAP;
        for (Tag t : nodes(d)) {
            CompoundTag n = (CompoundTag) t;
            if (!n.getString("dim").equals(dim) || Math.abs(n.getInt("y") - y) > SNAP_Y) continue;
            double dd = sq(n.getInt("x") - x) + sq(n.getInt("z") - z);
            if (dd <= bd) {
                bd = dd;
                best = n;
            }
        }
        return best;
    }

    private static double sq(double v) {
        return v * v;
    }

    private static long addNode(PhoneData d, String dim, int x, int y, int z) {
        CompoundTag n = new CompoundTag();
        long id = d.id();
        n.putLong("id", id);
        n.putString("dim", dim);
        n.putInt("x", x);
        n.putInt("y", y);
        n.putInt("z", z);
        nodes(d).add(n);
        return id;
    }

    /**
     * Point posé au milieu d'un tronçon existant (pas sur un de ses points) : on coupe ce tronçon pour y
     * créer un carrefour. Renvoie l'id du nouveau nœud, ou 0.
     */
    private static long splitOn(PhoneData d, String dim, int x, int y, int z, long skipWay) {
        for (Tag t : ways(d)) {
            CompoundTag w = (CompoundTag) t;
            if (w.getLong("id") == skipWay || !w.getString("dim").equals(dim)) continue;
            long[] n = w.getLongArray("n");
            for (int i = 0; i + 1 < n.length; i++) {
                CompoundTag a = node(d, n[i]), b = node(d, n[i + 1]);
                if (a == null || b == null) continue;
                double ax = a.getInt("x"), az = a.getInt("z"), bx = b.getInt("x"), bz = b.getInt("z");
                double vx = bx - ax, vz = bz - az, len2 = vx * vx + vz * vz;
                if (len2 < 1) continue;
                double k = ((x - ax) * vx + (z - az) * vz) / len2;
                if (k <= 0.05 || k >= 0.95) continue;
                double px = ax + vx * k, pz = az + vz * k;
                double py = a.getInt("y") + (b.getInt("y") - a.getInt("y")) * k;
                if (sq(px - x) + sq(pz - z) > 2.25 || Math.abs(py - y) > SNAP_Y) continue;
                long id = addNode(d, dim, x, y, z);
                long[] m = new long[n.length + 1];
                System.arraycopy(n, 0, m, 0, i + 1);
                m[i + 1] = id;
                System.arraycopy(n, i + 1, m, i + 2, n.length - i - 1);
                w.putLongArray("n", m);
                return id;
            }
        }
        return 0;
    }

    /** Point de l'outil : accroché à un carrefour existant si on clique dessus (renvoie la position accrochée). */
    public static BlockPos snap(MinecraftServer s, String dim, BlockPos pos) {
        CompoundTag n = near(PhoneData.get(s), dim, pos.getX(), pos.getY(), pos.getZ());
        return n == null ? null : new BlockPos(n.getInt("x"), n.getInt("y"), n.getInt("z"));
    }

    private static void props(CompoundTag w, CompoundTag t) {
        String name = t.getString("name").trim();
        w.putString("name", name.length() > 48 ? name.substring(0, 48) : name);
        w.putString("type", t.getString("type").isEmpty() ? "rue" : t.getString("type"));
        w.putInt("dir", Math.max(-1, Math.min(1, t.getInt("dir"))));
        w.putInt("speed", Math.max(5, Math.min(200, t.getInt("speed"))));
        w.putInt("toll", Math.max(0, Math.min(100000, t.getInt("toll"))));
        w.putInt("width", Math.max(0, Math.min(32, t.getInt("width"))));
        if (t.contains("ov")) ecris(w, ouvrages(t));
        if (t.contains("model")) w.putString("model", t.getString("model").length() > 24 ? "" : t.getString("model"));
        w.putBoolean("nocar", t.getBoolean("nocar"));
        for (String k : new String[]{"city", "cp", "country"}) {
            String v = t.getString(k).trim();
            w.putString(k, v.length() > 32 ? v.substring(0, 32) : v);
        }
    }

    /** Surface du sol. Le chunk est chargé s'il le faut : sinon Minecraft répond « tout en bas du monde », et la route passait sous terre. */
    private static Trace.Sol sol(net.minecraft.server.level.ServerLevel l) {
        return (x, z) -> l.getChunk(x >> 4, z >> 4).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Longueur au-delà de laquelle un tracé est refusé : il ferait charger trop de monde d'un coup. */
    private static final int LONG = 6000;

    /** Points d'une voie sans ceux ajoutés pour suivre le sol. */
    private static List<int[]> donnes(PhoneData d, CompoundTag w, boolean surface) {
        List<int[]> l = new ArrayList<>();
        for (long id : w.getLongArray("n")) {
            CompoundTag n = node(d, id);
            if (n != null && !n.getBoolean("auto")) l.add(new int[]{n.getInt("x"), surface ? Integer.MIN_VALUE : n.getInt("y"), n.getInt("z")});
        }
        return l;
    }

    /** Refait le tracé d'une voie : points donnés, carrefours et ouvrages gardés, le reste suit le sol. */
    private static boolean trace(PhoneData d, net.minecraft.server.level.ServerLevel level, CompoundTag w, List<int[]> pts) {
        String dim = w.getString("dim");
        double[] dist = Trace.distances(pts);
        if (dist[dist.length - 1] > LONG) return false;
        List<Trace.Ouvrage> ov = Trace.propres(ouvrages(w), (int) Math.ceil(dist[dist.length - 1]));
        ecris(w, ov);
        List<Long> ids = new ArrayList<>();
        for (Trace.Point p : Trace.pose(pts, ov, sol(level))) {
            long id;
            if (p.auto()) {
                id = addNode(d, dim, p.x(), p.y(), p.z());
                node(d, id).putBoolean("auto", true);
            } else {
                CompoundTag n = near(d, dim, p.x(), p.y(), p.z());
                if (n != null) n.remove("auto"); // un point de relief devient un carrefour
                id = n != null ? n.getLong("id") : splitOn(d, dim, p.x(), p.y(), p.z(), w.getLong("id"));
                if (id == 0) id = addNode(d, dim, p.x(), p.y(), p.z());
            }
            if (ids.isEmpty() || ids.get(ids.size() - 1) != id) ids.add(id);
        }
        w.putLongArray("n", ids.stream().mapToLong(Long::longValue).toArray());
        return true;
    }

    /** Repose une voie sur le sol. Ses carrefours bougent en hauteur avec elle, donc les autres voies y restent reliées. */
    private static void auSol(PhoneData d, net.minecraft.server.level.ServerLevel level, CompoundTag w) {
        Trace.Sol sol = sol(level);
        List<Trace.Ouvrage> ov = ouvrages(w);
        List<int[]> pts = donnes(d, w, false);
        if (pts.size() < 2) return;
        double[] dist = Trace.distances(pts);
        if (dist[dist.length - 1] > LONG) return;
        List<int[]> surface = donnes(d, w, true);
        java.util.Iterator<Trace.Point> it = Trace.pose(surface, Trace.propres(ov, (int) Math.ceil(dist[dist.length - 1])), sol).stream().filter(p -> !p.auto()).iterator();
        for (long id : w.getLongArray("n")) {
            CompoundTag n = node(d, id);
            if (n != null && !n.getBoolean("auto") && it.hasNext()) n.putInt("y", it.next().y());
        }
        trace(d, level, w, donnes(d, w, false));
    }

    /** Nœuds plus utilisés par aucune voie. */
    private static void prune(PhoneData d) {
        java.util.Set<Long> used = new java.util.HashSet<>();
        for (Tag t : ways(d)) for (long id : ((CompoundTag) t).getLongArray("n")) used.add(id);
        nodes(d).removeIf(x -> !used.contains(((CompoundTag) x).getLong("id")));
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        String dim = p.level().dimension().location().toString();
        ListTag ways = ways(d);
        switch (t.getString("a")) {
            case "gps_road_save" -> {
                long id = t.getLong("id");
                CompoundTag w = null;
                for (Tag x : ways) if (id > 0 && ((CompoundTag) x).getLong("id") == id) w = (CompoundTag) x;
                ListTag pts = t.getList("pts", Tag.TAG_COMPOUND);
                if (w == null) {
                    if (pts.size() < 2) {
                        p.displayClientMessage(Component.literal("§cPose au moins 2 points avec l'outil Voirie"), true);
                        return;
                    }
                    w = new CompoundTag();
                    w.putLong("id", d.id());
                    w.putString("dim", dim);
                    ways.add(w);
                }
                props(w, t);
                if (pts.size() >= 2) {
                    w.putString("dim", dim);
                    List<int[]> l = new ArrayList<>();
                    for (Tag x : pts) {
                        CompoundTag pt = (CompoundTag) x;
                        // Point tracé sur la carte de l'ordinateur : pas de hauteur, on prend la surface du sol
                        if (l.size() < 400) l.add(new int[]{pt.getInt("x"), pt.contains("y") ? pt.getInt("y") : Integer.MIN_VALUE, pt.getInt("z")});
                    }
                    if (!trace(d, p.serverLevel(), w, l)) {
                        if (!w.contains("n")) ways.remove(w);
                        p.displayClientMessage(Component.literal("§cRoute trop longue : " + LONG + " blocs au plus, trace-la en plusieurs fois"), true);
                        return;
                    }
                    if (t.getBoolean("tool")) clearTool(p);
                } else if (t.contains("ov") && w.getString("dim").equals(dim)) trace(d, p.serverLevel(), w, donnes(d, w, false)); // un ouvrage change le profil
                prune(d);
                p.displayClientMessage(Component.literal("§a✔ " + label(w) + " enregistrée"), true);
            }
            case "gps_road_del" -> {
                long id = t.getLong("id");
                ways.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                prune(d);
            }
            case "gps_road_sol" -> {
                long id = t.getLong("id"); // 0 : toutes celles de cette dimension
                int n = 0;
                for (Tag x : ways) {
                    CompoundTag w = (CompoundTag) x;
                    if (id != 0 && w.getLong("id") != id || !w.getString("dim").equals(dim)) continue;
                    auSol(d, p.serverLevel(), w);
                    n++;
                }
                prune(d);
                p.displayClientMessage(Component.literal("§a✔ " + (n > 1 ? n + " routes reposées" : "Route reposée") + " sur le sol"), true);
            }
            case "gps_road_delnode" -> {
                CompoundTag n = near(d, dim, t.getInt("x"), t.getInt("y"), t.getInt("z"));
                if (n == null) return;
                long nid = n.getLong("id");
                for (Tag x : ways) {
                    CompoundTag w = (CompoundTag) x;
                    w.putLongArray("n", Arrays.stream(w.getLongArray("n")).filter(v -> v != nid).toArray());
                }
                ways.removeIf(x -> ((CompoundTag) x).getLongArray("n").length < 2);
                prune(d);
                p.displayClientMessage(Component.literal("§ePoint supprimé"), true);
            }
            case "gps_road_tp" -> {
                for (Tag x : ways) {
                    CompoundTag w = (CompoundTag) x;
                    if (w.getLong("id") != t.getLong("id")) continue;
                    long[] n = w.getLongArray("n");
                    CompoundTag a = n.length == 0 ? null : node(d, n[n.length / 2]);
                    if (a == null || !w.getString("dim").equals(dim)) {
                        p.displayClientMessage(Component.literal("§cCette voie est dans une autre dimension"), true);
                        return;
                    }
                    p.teleportTo(a.getInt("x") + 0.5, a.getInt("y") + 1, a.getInt("z") + 0.5);
                }
                return;
            }
            default -> {
                return;
            }
        }
        d.setDirty();
        broadcast(p.server);
    }

    // ------------------------------------------------------------ péages

    /** Dernier passage vu (joueur|voie → tick) : un péage est payé à chaque nouveau passage (absent depuis 60 s). */
    private static final java.util.Map<String, Integer> SEEN = new java.util.HashMap<>();

    /** Joueurs en véhicule sur une voie à péage : débit sur leur compte bancaire. */
    public static void tick(MinecraftServer s) {
        int now = s.getTickCount();
        if (now % 10 != 0) return;
        PhoneData d = PhoneData.get(s);
        if (ways(d).isEmpty()) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.getVehicle() == null) continue;
            CompoundTag w = tollWay(d, p.level().dimension().location().toString(), p.getX(), p.getY(), p.getZ());
            if (w == null) continue;
            String key = p.getUUID() + "|" + w.getLong("id");
            Integer last = SEEN.put(key, now);
            if (last != null && now - last < 1200) continue;
            long cents = w.getInt("toll") * 100L;
            ServerEco.credit(d, ServerEco.bankUser(p), -cents, "Péage " + label(w));
            d.setDirty();
            p.displayClientMessage(Component.literal("§ePéage " + label(w) + " : " + w.getInt("toll") + " € débités"), true);
            p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
        }
        if (now % 6000 == 0) SEEN.values().removeIf(t -> now - t > 1200);
    }

    private static CompoundTag tollWay(PhoneData d, String dim, double x, double y, double z) {
        for (Tag t : ways(d)) {
            CompoundTag w = (CompoundTag) t;
            if (w.getInt("toll") <= 0 || !w.getString("dim").equals(dim)) continue;
            long[] n = w.getLongArray("n");
            for (int i = 0; i + 1 < n.length; i++) {
                CompoundTag a = node(d, n[i]), b = node(d, n[i + 1]);
                if (a == null || b == null) continue;
                double ax = a.getInt("x") + 0.5, az = a.getInt("z") + 0.5, vx = b.getInt("x") - a.getInt("x"), vz = b.getInt("z") - a.getInt("z");
                double len2 = vx * vx + vz * vz;
                double k = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - ax) * vx + (z - az) * vz) / len2));
                double py = a.getInt("y") + (b.getInt("y") - a.getInt("y")) * k + 1;
                if (sq(ax + vx * k - x) + sq(az + vz * k - z) <= 16 && Math.abs(py - y) < 3) return w;
            }
        }
        return null;
    }

    static String label(CompoundTag w) {
        String n = w.getString("name");
        return n.isBlank() ? "La voie" : n;
    }

    private static void clearTool(ServerPlayer p) {
        for (ItemStack st : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()})
            if (st.getItem() instanceof com.minephone.item.RoadToolItem && st.getTag() != null) st.getTag().remove("pts");
    }
}
