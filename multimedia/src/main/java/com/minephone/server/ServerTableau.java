package com.minephone.server;

import com.electricity.eau.ReseauEau;
import com.electricity.grid.Grid;
import com.minephone.api.BusinessApi;
import com.minephone.compat.EcoBridge;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Tableau de bord des administrateurs, sur l'ordinateur : joueurs, métiers, argent en circulation et incidents. Rien ne s'y règle, tout s'y lit. */
public final class ServerTableau {
    private ServerTableau() {}

    private static final int JOURS = 60, INCIDENTS = 80;

    public static boolean admin(ServerPlayer p) {
        return p.hasPermissions(2);
    }

    private static CompoundTag root(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("tableau")) e.put("tableau", new CompoundTag());
        return e.getCompound("tableau");
    }

    // ------------------------------------------------ argent

    /** Comptes des joueurs, comptes des entreprises, en centimes. */
    private record Argent(long joueurs, long entreprises, List<EcoBridge.Acc> riches) {}

    private static Argent argent(MinecraftServer s) {
        Map<UUID, String> biz = new HashMap<>();
        for (BusinessApi.Business b : BusinessApi.all(s)) biz.put(BusinessApi.accountId(b.id()), b.name());
        List<EcoBridge.Acc> l = new ArrayList<>();
        long entreprises = 0;
        if (EcoBridge.present()) { // une seule banque : les comptes CréditCraft n'en sont que l'affichage
            for (EcoBridge.Acc a : EcoBridge.accounts()) {
                if (biz.containsKey(a.id())) entreprises += a.balance();
                else l.add(a);
            }
        } else {
            CompoundTag c = PhoneData.get(s).eco.getCompound("banks");
            for (String k : c.getAllKeys()) {
                UUID u = UUID.fromString(k);
                if (!biz.containsKey(u)) l.add(new EcoBridge.Acc(u, ServerEco.name(s, u), c.getCompound(k).getLong("bal")));
            }
            for (BusinessApi.Business b : BusinessApi.all(s)) entreprises += BusinessApi.balance(s, b.id());
        }
        l.sort((a, b) -> Long.compare(b.balance(), a.balance()));
        return new Argent(l.stream().mapToLong(EcoBridge.Acc::balance).sum(), entreprises, l);
    }

    /** Une fois par jour réel : note l'argent en circulation, pour voir s'il gonfle. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 1200 != 600) return;
        CompoundTag r = root(s);
        String jour = java.time.LocalDate.now().toString();
        if (r.getString("jour").equals(jour)) return;
        r.putString("jour", jour);
        Argent a = argent(s);
        CompoundTag j = new CompoundTag();
        j.putString("j", jour);
        j.putLong("p", a.joueurs);
        j.putLong("e", a.entreprises);
        ListTag l = r.getList("jours", Tag.TAG_COMPOUND);
        l.add(j);
        while (l.size() > JOURS) l.remove(0);
        r.put("jours", l);
        PhoneData.get(s).setDirty();
    }

    // ------------------------------------------------ lecture

    public static void handle(ServerPlayer p, CompoundTag t) {
        if (t.getString("a").equals("tableau_sync")) envoie(p);
    }

    static void envoie(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "tableau");
        if (!admin(p)) {
            t.putBoolean("refus", true);
            Net.toPlayer(p, t);
            return;
        }
        MinecraftServer s = p.server;
        ListTag joueurs = new ListTag();
        long billets = 0;
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            long poche = fr.lapapeterie.economie.money.CashHelper.countCash(o);
            billets += poche;
            CompoundTag c = new CompoundTag();
            c.putString("nom", Names.of(o));
            c.putString("jeu", o.getGameProfile().getName());
            c.putString("metier", ServerJobs.metierSimple(s, o.getUUID()));
            c.putString("dim", o.level().dimension().location().getPath());
            c.putLong("p", o.blockPosition().asLong());
            c.putLong("solde", ServerEco.balance(PhoneData.get(s), o.getUUID()));
            c.putLong("poche", poche);
            c.putInt("ping", o.latency);
            c.putInt("vie", (int) Math.ceil(o.getHealth()));
            joueurs.add(c);
        }
        t.put("joueurs", joueurs);
        t.putInt("places", s.getMaxPlayers());
        t.putFloat("ms", s.getAverageTickTime());
        t.put("metiers", ServerJobs.resume(s));
        Argent a = argent(s);
        t.putLong("comptes", a.joueurs);
        t.putLong("entreprises", a.entreprises);
        t.putLong("billets", billets);
        t.putInt("nbComptes", a.riches.size());
        ListTag riches = new ListTag();
        for (int i = 0; i < Math.min(12, a.riches.size()); i++) riches.add(ligne(a.riches.get(i).name(), a.riches.get(i).balance()));
        t.put("riches", riches);
        ListTag biz = new ListTag();
        BusinessApi.all(s).stream().map(b -> ligne(b.name(), BusinessApi.balance(s, b.id()))).sorted((x, y) -> Long.compare(y.getLong("v"), x.getLong("v"))).limit(12).forEach(biz::add);
        t.put("biz", biz);
        t.put("jours", root(s).getList("jours", Tag.TAG_COMPOUND).copy());
        t.put("incidents", incidents(s));
        t.put("bugs", ServerBugs.tous(s));
        Net.toPlayer(p, t);
    }

    private static CompoundTag ligne(String nom, long v) {
        CompoundTag c = new CompoundTag();
        c.putString("n", nom);
        c.putLong("v", v);
        return c;
    }

    /** Appels d'urgence en cours, puis coupures de courant et d'eau, la plus récente d'abord. */
    private static ListTag incidents(MinecraftServer s) {
        List<CompoundTag> l = new ArrayList<>();
        for (ServerLevel w : s.getAllLevels()) {
            String dim = w.dimension().location().getPath();
            for (CompoundTag i : List.copyOf(Grid.of(w).incidents)) l.add(incident("courant", i.getLong("ts"), i.getString("n"), i.getString("t"), i.getLong("p"), dim));
            for (CompoundTag i : ReseauEau.de(w).histoire()) l.add(incident("eau", i.getLong("ts"), i.getString("n"), i.getString("t"), i.getLong("p"), dim));
        }
        l.addAll(ServerUrgences.incidents());
        l.sort((a, b) -> Long.compare(b.getLong("ts"), a.getLong("ts")));
        ListTag out = new ListTag();
        out.addAll(l.subList(0, Math.min(INCIDENTS, l.size())));
        return out;
    }

    static CompoundTag incident(String genre, long ts, String ou, String quoi, long pos, String dim) {
        CompoundTag t = new CompoundTag();
        t.putString("k", genre);
        t.putLong("ts", ts);
        t.putString("n", ou);
        t.putString("t", quoi);
        t.putLong("p", pos);
        t.putString("dim", dim);
        return t;
    }

    static CompoundTag incident(String genre, long ts, String ou, String quoi, BlockPos pos, String dim) {
        return incident(genre, ts, ou, quoi, pos.asLong(), dim);
    }
}
