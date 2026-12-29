package com.minephone.quetes;

import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Quêtes des premiers pas : réglages des admins et avancement de chaque joueur, rangés dans PhoneData.eco (clé quetes). */
public final class ServerQuetes {
    private ServerQuetes() {}

    private static CompoundTag tout(PhoneData d) {
        if (!d.eco.contains("quetes")) d.eco.put("quetes", new CompoundTag());
        return d.eco.getCompound("quetes");
    }

    /** Missions dans l'ordre : celles d'origine, avec les réglages des admins s'il y en a. */
    private static List<Mission> missions(PhoneData d) {
        CompoundTag r = tout(d).getCompound("missions");
        List<Mission> l = new ArrayList<>();
        for (Mission m : Mission.DEPART) l.add(r.contains(m.id()) ? lis(m.id(), r.getCompound(m.id())) : m);
        return l;
    }

    public static Mission lis(String id, CompoundTag t) {
        return new Mission(id, t.getBoolean("active"), t.getString("titre"), t.getString("texte"), t.getInt("regle"), t.getBoolean("lieu"),
                t.getString("dim"), t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getInt("nombre"), t.getBoolean("gps"));
    }

    public static CompoundTag ecris(Mission m) {
        CompoundTag t = new CompoundTag();
        t.putString("id", m.id());
        t.putBoolean("active", m.active());
        t.putString("titre", m.titre());
        t.putString("texte", m.texte());
        t.putInt("regle", m.regle());
        t.putBoolean("lieu", m.lieu());
        t.putString("dim", m.dim());
        t.putInt("x", m.x());
        t.putInt("y", m.y());
        t.putInt("z", m.z());
        t.putInt("nombre", m.nombre());
        t.putBoolean("gps", m.gps());
        return t;
    }

    /** Avancement du joueur, ou null s'il n'a pas encore vu la fin de la cinématique. */
    private static CompoundTag joueur(PhoneData d, ServerPlayer p) {
        CompoundTag j = tout(d).getCompound("joueurs");
        return j.contains(p.getStringUUID()) ? j.getCompound(p.getStringUUID()) : null;
    }

    private static List<String> faites(CompoundTag j) {
        List<String> l = new ArrayList<>();
        for (Tag x : j.getList("faites", Tag.TAG_STRING)) l.add(x.getAsString());
        return l;
    }

    private static String dim(ServerPlayer p) {
        return p.level().dimension().location().toString();
    }

    /** Retient où commence la mission en cours. Vrai si elle vient de changer. */
    private static boolean suit(PhoneData d, ServerPlayer p, CompoundTag j, Mission m) {
        String id = m == null ? "" : m.id();
        if (j.getString("cours").equals(id)) return false;
        j.putString("cours", id);
        j.putString("dim", dim(p));
        j.putDouble("x", p.getX());
        j.putDouble("z", p.getZ());
        d.setDirty();
        if (m != null && m.perdue()) for (ServerPlayer o : p.server.getPlayerList().getPlayers())
            if (o.hasPermissions(2)) previent(o, com.minephone.compat.Names.of(p) + " est bloqué à la quête « " + m.titre() + " » : son lieu n'est pas placé (appli Quêtes d'un ordinateur).");
        return true;
    }

    private static void finit(PhoneData d, ServerPlayer p, CompoundTag j, List<Mission> l, Mission m) {
        ListTag f = j.getList("faites", Tag.TAG_STRING);
        f.add(StringTag.valueOf(m.id()));
        j.put("faites", f);
        d.setDirty();
        suit(d, p, j, Mission.courante(l, faites(j)));
        envoie(p, true);
    }

    /** À l'arrivée d'un admin : les missions sans lieu. */
    public static void join(ServerPlayer p) {
        if (!p.hasPermissions(2)) return;
        String l = String.join(", ", missions(PhoneData.get(p.server)).stream().filter(Mission::perdue).map(m -> "« " + m.titre() + " »").toList());
        if (!l.isEmpty()) previent(p, "Quêtes sans lieu : " + l + ". Personne ne peut les finir : donne leur place dans l'appli Quêtes d'un ordinateur.");
    }

    private static void previent(ServerPlayer admin, String texte) {
        admin.sendSystemMessage(Component.literal(texte).withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 7) return;
        PhoneData d = PhoneData.get(s);
        List<Mission> l = missions(d);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag j = joueur(d, p);
            if (j == null || p.isSpectator() || !p.isAlive()) continue;
            Mission m = Mission.courante(l, faites(j));
            if (suit(d, p, j, m)) envoie(p, true);
            else if (m != null && m.atteinte(dim(p), p.getX(), p.getY(), p.getZ(), j.getString("dim"), j.getDouble("x"), j.getDouble("z"))) finit(d, p, j, l, m);
        }
    }

    /** {@code neuve} : la mission en cours vient de commencer, son trajet peut se lancer. */
    public static void envoie(ServerPlayer p, boolean neuve) {
        PhoneData d = PhoneData.get(p.server);
        CompoundTag t = new CompoundTag(), j = joueur(d, p);
        t.putString("a", "quetes");
        ListTag l = new ListTag();
        for (Mission m : missions(d)) l.add(ecris(m));
        t.put("missions", l);
        if (j != null) t.put("joueur", j.copy());
        t.putBoolean("neuve", neuve);
        Net.toPlayer(p, t);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        CompoundTag j = joueur(d, p);
        switch (t.getString("a")) {
            case "quete_debut" -> { // fin de la cinématique ; la revoir ne fait pas tout recommencer
                if (j == null) commence(d, p);
            }
            case "quete_valide" -> {
                if (j == null) return;
                List<Mission> l = missions(d);
                Mission m = Mission.courante(l, faites(j));
                if (m != null && m.regle() == Mission.JOUEUR && m.id().equals(t.getString("id"))) finit(d, p, j, l, m);
            }
            case "quete_sync" -> envoie(p, false);
            case "quete_regle" -> {
                if (admin(p)) regle(d, p, t);
            }
            case "quete_recommence" -> { // l'admin essaie ses réglages sur lui-même
                if (admin(p)) commence(d, p);
            }
            default -> {}
        }
    }

    private static boolean admin(ServerPlayer p) {
        if (p.hasPermissions(2)) return true;
        p.displayClientMessage(Component.literal("§cRéglage des quêtes réservé aux administrateurs"), true);
        return false;
    }

    private static void commence(PhoneData d, ServerPlayer p) {
        CompoundTag q = tout(d), js = q.getCompound("joueurs"), j = new CompoundTag();
        js.put(p.getStringUUID(), j);
        q.put("joueurs", js);
        suit(d, p, j, Mission.courante(missions(d), List.of()));
        d.setDirty();
        envoie(p, true);
    }

    private static void regle(PhoneData d, ServerPlayer p, CompoundTag t) {
        Mission m = lis(t.getString("id"), t);
        if (Mission.DEPART.stream().noneMatch(x -> x.id().equals(m.id())) || m.titre().isBlank()) return;
        int regle = Math.max(0, Math.min(2, m.regle()));
        CompoundTag q = tout(d), ms = q.getCompound("missions");
        ms.put(m.id(), ecris(new Mission(m.id(), m.active(), coupe(m.titre(), 40), coupe(m.texte(), 120), regle, m.lieu(),
                m.dim().isBlank() ? dim(p) : coupe(m.dim(), 100), m.x(), m.y(), m.z(), Mission.borne(regle, m.nombre()), m.gps())));
        q.put("missions", ms);
        d.setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) envoie(o, false); // une mission qui change de tour part au prochain tick
    }

    private static String coupe(String s, int n) {
        s = s.trim();
        return s.length() > n ? s.substring(0, n) : s;
    }
}
