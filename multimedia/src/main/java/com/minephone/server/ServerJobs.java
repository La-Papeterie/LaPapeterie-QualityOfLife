package com.minephone.server;

import com.minephone.JobTags;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * MineTravail : offres d'emploi publiées par les agents de la ville (op) ou par les patrons d'entreprises MineBusiness
 * (clé « biz » de l'offre ; nom et adresse viennent toujours de MineBusiness), candidatures des joueurs connectés à
 * MineConnect, embauche (« #Métier - pseudo ») et salaire versé chaque jour de jeu travaillé sur le compte CréditCraft.
 */
public final class ServerJobs {
    private ServerJobs() {}

    /** offers : liste d'offres ; apps : candidatures ; staff : uuid → {job, since} ; seen : uuids ayant travaillé aujourd'hui. */
    static CompoundTag root(PhoneData d) {
        if (!d.eco.contains("jobs")) d.eco.put("jobs", new CompoundTag());
        return d.eco.getCompound("jobs");
    }

    static ListTag list(CompoundTag r, String k) {
        if (!r.contains(k)) r.put(k, new ListTag());
        return r.getList(k, Tag.TAG_COMPOUND);
    }

    static CompoundTag staff(CompoundTag r) {
        if (!r.contains("staff")) r.put("staff", new CompoundTag());
        return r.getCompound("staff");
    }

    static CompoundTag offer(CompoundTag r, long id) {
        for (Tag x : list(r, "offers")) if (((CompoundTag) x).getLong("id") == id) return (CompoundTag) x;
        return null;
    }

    static int employees(CompoundTag r, long job) {
        int n = 0;
        CompoundTag s = staff(r);
        for (String k : s.getAllKeys()) if (s.getCompound(k).getLong("job") == job) n++;
        return n;
    }

    /** Nom et préfixe du métier de la ville occupé par ce joueur, "" sinon. Les postes d'entreprise ne comptent pas : leur patron choisit le nom. */
    static String cityJob(MinecraftServer s, UUID id) {
        CompoundTag r = root(PhoneData.get(s)), o = offer(r, staff(r).getCompound(id.toString()).getLong("job"));
        return o == null || o.contains("biz") ? "" : o.getString("name") + " " + o.getString("tag");
    }

    /** Nom et préfixe du métier, de la ville ou d'une entreprise, "" sans emploi. Ne donne aucun pouvoir : un patron choisit le nom de ses postes. */
    public static String metier(MinecraftServer s, UUID id) {
        CompoundTag r = root(PhoneData.get(s)), o = offer(r, staff(r).getCompound(id.toString()).getLong("job"));
        return o == null ? "" : o.getString("name") + " " + o.getString("tag");
    }

    /** Nom du métier seul, "" sans emploi. */
    static String metierSimple(MinecraftServer s, UUID id) {
        CompoundTag r = root(PhoneData.get(s)), o = offer(r, staff(r).getCompound(id.toString()).getLong("job"));
        return o == null ? "" : o.getString("name");
    }

    /** Pour le tableau de bord : chaque métier, son employeur, ses postes, qui est connecté et son salaire. */
    static ListTag resume(MinecraftServer s) {
        PhoneData d = PhoneData.get(s);
        CompoundTag r = root(d), st = staff(r);
        ListTag l = new ListTag();
        for (Tag x : list(r, "offers")) {
            CompoundTag o = (CompoundTag) x, c = new CompoundTag();
            int n = 0, la = 0;
            for (String k : st.getAllKeys()) if (st.getCompound(k).getLong("job") == o.getLong("id")) {
                n++;
                if (s.getPlayerList().getPlayer(UUID.fromString(k)) != null) la++;
            }
            c.putString("nom", o.getString("name"));
            c.putString("biz", o.contains("biz") ? com.minephone.api.BusinessApi.name(s, o.getString("biz")) : "");
            c.putInt("n", n);
            c.putInt("la", la);
            c.putInt("places", o.getInt("places"));
            c.putLong("salaire", o.getLong("salary"));
            l.add(c);
        }
        return l;
    }

    /** Entreprise qui emploie ce joueur, "" sinon. */
    public static String entreprise(MinecraftServer s, UUID id) {
        CompoundTag r = root(PhoneData.get(s)), o = offer(r, staff(r).getCompound(id.toString()).getLong("job"));
        return o == null ? "" : o.getString("biz");
    }

    /** Recharge les préfixes « #Métier » (démarrage, embauche, renvoi, renommage d'une offre). */
    public static void reloadTags(MinecraftServer server) {
        CompoundTag r = root(PhoneData.get(server)), s = staff(r);
        JobTags.SERVER.clear();
        for (String k : s.getAllKeys()) {
            CompoundTag o = offer(r, s.getCompound(k).getLong("job"));
            if (o != null) JobTags.SERVER.put(UUID.fromString(k), o.getString("tag"));
        }
        CompoundTag t = tagsPacket();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.toPlayer(p, t.copy());
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), server.getPlayerList().getPlayers()));
    }

    static CompoundTag tagsPacket() {
        CompoundTag t = new CompoundTag(), m = new CompoundTag();
        JobTags.SERVER.forEach((id, tag) -> m.putString(id.toString(), tag));
        t.putString("a", "job_tags");
        t.put("tags", m);
        return t;
    }

    public static void join(ServerPlayer p) {
        if (JobTags.SERVER.isEmpty() && !staff(root(PhoneData.get(p.server))).isEmpty()) reloadTags(p.server);
        Net.toPlayer(p, tagsPacket());
    }

    private static void toast(ServerPlayer p, String text) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "minetravail");
        t.putString("text", text);
        Net.toPlayer(p, t);
    }

    private static void mail(MinecraftServer s, String to, String subj, String body) {
        if (to != null && !to.isEmpty()) ServerMail.deliver(s, "recrutement@minetravail.fr", to, subj, body);
    }

    // ------------------------------------------------ salaire

    private static long lastDay = -1;

    /** Chaque seconde : note qui a travaillé ; au lever du jour, verse le salaire de la veille. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        PhoneData d = PhoneData.get(s);
        CompoundTag r = root(d), st = staff(r);
        if (st.isEmpty()) return;
        CompoundTag seen = r.getCompound("seen");
        for (ServerPlayer p : s.getPlayerList().getPlayers())
            if (st.contains(p.getUUID().toString()) && !seen.contains(p.getUUID().toString())) seen.putBoolean(p.getUUID().toString(), true);
        r.put("seen", seen);
        long day = s.overworld().getDayTime() / 24000;
        if (lastDay < 0) lastDay = r.contains("day") ? r.getLong("day") : day;
        if (day <= lastDay) return;
        lastDay = day;
        r.putLong("day", day);
        // shortcut: un salaire par jour de jeu où le joueur s'est connecté, payé par la ville (argent créé) ; à relier à un compte « Mairie » si l'économie le demande
        for (String k : seen.getAllKeys()) {
            if (!st.contains(k)) continue;
            CompoundTag o = offer(r, st.getCompound(k).getLong("job"));
            if (o == null || o.getLong("salary") <= 0) continue;
            UUID id = UUID.fromString(k);
            // Poste d'entreprise : c'est elle qui paie (sinon un patron créerait de l'argent en embauchant un ami)
            if (o.contains("biz")) {
                String biz = o.getString("biz");
                CompoundTag b = company(d, biz);
                if (b == null) continue;
                if (ServerBusiness.balance(s, biz) < o.getLong("salary")) {
                    toast(s.getPlayerList().getPlayer(id), "Salaire non versé : " + b.getString("name") + " n'a plus assez d'argent");
                    toast(boss(s, b), "Salaire impayé (" + ServerEco.name(s, id) + ") : le compte de " + b.getString("name") + " est insuffisant");
                    continue;
                }
                ServerBusiness.credit(s, biz, -o.getLong("salary"), "Salaire - " + ServerEco.name(s, id));
            }
            ServerEco.credit(d, id, o.getLong("salary"), "Salaire MineTravail - " + o.getString("name"));
            toast(s.getPlayerList().getPlayer(id), "Salaire versé : " + ServerEco.money(o.getLong("salary")));
        }
        r.put("seen", new CompoundTag());
        d.setDirty();
    }

    // ------------------------------------------------ entreprises MineBusiness

    /** Entreprise acceptée, ou null. */
    private static CompoundTag company(PhoneData d, String id) {
        CompoundTag b = id.isEmpty() ? null : ServerBusiness.get(d, id);
        return b == null || !b.getString("status").equals(ServerBusiness.ACCEPTED) ? null : b;
    }

    /** Patron de l'entreprise s'il est connecté, ou null. */
    private static ServerPlayer boss(MinecraftServer s, CompoundTag b) {
        return s.getPlayerList().getPlayer(UUID.fromString(b.getString("owner")));
    }

    /** Peut gérer cette offre : agent de la ville, ou patron de l'entreprise qui la publie. */
    private static boolean manages(ServerPlayer p, PhoneData d, CompoundTag offer) {
        if (p.hasPermissions(2)) return true;
        CompoundTag b = offer == null ? null : company(d, offer.getString("biz"));
        return b != null && ServerBusiness.isOwner(b, p.getUUID());
    }

    /** Retire des offres et leurs employés. */
    private static void drop(MinecraftServer s, CompoundTag r, java.util.function.Predicate<CompoundTag> which) {
        list(r, "offers").removeIf(x -> which.test((CompoundTag) x));
        CompoundTag st = staff(r);
        for (String k : List.copyOf(st.getAllKeys())) if (offer(r, st.getCompound(k).getLong("job")) == null) st.remove(k);
        reloadTags(s);
    }

    /** Entreprise fermée : ses offres et ses postes disparaissent. */
    static void removeCompany(MinecraftServer s, PhoneData d, String biz) {
        drop(s, root(d), o -> o.getString("biz").equals(biz));
    }

    // ------------------------------------------------ paquets « job_* »

    public static void handle(ServerPlayer p, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        CompoundTag r = root(d);
        String a = t.getString("a");
        boolean logged = ServerMail.session(d, p) != null;
        switch (a) {
            case "job_sync" -> {}
            case "job_apply" -> {
                CompoundTag o = offer(r, t.getLong("job"));
                if (!logged) {
                    toast(p, "Connecte-toi à MineConnect pour postuler");
                    break;
                }
                if (o == null || !o.getBoolean("open")) {
                    toast(p, "Cette offre n'est plus disponible");
                    break;
                }
                var proprete = com.minephone.skills.Hygiene.etat(p);
                if (proprete.sale()) {
                    toast(p, "Lave-toi avant de postuler : personne n'embauche quelqu'un d'aussi sale");
                    break;
                }
                for (Tag x : list(r, "apps")) {
                    CompoundTag ap = (CompoundTag) x;
                    if (ap.getUUID("player").equals(p.getUUID()) && ap.getLong("job") == o.getLong("id") && ap.getString("status").equals("wait")) {
                        toast(p, "Candidature déjà envoyée");
                        return;
                    }
                }
                CompoundTag ap = new CompoundTag();
                ap.putLong("id", d.id());
                ap.putLong("job", o.getLong("id"));
                ap.putUUID("player", p.getUUID());
                ap.putString("name", ServerEco.name(p.server, p.getUUID()));
                ap.putString("email", ServerMail.email(p));
                ap.putString("text", clip(t.getString("text"), 400));
                ap.putString("tenue", proprete == com.minephone.skills.Proprete.PROPRE ? "présentation soignée" : "présentation négligée");
                ap.putString("status", "wait");
                ap.putLong("ts", System.currentTimeMillis());
                list(r, "apps").add(ap);
                toast(p, "Candidature envoyée : " + o.getString("name"));
                CompoundTag b = company(d, o.getString("biz"));
                ServerPlayer boss = b == null ? null : boss(p.server, b);
                if (boss != null && boss != p) {
                    toast(boss, "Nouvelle candidature : " + o.getString("name") + " (" + b.getString("name") + ")");
                    send(boss, d, r);
                }
            }
            case "job_cancel" -> list(r, "apps").removeIf(x -> ((CompoundTag) x).getLong("id") == t.getLong("app")
                    && ((CompoundTag) x).getUUID("player").equals(p.getUUID()) && ((CompoundTag) x).getString("status").equals("wait"));
            case "job_quit" -> {
                if (staff(r).contains(p.getUUID().toString())) {
                    staff(r).remove(p.getUUID().toString());
                    reloadTags(p.server);
                    toast(p, "Tu as démissionné");
                }
            }
            default -> manage(p, d, r, a, t);
        }
        d.setDirty();
        send(p, d, r);
    }

    /** Gestion des offres : chaque action vérifie que le joueur gère l'offre concernée. */
    private static void manage(ServerPlayer p, PhoneData d, CompoundTag r, String a, CompoundTag t) {
        switch (a) {
            case "job_save" -> {
                String name = clip(t.getString("name"), 32);
                if (name.isBlank()) return;
                CompoundTag o = t.getLong("id") == 0 ? null : offer(r, t.getLong("id"));
                String biz = o == null ? t.getString("biz") : o.getString("biz"), tag = clip(t.getString("tag").replace("#", ""), 20);
                if (tag.isBlank()) tag = clip(name, 20);
                if (o != null ? !manages(p, d, o) : biz.isEmpty() && !p.hasPermissions(2)) return;
                if (!biz.isEmpty()) {
                    CompoundTag b = company(d, biz);
                    if (b == null || !p.hasPermissions(2) && !ServerBusiness.isOwner(b, p.getUUID())) return;
                    if (ServerBusiness.addressLabel(b).isEmpty()) {
                        toast(p, "Renseigne d'abord l'adresse de " + b.getString("name") + " dans MineBusiness");
                        return;
                    }
                    int count = 0;
                    for (Tag x : list(r, "offers")) {
                        CompoundTag other = (CompoundTag) x;
                        if (other.getString("biz").equals(biz)) count++;
                        else if (other.getString("tag").equalsIgnoreCase(tag)) { // pas de faux « #Police »
                            toast(p, "Le préfixe #" + tag + " est déjà utilisé par un autre employeur");
                            return;
                        }
                    }
                    if (o == null && count >= 20) {
                        toast(p, "20 postes au maximum par entreprise");
                        return;
                    }
                }
                if (o == null) {
                    o = new CompoundTag();
                    if (!biz.isEmpty()) o.putString("biz", biz);
                    o.putLong("id", d.id());
                    o.putLong("created", System.currentTimeMillis());
                    list(r, "offers").add(o);
                }
                o.putString("name", name);
                o.putString("tag", tag);
                o.putString("desc", clip(t.getString("desc"), 600));
                o.putString("place", clip(t.getString("place"), 40));
                o.putLong("salary", Math.max(0, Math.min(100_000_00L, t.getLong("salary"))));
                o.putInt("places", Math.max(0, Math.min(99, t.getInt("places"))));
                o.putBoolean("open", t.getBoolean("open"));
                reloadTags(p.server);
            }
            case "job_delete" -> {
                long id = t.getLong("id");
                if (manages(p, d, offer(r, id))) drop(p.server, r, x -> x.getLong("id") == id);
            }
            case "job_decide" -> {
                for (Tag x : list(r, "apps")) {
                    CompoundTag ap = (CompoundTag) x;
                    if (ap.getLong("id") != t.getLong("app") || !ap.getString("status").equals("wait")) continue;
                    CompoundTag o = offer(r, ap.getLong("job"));
                    if (o == null || !manages(p, d, o)) return;
                    boolean yes = t.getBoolean("accept");
                    if (yes && o.getInt("places") > 0 && employees(r, o.getLong("id")) >= o.getInt("places")) {
                        toast(p, "Plus de poste libre pour " + o.getString("name"));
                        return;
                    }
                    ap.putString("status", yes ? "ok" : "no");
                    ap.putString("note", clip(t.getString("note"), 200));
                    ap.putString("by", p.getGameProfile().getName());
                    UUID who = ap.getUUID("player");
                    ServerPlayer target = p.server.getPlayerList().getPlayer(who);
                    if (yes) {
                        CompoundTag e = new CompoundTag();
                        e.putLong("job", o.getLong("id"));
                        e.putLong("since", System.currentTimeMillis());
                        staff(r).put(who.toString(), e);
                        reloadTags(p.server);
                    }
                    String msg = yes ? "Félicitations ! Tu es embauché(e) : " + o.getString("name") + " (" + ServerEco.money(o.getLong("salary")) + " par jour)."
                            : "Ta candidature pour « " + o.getString("name") + " » n'a pas été retenue.";
                    if (!ap.getString("note").isEmpty()) {
                        CompoundTag b = company(d, o.getString("biz"));
                        msg += "\n\nMessage de " + (b == null ? "la mairie" : b.getString("name")) + " : " + ap.getString("note");
                    }
                    mail(p.server, ap.getString("email"), "MineTravail : " + o.getString("name"), msg);
                    toast(target, yes ? "Embauché(e) : " + o.getString("name") : "Candidature refusée : " + o.getString("name"));
                    return;
                }
            }
            case "job_fire" -> {
                String k = t.getUUID("player").toString();
                if (staff(r).contains(k) && manages(p, d, offer(r, staff(r).getCompound(k).getLong("job")))) {
                    staff(r).remove(k);
                    reloadTags(p.server);
                    toast(p.server.getPlayerList().getPlayer(t.getUUID("player")), "Tu as été retiré(e) de ton poste");
                }
            }
            default -> {}
        }
    }

    private static String clip(String s, int n) {
        s = s.replaceAll("[\\p{Cntrl}&&[^\n]]", "").trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    static void send(ServerPlayer p, PhoneData d, CompoundTag r) {
        CompoundTag out = new CompoundTag();
        out.putString("a", "jobs");
        out.putBoolean("admin", p.hasPermissions(2));
        out.putBoolean("logged", ServerMail.session(d, p) != null);
        ListTag companies = new ListTag();
        for (String id : ServerBusiness.of(d, p.getUUID())) {
            CompoundTag b = ServerBusiness.get(d, id);
            if (!ServerBusiness.isOwner(b, p.getUUID())) continue;
            CompoundTag c = new CompoundTag();
            c.putString("id", id);
            c.putString("name", b.getString("name"));
            c.putString("act", b.getString("act"));
            c.putString("addr", ServerBusiness.addressLabel(b));
            c.putLong("bal", ServerBusiness.balance(p.server, id));
            companies.add(c);
        }
        out.put("companies", companies);
        ListTag offers = new ListTag();
        for (Tag x : list(r, "offers")) {
            CompoundTag o = ((CompoundTag) x).copy();
            if (!o.getBoolean("open") && !manages(p, d, o)) continue;
            CompoundTag b = company(d, o.getString("biz"));
            if (b != null) {
                o.putString("company", b.getString("name"));
                o.putString("place", ServerBusiness.addressLabel(b));
            }
            o.putInt("taken", employees(r, o.getLong("id")));
            offers.add(o);
        }
        out.put("offers", offers);
        ListTag mine = new ListTag(), all = new ListTag();
        for (Tag x : list(r, "apps")) {
            CompoundTag ap = (CompoundTag) x;
            if (ap.getUUID("player").equals(p.getUUID())) mine.add(ap.copy());
            if (manages(p, d, offer(r, ap.getLong("job")))) all.add(ap.copy());
        }
        out.put("myApps", mine);
        CompoundTag me = staff(r).getCompound(p.getUUID().toString());
        if (me.contains("job")) out.put("myJob", me.copy());
        out.put("apps", all);
        ListTag st = new ListTag();
        CompoundTag s = staff(r);
        for (String k : s.getAllKeys()) {
            if (!manages(p, d, offer(r, s.getCompound(k).getLong("job")))) continue;
            CompoundTag e = s.getCompound(k).copy();
            e.putUUID("player", UUID.fromString(k));
            e.putString("name", ServerEco.name(p.server, UUID.fromString(k)));
            st.add(e);
        }
        out.put("staff", st);
        Net.toPlayer(p, out);
        Dechets.envoie(p, false);
    }
}
