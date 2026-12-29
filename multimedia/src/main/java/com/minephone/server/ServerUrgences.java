package com.minephone.server;

import com.minephone.Secours;
import com.minephone.compat.Names;
import com.minephone.item.PhoneItem;
import com.minephone.network.Net;
import fr.lapapeterie.vehicules.fines.FineData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Appels d'urgence (15, 17, 18) : l'alerte part avec la position de l'appelant et arrive chez les agents en service, qui
 * la prennent en charge. Agents : métiers MineTravail de la ville (voir {@link Secours#services}) et policiers de /amendes police.
 */
public final class ServerUrgences {
    private static final long DUREE = 30 * 60_000, ATTENTE = 20_000;

    /** La position reste celle de l'appel : l'appelant peut mourir et réapparaître ailleurs. */
    private record Alerte(long id, String num, UUID joueur, String nom, String tel, String motif, BlockPos pos, String dim,
                          long ts, Map<UUID, String> secours) {}

    /** Enregistrées dans PhoneData, « urgences », avec leur âge : le délai ne court pas pendant que le serveur est arrêté. */
    private static final List<Alerte> ALERTES = new ArrayList<>();
    private static final Set<UUID> HORS_SERVICE = new HashSet<>();
    private static final Map<String, Long> DERNIER = new java.util.HashMap<>();
    private static long suite;

    private ServerUrgences() {}

    /** Avant l'arrêt, à chaque changement et chaque minute : après un plantage, un appel n'a perdu que ce temps. */
    public static void enregistre(MinecraftServer s) {
        PhoneData d = PhoneData.get(s);
        if (ALERTES.isEmpty() && !d.eco.contains("urgences")) return;
        long now = System.currentTimeMillis();
        ListTag l = new ListTag();
        for (Alerte a : ALERTES) {
            CompoundTag t = new CompoundTag(), q = new CompoundTag();
            t.putLong("id", a.id());
            t.putString("num", a.num());
            t.putUUID("joueur", a.joueur());
            t.putString("nom", a.nom());
            t.putString("tel", a.tel());
            t.putString("motif", a.motif());
            t.putLong("pos", a.pos().asLong());
            t.putString("dim", a.dim());
            t.putLong("age", now - a.ts());
            a.secours().forEach((u, n) -> q.putString(u.toString(), n));
            t.put("secours", q);
            l.add(t);
        }
        d.eco.put("urgences", l);
        d.setDirty();
    }

    /** Au démarrage : reprend les appels en cours. */
    public static void reprend(MinecraftServer s) {
        vide();
        long now = System.currentTimeMillis();
        for (net.minecraft.nbt.Tag x : PhoneData.get(s).eco.getList("urgences", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x, q = t.getCompound("secours");
            if (!t.hasUUID("joueur") || !Secours.TOUS.contains(t.getString("num"))) continue;
            Map<UUID, String> secours = new LinkedHashMap<>();
            for (String u : q.getAllKeys()) secours.put(UUID.fromString(u), q.getString(u));
            ALERTES.add(new Alerte(t.getLong("id"), t.getString("num"), t.getUUID("joueur"), t.getString("nom"), t.getString("tel"), t.getString("motif"),
                    BlockPos.of(t.getLong("pos")), t.getString("dim"), now - t.getLong("age"), secours));
            suite = Math.max(suite, t.getLong("id"));
        }
    }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 1200 == 0 && !ALERTES.isEmpty()) envoie(s);
    }

    public static void vide() {
        ALERTES.clear();
        HORS_SERVICE.clear();
        DERNIER.clear();
    }

    /** Services du joueur, en service ou non. */
    public static Set<String> services(ServerPlayer p) {
        Set<String> s = new TreeSet<>(Secours.services(ServerJobs.cityJob(p.server, p.getUUID())));
        if (FineData.get(p.server).isPolice(p.getUUID())) s.add("17");
        s.addAll(Secours.prestations(ServerJobs.metier(p.server, p.getUUID())));
        return s;
    }

    private static boolean repond(ServerPlayer p, String num) {
        return !HORS_SERVICE.contains(p.getUUID()) && !com.minephone.sante.ServerSante.inconscient(p) && services(p).contains(num);
    }

    private static List<ServerPlayer> agents(MinecraftServer s, String num) {
        return s.getPlayerList().getPlayers().stream().filter(p -> repond(p, num)).toList();
    }

    private static Tel telephone(ServerPlayer p) {
        Tel r = null;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var st = p.getInventory().getItem(i);
            if (!(st.getItem() instanceof PhoneItem)) continue;
            String n = PhoneItem.number(st);
            if (!n.isEmpty()) return new Tel(n);
            r = new Tel("");
        }
        return r;
    }

    private record Tel(String numero) {}

    public static void handle(ServerPlayer p, CompoundTag t) {
        long id = t.getLong("alerte");
        switch (t.getString("a")) {
            case "urg_call" -> {
                Tel tel = telephone(p);
                if (tel != null) alerte(p, t.getString("num"), t.getString("motif"), tel.numero());
            }
            case "urg_duty" -> {
                if (t.getBoolean("on")) HORS_SERVICE.remove(p.getUUID());
                else HORS_SERVICE.add(p.getUUID());
            }
            case "urg_cancel" -> fin(p.server, id, a -> a.joueur().equals(p.getUUID()), "demande close par l'appelant", p);
            case "urg_done" -> fin(p.server, id, a -> a.secours().containsKey(p.getUUID()), "Intervention terminée", p);
            case "urg_take" -> {
                Alerte a = trouve(id);
                if (a == null || !repond(p, a.num())) break;
                String nom = Names.of(p);
                if (a.secours().put(p.getUUID(), nom) == null)
                    message(p.server.getPlayerList().getPlayer(a.joueur()), a.num(), Secours.nom(a.num()) + " : " + nom + " est en route");
                CompoundTag g = new CompoundTag();
                g.putString("a", "urg_go");
                g.put("alerte", tag(a, p));
                Net.toPlayer(p, g);
            }
            default -> {}
        }
        envoie(p.server);
    }

    /** Nouvelle alerte à la position du joueur. Appelée aussi par les autres modules. */
    public static void alerte(ServerPlayer p, String num, String motif, String tel) {
        if (!Secours.TOUS.contains(num)) return;
        long now = System.currentTimeMillis();
        for (Alerte a : ALERTES) {
            if (a.joueur().equals(p.getUUID()) && a.num().equals(num)) {
                message(p, num, Secours.nom(num) + " : ton appel est déjà en cours");
                return;
            }
        }
        if (now - DERNIER.getOrDefault(p.getUUID() + num, 0L) < ATTENTE) {
            message(p, num, "Patiente quelques secondes avant de rappeler");
            return;
        }
        DERNIER.put(p.getUUID() + num, now);
        motif = motif.replaceAll("[\\p{Cntrl}§]", " ").trim();
        if (motif.isEmpty()) motif = "Appel vocal";
        Alerte a = new Alerte(++suite, num, p.getUUID(), Names.of(p), tel, motif.length() > 80 ? motif.substring(0, 80) : motif,
                p.blockPosition(), p.level().dimension().location().toString(), now, new LinkedHashMap<>());
        ALERTES.add(a);
        List<ServerPlayer> agents = agents(p.server, num);
        for (ServerPlayer o : agents) {
            CompoundTag n = new CompoundTag();
            n.putString("a", "urg_new");
            n.put("alerte", tag(a, o));
            Net.toPlayer(o, n);
        }
        message(p, num, agents.isEmpty() ? Secours.nom(num) + " : personne en service, ton appel reste en attente"
                : Secours.nom(num) + " : appel reçu, reste où tu es");
        envoie(p.server);
    }

    public static boolean enService(MinecraftServer s, String num) {
        return !agents(s, num).isEmpty();
    }

    /** Un joueur inconscient appelle le SAMU, s'il a un téléphone sur lui. */
    public static void malaise(ServerPlayer p) {
        Tel tel = telephone(p);
        if (tel == null) p.displayClientMessage(net.minecraft.network.chat.Component.literal("Tu n'as pas de téléphone sur toi"), true);
        else alerte(p, "15", "Personne inconsciente", tel.numero());
    }

    /** Vrai si le SAMU a déjà un appel de ce joueur. */
    public static boolean appele(ServerPlayer p) {
        return ALERTES.stream().anyMatch(a -> a.joueur().equals(p.getUUID()) && a.num().equals("15"));
    }

    /** Le joueur n'a plus besoin du SAMU : son appel se ferme et les secours en route sont prévenus. */
    public static void clot(ServerPlayer p, String texte) {
        if (!appele(p)) return;
        for (Alerte a : List.copyOf(ALERTES)) if (a.joueur().equals(p.getUUID()) && a.num().equals("15")) fin(p.server, a.id(), x -> true, texte, p);
        envoie(p.server);
    }

    /** Appels en cours, pour le tableau de bord. */
    static List<CompoundTag> incidents() {
        return ALERTES.stream().map(a -> ServerTableau.incident("urgence", a.ts(), a.nom(), a.num() + ", " + a.motif() + (a.secours().isEmpty() ? " : personne en route" : " : " + String.join(", ", a.secours().values()) + " en route"),
                a.pos(), a.dim().substring(a.dim().indexOf(':') + 1))).toList();
    }

    private static Alerte trouve(long id) {
        return ALERTES.stream().filter(a -> a.id() == id).findFirst().orElse(null);
    }

    private static void fin(MinecraftServer s, long id, java.util.function.Predicate<Alerte> droit, String texte, ServerPlayer par) {
        Alerte a = trouve(id);
        if (a == null || !droit.test(a)) return;
        ALERTES.remove(a);
        Set<UUID> qui = new HashSet<>(a.secours().keySet());
        qui.add(a.joueur());
        qui.remove(par.getUUID());
        for (UUID u : qui) message(s.getPlayerList().getPlayer(u), a.num(), Secours.nom(a.num()) + " : " + texte);
    }

    private static void message(ServerPlayer p, String num, String texte) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", Secours.appli(num));
        t.putString("text", texte);
        Net.toPlayer(p, t);
    }

    private static CompoundTag tag(Alerte a, ServerPlayer pour) {
        CompoundTag t = new CompoundTag();
        t.putLong("id", a.id());
        t.putString("num", a.num());
        t.putString("nom", a.nom());
        t.putString("tel", a.tel());
        t.putString("motif", a.motif());
        t.putInt("x", a.pos().getX());
        t.putInt("y", a.pos().getY());
        t.putInt("z", a.pos().getZ());
        t.putString("dim", a.dim());
        t.putLong("ts", a.ts());
        t.putBoolean("moi", a.joueur().equals(pour.getUUID()));
        t.putBoolean("pris", a.secours().containsKey(pour.getUUID()));
        ListTag l = new ListTag();
        for (String n : a.secours().values()) l.add(StringTag.valueOf(n));
        t.put("secours", l);
        return t;
    }

    /** Chaque joueur reçoit ses propres appels, et les agents en service ceux de leur service. */
    private static void envoie(MinecraftServer s) {
        long now = System.currentTimeMillis();
        ALERTES.removeIf(a -> now - a.ts() > DUREE);
        enregistre(s);
        CompoundTag dispo = new CompoundTag();
        for (String n : Secours.TOUS) dispo.putInt(n, agents(s, n).size());
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag t = new CompoundTag();
            t.putString("a", "urg");
            t.put("dispo", dispo.copy());
            t.putString("services", String.join(" ", services(p)));
            t.putBoolean("duty", !HORS_SERVICE.contains(p.getUUID()));
            ListTag l = new ListTag();
            for (Alerte a : ALERTES) if (a.joueur().equals(p.getUUID()) || a.secours().containsKey(p.getUUID()) || repond(p, a.num())) l.add(tag(a, p));
            t.put("alertes", l);
            Net.toPlayer(p, t);
        }
    }
}
