package com.minephone.server;

import com.minephone.Secours;
import com.minephone.network.Net;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Collecte des déchets. Les poubelles du mobilier posées dehors se remplissent toutes seules (et plus vite quand on y jette) ; un
 * éboueur de la ville les vide en tournée et touche une paie par tournée, plafonnée. Rangé dans PhoneData, « dechets » :
 * bacs {dim, p, t : heure du monde où elle était vide, dehors} et tours, par joueur {bacs, fait, dim, gain, jour, nb}.
 */
public final class Dechets {
    private Dechets() {}

    /** En ticks : une poubelle est pleine en 40 minutes, on la ramasse à partir de la moitié, et chaque pile jetée avance de 50 secondes. */
    private static final long PLEINE = 48_000, RAMASSE = PLEINE / 2, PILE = 1000;
    private static final int ARRIVEE = 12;

    public static void init() {
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, w) -> {
            if (poubelle(w, be.getBlockPos(), be.getBlockState())) bac(w, be.getBlockPos(), true);
        });
    }

    private static boolean poubelle(ServerLevel w, BlockPos p, net.minecraft.world.level.block.state.BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals("lapapeterie_mobilier:poubelle");
    }

    private static CompoundTag racine(MinecraftServer s) {
        PhoneData d = PhoneData.get(s);
        if (!d.eco.contains("dechets")) d.eco.put("dechets", new CompoundTag());
        CompoundTag r = d.eco.getCompound("dechets");
        if (!r.contains("bacs")) r.put("bacs", new ListTag());
        if (!r.contains("tours")) r.put("tours", new CompoundTag());
        return r;
    }

    private static ListTag bacs(MinecraftServer s) { return racine(s).getList("bacs", Tag.TAG_COMPOUND); }

    private static String dim(ServerLevel w) { return w.dimension().location().toString(); }

    private static CompoundTag bac(ServerLevel w, BlockPos p, boolean cree) {
        ListTag l = bacs(w.getServer());
        for (Tag x : l) if (((CompoundTag) x).getLong("p") == p.asLong() && ((CompoundTag) x).getString("dim").equals(dim(w))) return (CompoundTag) x;
        if (!cree) return null;
        CompoundTag b = new CompoundTag();
        b.putString("dim", dim(w));
        b.putLong("p", p.asLong());
        b.putLong("t", w.getServer().overworld().getGameTime());
        l.add(b);
        PhoneData.get(w.getServer()).setDirty();
        return b;
    }

    /** On a jeté {@code piles} piles dans cette poubelle. */
    public static void jette(ServerLevel w, BlockPos p, int piles) {
        CompoundTag b = piles > 0 ? bac(w, p, false) : null;
        if (b == null) return;
        b.putLong("t", b.getLong("t") - piles * PILE);
        PhoneData.get(w.getServer()).setDirty();
    }

    public static boolean eboueur(ServerPlayer p) {
        return Secours.simple(ServerJobs.cityJob(p.server, p.getUUID())).matches("(?s).*(eboueur|ripeur|dechet).*");
    }

    private static long jour(MinecraftServer s) { return s.overworld().getDayTime() / 24000; }

    private static CompoundTag tour(ServerPlayer p) { return racine(p.server).getCompound("tours").getCompound(p.getStringUUID()); }

    private static boolean enCours(CompoundTag t) { return t.contains("bacs"); }

    // ------------------------------------------------ tournée

    public static void handle(ServerPlayer p, CompoundTag t) {
        switch (t.getString("a")) {
            case "dechets_part" -> part(p);
            case "dechets_stop" -> {
                CompoundTag o = tour(p);
                o.remove("bacs");
                o.remove("fait");
                PhoneData.get(p.server).setDirty();
            }
            default -> {}
        }
        envoie(p, t.getString("a").equals("dechets_part"));
    }

    private static void part(ServerPlayer p) {
        CompoundTag o = tour(p);
        if (!eboueur(p) || enCours(o)) return;
        long now = p.server.overworld().getGameTime();
        if (o.getLong("jour") == jour(p.server) && o.getInt("nb") >= Tournee.PAR_JOUR) {
            dit(p, "Tu as fait tes " + Tournee.PAR_JOUR + " tournées du jour, reviens demain");
            return;
        }
        List<Long> cles = new ArrayList<>();
        List<double[]> places = new ArrayList<>();
        java.util.Set<Long> pris = new java.util.HashSet<>(); // par les collègues
        for (ServerPlayer c : p.server.getPlayerList().getPlayers()) for (long k : tour(c).getLongArray("bacs")) pris.add(k);
        for (Tag x : bacs(p.server)) {
            CompoundTag b = (CompoundTag) x;
            BlockPos q = BlockPos.of(b.getLong("p"));
            if (pris.contains(b.getLong("p")) || !b.getBoolean("dehors") || now - b.getLong("t") < RAMASSE || !b.getString("dim").equals(dim(p.serverLevel()))) continue;
            cles.add(b.getLong("p"));
            places.add(new double[]{q.getX(), q.getZ()});
        }
        List<Integer> ordre = Tournee.ordre(p.getX(), p.getZ(), places);
        if (ordre.size() < Tournee.MIN) {
            dit(p, "Pas assez de poubelles pleines en ville (" + ordre.size() + " sur " + Tournee.MIN + "), reviens plus tard");
            return;
        }
        o.putLongArray("bacs", ordre.stream().map(cles::get).toList());
        o.putInt("fait", 0);
        o.putString("dim", dim(p.serverLevel()));
        o.putLong("gain", Tournee.gain(ordre.stream().map(places::get).toList()));
        racine(p.server).getCompound("tours").put(p.getStringUUID(), o);
        PhoneData.get(p.server).setDirty();
        dit(p, "Tournée : " + ordre.size() + " poubelles à vider");
    }

    /** L'éboueur touche une poubelle : si elle est dans sa tournée, il la vide au lieu de l'ouvrir. */
    public static boolean vide(ServerPlayer p, BlockPos pos) {
        CompoundTag o = tour(p);
        if (!enCours(o) || !eboueur(p) || !o.getString("dim").equals(dim(p.serverLevel()))) return false;
        long[] l = o.getLongArray("bacs");
        int fait = o.getInt("fait"), i = -1;
        for (int k = fait; k < l.length; k++) if (l[k] == pos.asLong()) i = k;
        if (i < 0) return false;
        System.arraycopy(l, fait, l, fait + 1, i - fait); // elle passe devant, dans l'ordre où il les fait
        l[fait] = pos.asLong();
        o.putLongArray("bacs", l);
        o.putInt("fait", fait + 1);
        CompoundTag b = bac(p.serverLevel(), pos, true);
        b.putLong("t", p.server.overworld().getGameTime());
        PhoneData.get(p.server).setDirty();
        p.serverLevel().playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 1, .7f);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        p.displayClientMessage(Component.literal("Poubelle vidée : " + (fait + 1) + " / " + l.length), true);
        avance(p, true);
        return true;
    }

    /** Tout est vidé : retour à la déchetterie si la ville en a une sur le GPS, sinon la tournée est finie. {@code vient} : de vider une poubelle. */
    private static void avance(ServerPlayer p, boolean vient) {
        CompoundTag o = tour(p);
        if (o.getInt("fait") >= o.getLongArray("bacs").length) {
            CompoundTag d = depot(p.server, o.getString("dim"));
            if (d == null || p.distanceToSqr(d.getInt("x") + .5, d.getInt("y"), d.getInt("z") + .5) < ARRIVEE * ARRIVEE) paie(p, o);
            else if (!vient) return; // encore en route
        }
        envoie(p, true);
    }

    private static void paie(ServerPlayer p, CompoundTag o) {
        long gain = o.getLong("gain"), j = jour(p.server);
        o.putInt("nb", o.getLong("jour") == j ? o.getInt("nb") + 1 : 1);
        o.putLong("jour", j);
        o.remove("bacs");
        o.remove("fait");
        // La ville paie, comme pour les salaires MineTravail.
        ServerEco.credit(PhoneData.get(p.server), p.getUUID(), gain, "Tournée de collecte des déchets");
        PhoneData.get(p.server).setDirty();
        dit(p, "Tournée terminée : " + ServerEco.money(gain));
    }

    private static CompoundTag depot(MinecraftServer s, String dim) {
        for (Tag x : ServerGps.places(PhoneData.get(s))) {
            CompoundTag l = (CompoundTag) x;
            if (l.getString("dim").equals(dim) && Secours.simple(l.getString("name") + " " + l.getString("cat")).matches("(?s).*(dechet|decharge).*")) return l;
        }
        return null;
    }

    /** Vérifie les poubelles chargées, et les arrivées à la déchetterie. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 40 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag o = tour(p);
            if (enCours(o) && o.getString("dim").equals(dim(p.serverLevel())) && o.getInt("fait") >= o.getLongArray("bacs").length) avance(p, false);
        }
        if (s.getTickCount() % 400 != 0) return;
        boolean change = false;
        for (var it = bacs(s).iterator(); it.hasNext(); ) {
            CompoundTag b = (CompoundTag) it.next();
            BlockPos q = BlockPos.of(b.getLong("p"));
            ServerLevel w = null;
            for (ServerLevel l : s.getAllLevels()) if (dim(l).equals(b.getString("dim"))) w = l;
            if (w == null || !w.isLoaded(q)) continue;
            if (!poubelle(w, q, w.getBlockState(q))) {
                it.remove();
                change = true;
                casse(s, b);
                continue;
            }
            boolean dehors = dehors(w, q);
            if (dehors == b.getBoolean("dehors")) continue;
            b.putBoolean("dehors", dehors);
            change = true;
        }
        if (change) PhoneData.get(s).setDirty();
    }

    /** Sous le ciel, ou sous un petit auvent. */
    private static boolean dehors(ServerLevel w, BlockPos p) {
        for (int[] d : new int[][]{{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
            BlockPos q = p.offset(d[0], 1, d[1]);
            if (w.isLoaded(q) && w.canSeeSky(q)) return true;
        }
        return false;
    }

    /** Une poubelle a disparu : elle sort des tournées en cours, sans être payée. */
    private static void casse(MinecraftServer s, CompoundTag b) {
        CompoundTag tours = racine(s).getCompound("tours");
        for (String u : tours.getAllKeys()) {
            CompoundTag o = tours.getCompound(u);
            if (!enCours(o) || !o.getString("dim").equals(b.getString("dim"))) continue;
            long[] l = o.getLongArray("bacs");
            List<Long> r = new ArrayList<>();
            for (int k = 0; k < l.length; k++) if (k < o.getInt("fait") || l[k] != b.getLong("p")) r.add(l[k]);
            if (r.size() == l.length) continue;
            o.putLong("gain", o.getLong("gain") * r.size() / l.length);
            if (r.isEmpty()) o.remove("bacs");
            else o.putLongArray("bacs", r);
            ServerPlayer p = s.getPlayerList().getPlayer(java.util.UUID.fromString(u));
            if (p != null) envoie(p, true);
        }
    }

    // ------------------------------------------------ téléphone

    /** Carte de MineTravail. {@code gps} : guider jusqu'à la suite. */
    public static void envoie(ServerPlayer p, boolean gps) {
        CompoundTag t = new CompoundTag(), o = tour(p);
        t.putString("a", "dechets");
        t.putBoolean("eboueur", eboueur(p));
        t.putInt("reste", Tournee.PAR_JOUR - (o.getLong("jour") == jour(p.server) ? o.getInt("nb") : 0));
        if (enCours(o)) {
            long[] l = o.getLongArray("bacs");
            int fait = o.getInt("fait");
            t.putInt("fait", fait);
            t.putInt("total", l.length);
            t.putLong("gain", o.getLong("gain"));
            CompoundTag d = fait < l.length ? null : depot(p.server, o.getString("dim"));
            BlockPos q = d != null ? new BlockPos(d.getInt("x"), d.getInt("y"), d.getInt("z")) : BlockPos.of(l[Math.min(fait, l.length - 1)]);
            t.putString("nom", d != null ? d.getString("name") : "Poubelle " + (fait + 1) + " / " + l.length);
            t.putInt("x", q.getX());
            t.putInt("y", q.getY());
            t.putInt("z", q.getZ());
        }
        t.putBoolean("gps", gps && o.getString("dim").equals(dim(p.serverLevel())));
        Net.toPlayer(p, t);
    }

    private static void dit(ServerPlayer p, String texte) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "minetravail");
        t.putString("text", texte);
        Net.toPlayer(p, t);
    }
}
