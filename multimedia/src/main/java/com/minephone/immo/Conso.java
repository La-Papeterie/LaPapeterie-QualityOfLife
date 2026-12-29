package com.minephone.immo;

import com.electricity.eau.Abonne;
import com.electricity.eau.ReseauEau;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.Panel;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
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

/**
 * Consommation d'électricité et d'eau par logement, pour l'appli « Conso ». Un compteur posé dans un logement (ou contre) lui appartient :
 * rien à relier. Rangé dans le logement, « conso » : alias, r (dernier index lu de chaque compteur), jours (28 derniers jours du monde :
 * j, e en Wh, l en litres, ce et cl en centimes) et alertes.
 */
public final class Conso {
    private Conso() {}

    private static final int JOURS = 28, ALERTES = 20, TICKS = 100;

    /** Compteurs d'un logement, retrouvés à chaque passage. */
    record Compteurs(ServerLevel monde, List<Node> elec, Map<Long, Abonne> eau) {}

    private static final Map<Long, Compteurs> COMPTEURS = new HashMap<>();

    static CompoundTag de(CompoundTag l) {
        if (!l.contains("conso")) l.put("conso", new CompoundTag());
        return l.getCompound("conso");
    }

    static String nom(CompoundTag l) {
        String a = l.getCompound("conso").getString("alias");
        return a.isEmpty() ? l.getString("nom") : a;
    }

    static Compteurs compteurs(CompoundTag l) { return COMPTEURS.get(l.getLong("id")); }

    public static void vide() { COMPTEURS.clear(); }

    private static void cherche(MinecraftServer s) {
        COMPTEURS.clear();
        for (ServerLevel w : s.getAllLevels()) {
            for (Node n : Grid.of(w).equipment()) if (n.kind == Node.Kind.PANEL) {
                CompoundTag l = Logements.autour(w, BlockPos.of(n.pos), Logements.BOITE);
                if (l != null) pour(w, l).elec.add(n);
            }
            Map<Long, Abonne> eau = ReseauEau.de(w).compteurs;
            eau.forEach((p, a) -> {
                CompoundTag l = Logements.autour(w, BlockPos.of(p), Logements.BOITE);
                if (l != null) pour(w, l).eau.put(p, a);
            });
        }
        // un compteur derrière un autre du même logement a déjà son eau comptée
        for (Compteurs c : COMPTEURS.values()) c.eau.values().removeIf(a -> c.eau.containsKey(a.amont));
    }

    private static Compteurs pour(ServerLevel w, CompoundTag l) {
        return COMPTEURS.computeIfAbsent(l.getLong("id"), k -> new Compteurs(w, new ArrayList<>(), new HashMap<>()));
    }

    // ------------------------------------------------ relevé

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % TICKS != 13) return;
        cherche(s);
        long jour = s.overworld().getDayTime() / 24000;
        boolean change = false;
        for (CompoundTag l : Logements.liste(s)) {
            Compteurs c = compteurs(l);
            if (c != null) change |= releve(l, c, jour);
        }
        Factures.tick(s, jour);
        CompoundTag vus = vus(s);
        long now = System.currentTimeMillis();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) vus.putLong(p.getUUID().toString(), now);
        if (change) PhoneData.get(s).setDirty();
    }

    private static boolean releve(CompoundTag l, Compteurs c, long jour) {
        CompoundTag t = de(l), r = t.getCompound("r"), neuf = new CompoundTag();
        double wh = 0, litres = 0, ce = 0, cl = 0;
        for (Node n : c.elec) {
            String k = "e" + n.pos;
            double d = Releve.ecart(r.contains(k), r.getDouble(k), n.energy);
            neuf.putDouble(k, n.energy);
            wh += d;
            ce += Releve.elec(d, n.board.price);
        }
        for (var e : c.eau.entrySet()) {
            String k = "l" + e.getKey();
            double d = Releve.ecart(r.contains(k), r.getDouble(k), e.getValue().litres);
            neuf.putDouble(k, e.getValue().litres);
            litres += d;
            cl += Releve.eau(d, e.getValue().prix);
        }
        boolean change = wh > 0 || litres > 0 || !neuf.getAllKeys().equals(r.getAllKeys());
        t.put("r", neuf);
        ListTag j = t.getList("jours", Tag.TAG_COMPOUND);
        CompoundTag q = j.isEmpty() ? null : j.getCompound(j.size() - 1);
        if (q == null || q.getLong("j") != jour) {
            q = new CompoundTag();
            q.putLong("j", jour);
            j.add(q);
            while (j.size() > JOURS) j.remove(0);
            change = true;
        }
        for (var v : Map.of("e", wh, "l", litres, "ce", ce, "cl", cl).entrySet()) q.putDouble(v.getKey(), q.getDouble(v.getKey()) + v.getValue());
        t.put("jours", j);
        if (Logements.chef(l) != null) Factures.compte(t, wh, litres, ce, cl);
        return change;
    }

    // ------------------------------------------------ alertes

    /** Coupure notée par le réseau électrique. {@code cause} : voir Incidents. */
    public static void courant(ServerLevel w, CompoundTag i) {
        String cause = i.getString("k");
        if (cause.equals("main") || cause.equals("cable")) return; // coupé à la main sur place : il le sait
        String circuit = i.getString("cn");
        alerte(w, BlockPos.of(i.getLong("p")), "courant", (circuit.isEmpty() ? "" : circuit + ", ") + i.getString("t"));
    }

    /** Événement noté par le réseau d'eau. */
    public static void eau(ServerLevel w, long pos, String genre, String texte) {
        if (genre.equals("fuite") || genre.equals("limite") || genre.equals("reseau")) alerte(w, BlockPos.of(pos), genre.equals("fuite") ? "fuite" : "eau", texte);
    }

    private static void alerte(ServerLevel w, BlockPos p, String genre, String texte) {
        CompoundTag l = Logements.autour(w, p, Logements.BOITE);
        if (l != null) alerte(w.getServer(), l, genre, texte);
    }

    static void alerte(MinecraftServer s, CompoundTag l, String genre, String texte) {
        CompoundTag t = de(l), a = new CompoundTag();
        a.putLong("ts", System.currentTimeMillis());
        a.putString("k", genre);
        a.putString("t", texte);
        ListTag q = t.getList("alertes", Tag.TAG_COMPOUND);
        q.add(0, a);
        while (q.size() > ALERTES) q.remove(q.size() - 1);
        t.put("alertes", q);
        PhoneData.get(s).setDirty();
        for (UUID u : Logements.occupants(l)) dit(s.getPlayerList().getPlayer(u), nom(l) + " : " + texte);
    }

    private static CompoundTag vus(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("consoVu")) e.put("consoVu", new CompoundTag());
        return e.getCompound("consoVu");
    }

    /** À la connexion : ce qui s'est passé chez soi pendant l'absence. */
    public static void join(ServerPlayer p) {
        long vu = vus(p.server).getLong(p.getUUID().toString());
        if (vu == 0) return;
        for (CompoundTag l : Logements.liste(p.server)) {
            if (!Logements.occupants(l).contains(p.getUUID())) continue;
            List<CompoundTag> a = l.getCompound("conso").getList("alertes", Tag.TAG_COMPOUND).stream().map(x -> (CompoundTag) x).filter(x -> x.getLong("ts") > vu).toList();
            if (!a.isEmpty()) dit(p, nom(l) + ", pendant ton absence : " + a.get(0).getString("t") + (a.size() > 1 ? " (et " + (a.size() - 1) + " autre" + (a.size() > 2 ? "s)" : ")") : ""));
        }
    }

    static void dit(ServerPlayer p, String texte) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "conso");
        t.putString("text", texte);
        Net.toPlayer(p, t);
    }

    // ------------------------------------------------ appli

    public static void handle(ServerPlayer p, CompoundTag t) {
        if (t.getString("a").equals("conso_nom")) {
            CompoundTag l = Logements.trouve(p.server, t.getLong("id"));
            if (l == null || !Logements.occupants(l).contains(p.getUUID())) return;
            String n = t.getString("nom").replaceAll("[\\p{Cntrl}§]", " ").trim();
            de(l).putString("alias", n.length() > 24 ? n.substring(0, 24) : n);
            PhoneData.get(p.server).setDirty();
        }
        envoie(p);
    }

    static void envoie(ServerPlayer p) {
        ListTag out = new ListTag();
        for (CompoundTag l : Logements.liste(p.server)) {
            if (!Logements.occupants(l).contains(p.getUUID())) continue;
            CompoundTag o = new CompoundTag(), t = de(l);
            o.putLong("id", l.getLong("id"));
            o.putString("nom", nom(l));
            o.putString("vrai", l.getString("nom"));
            o.put("jours", t.getList("jours", Tag.TAG_COMPOUND).copy());
            o.put("alertes", t.getList("alertes", Tag.TAG_COMPOUND).copy());
            Compteurs c = compteurs(l);
            o.putInt("ne", c == null ? 0 : c.elec.size());
            o.putInt("nl", c == null ? 0 : c.eau.size());
            if (c != null) {
                double w = 0, d = 0;
                String coupe = "", eau = "";
                boolean fuite = false;
                for (Node n : c.elec) {
                    w += n.board.load;
                    String k = n.board.cut(n.energy);
                    if (!k.isEmpty()) coupe = switch (k) {
                        case "remote" -> "Coupé par la compagnie";
                        case "quota" -> "Limite atteinte";
                        default -> n.board.main.tripped ? "Disjoncteur général sauté" : "Coupé au tableau";
                    };
                    else if (n.board.volts < 1) coupe = "Pas de courant dans la rue";
                    else for (Panel.Breaker b : n.board.circuits) if (b.tripped) coupe = "Sauté : " + (b.name.isEmpty() ? "un circuit" : b.name);
                }
                for (Abonne a : c.eau.values()) {
                    d += a.debit;
                    fuite |= a.coule >= Abonne.FUITE;
                    String k = a.raison();
                    if (!k.isEmpty()) eau = k.equals("reseau") ? "Coupée par la compagnie" : k.equals("limite") ? "Limite atteinte" : "Vanne fermée";
                    else if (!a.arrive) eau = "Pas d'eau dans la rue";
                }
                o.putDouble("w", w);
                o.putDouble("d", d);
                o.putString("coupe", coupe);
                o.putString("eau", fuite && eau.isEmpty() ? "Fuite possible" : eau);
            }
            out.add(o);
        }
        CompoundTag t = new CompoundTag();
        t.putString("a", "conso");
        t.put("l", out);
        Net.toPlayer(p, t);
    }
}
