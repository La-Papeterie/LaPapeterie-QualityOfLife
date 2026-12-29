package com.minephone.server;

import com.minephone.compat.Names;
import com.minephone.network.Net;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Bugs signalés depuis le téléphone (PhoneData.eco.bugs). Ils restent sur le serveur : les administrateurs les lisent dans « Tableau de bord ». */
public final class ServerBugs {
    private ServerBugs() {}

    public static final List<String> GENRES = List.of("Affichage", "Objet perdu", "Argent", "Véhicule", "Téléphone", "Plantage", "Autre");
    public static final List<String> STATUTS = List.of("Nouveau", "En cours", "Corrigé", "Pas un bug");
    /** Gardés au plus ; par joueur : temps entre deux envois (ms) et signalements ouverts. */
    private static final int MAX = 300, OUVERTS = 8;
    private static final long REPOS = 60_000;

    private static CompoundTag root(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("bugs")) e.put("bugs", new CompoundTag());
        CompoundTag r = e.getCompound("bugs");
        if (!r.contains("l")) r.put("l", new ListTag());
        return r;
    }

    private static ListTag liste(MinecraftServer s) {
        return root(s).getList("l", Tag.TAG_COMPOUND);
    }

    /** Tous les signalements, le plus récent d'abord : pour les administrateurs. */
    static ListTag tous(MinecraftServer s) {
        ListTag l = liste(s), out = new ListTag();
        for (int i = l.size() - 1; i >= 0; i--) {
            CompoundTag c = l.getCompound(i).copy();
            c.remove("p");
            out.add(c);
        }
        return out;
    }

    private static boolean ouvert(CompoundTag b) {
        return STATUTS.indexOf(b.getString("statut")) < 2;
    }

    private static String propre(String s, int max) {
        s = s.replaceAll("[\\p{Cntrl}§]", " ").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        switch (t.getString("a")) {
            case "bug_envoie" -> {
                String refus = ajoute(p, t);
                message(p, refus != null ? refus : "Merci, ton signalement est envoyé aux administrateurs");
            }
            case "bug_statut" -> {
                if (!ServerTableau.admin(p) || !STATUTS.contains(t.getString("statut"))) return;
                for (Tag x : liste(p.server)) {
                    CompoundTag b = (CompoundTag) x;
                    if (b.getLong("id") != t.getLong("id")) continue;
                    String rep = propre(t.getString("reponse"), 200);
                    boolean change = !b.getString("statut").equals(t.getString("statut")) || !b.getString("reponse").equals(rep);
                    b.putString("statut", t.getString("statut"));
                    b.putString("reponse", rep);
                    PhoneData.get(p.server).setDirty();
                    ServerPlayer o = p.server.getPlayerList().getPlayer(UUID.fromString(b.getString("p")));
                    if (change && o != null) {
                        message(o, "Ton signalement « " + b.getString("genre") + " » : " + b.getString("statut") + (rep.isEmpty() ? "" : ". " + rep));
                        envoie(o);
                    }
                }
                ServerTableau.envoie(p);
                return;
            }
            default -> {}
        }
        envoie(p);
    }

    /** Range le signalement ; rend la raison du refus, ou null. */
    private static String ajoute(ServerPlayer p, CompoundTag t) {
        String texte = propre(t.getString("texte"), 500), moi = p.getUUID().toString();
        if (texte.length() < 10) return "Explique le bug en quelques mots";
        ListTag l = liste(p.server);
        long now = System.currentTimeMillis();
        int ouverts = 0;
        for (Tag x : l) {
            CompoundTag b = (CompoundTag) x;
            if (!b.getString("p").equals(moi)) continue;
            if (now - b.getLong("ts") < REPOS) return "Attends une minute entre deux signalements";
            if (ouvert(b)) ouverts++;
        }
        if (ouverts >= OUVERTS) return "Tu as déjà " + OUVERTS + " signalements en attente";
        CompoundTag r = root(p.server), b = new CompoundTag();
        long id = r.getLong("suite") + 1;
        r.putLong("suite", id);
        b.putLong("id", id);
        b.putLong("ts", now);
        b.putString("p", moi);
        b.putString("nom", Names.of(p));
        b.putString("genre", GENRES.contains(t.getString("genre")) ? t.getString("genre") : "Autre");
        b.putString("texte", texte);
        b.putLong("pos", p.blockPosition().asLong());
        b.putString("dim", p.level().dimension().location().getPath());
        b.putInt("ips", Math.max(0, Math.min(9999, t.getInt("ips"))));
        b.putInt("ping", p.latency);
        b.putString("version", FabricLoader.getInstance().getModContainer("qualityoflife").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(""));
        b.putString("statut", STATUTS.get(0));
        l.add(b);
        while (l.size() > MAX) { // on perd d'abord les vieux déjà traités
            int i = 0;
            while (i < l.size() && ouvert(l.getCompound(i))) i++;
            l.remove(i < l.size() ? i : 0);
        }
        PhoneData.get(p.server).setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers())
            if (o != p && ServerTableau.admin(o)) message(o, "Bug signalé par " + b.getString("nom") + " (" + b.getString("genre") + ") : " + (texte.length() > 60 ? texte.substring(0, 60) + "…" : texte));
        return null;
    }

    private static void message(ServerPlayer p, String texte) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "bugs");
        t.putString("text", texte);
        Net.toPlayer(p, t);
    }

    /** Ses propres signalements. */
    private static void envoie(ServerPlayer p) {
        ListTag l = new ListTag();
        for (Tag x : tousDe(p)) l.add(x);
        CompoundTag t = new CompoundTag();
        t.putString("a", "bugs");
        t.put("l", l);
        Net.toPlayer(p, t);
    }

    private static List<Tag> tousDe(ServerPlayer p) {
        String moi = p.getUUID().toString();
        ListTag l = liste(p.server);
        List<Tag> out = new java.util.ArrayList<>();
        for (int i = l.size() - 1; i >= 0 && out.size() < 20; i--) if (l.getCompound(i).getString("p").equals(moi)) out.add(l.getCompound(i).copy());
        return out;
    }
}
