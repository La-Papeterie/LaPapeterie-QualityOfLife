package com.minephone.services;

import com.minephone.api.Economy;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerUrgences;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Taxi et VTC : l'appel passe par ServerUrgences (« taxi ») ; ici, le compteur : proposé par le chauffeur, accepté par le client, payé à l'arrivée. */
public final class ServerTaxi {
    private ServerTaxi() {}

    private static final class Course {
        UUID chauffeur, client;
        boolean ok;
        double metres;
        Vec3 la;
    }

    private static final List<Course> COURSES = new ArrayList<>();

    public static void vide() {
        COURSES.clear();
    }

    private static Course de(UUID u) {
        for (Course c : COURSES) if (c.chauffeur.equals(u) || c.client.equals(u)) return c;
        return null;
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        Course c = de(p.getUUID());
        switch (t.getString("a")) {
            case "taxi_propose" -> {
                ServerPlayer o = t.hasUUID("id") ? p.server.getPlayerList().getPlayer(t.getUUID("id")) : null;
                if (c != null || o == null || o == p || !ServerUrgences.services(p).contains("taxi") || o.level() != p.level() || o.distanceToSqr(p) > 64) return;
                if (de(o.getUUID()) != null) {
                    Services.dit(p, "taxi", Names.of(o) + " a déjà une course");
                    return;
                }
                c = new Course();
                c.chauffeur = p.getUUID();
                c.client = o.getUUID();
                COURSES.add(c);
                Services.dit(o, "taxi", Names.of(p) + " te propose une course : 3 € + 1 € les 100 m. Accepte dans l'appli Taxi");
            }
            case "taxi_ok" -> {
                if (c != null && c.client.equals(p.getUUID())) {
                    c.ok = true;
                    c.la = null;
                    Services.dit(p.server, c.chauffeur, "taxi", "Course acceptée : le compteur tourne");
                }
            }
            case "taxi_fin" -> {
                if (c != null) fin(p.server, c);
                return;
            }
            default -> {}
        }
        envoie(p.server, c, p);
    }

    private static void fin(MinecraftServer s, Course c) {
        COURSES.remove(c);
        ServerPlayer client = s.getPlayerList().getPlayer(c.client), chauffeur = s.getPlayerList().getPlayer(c.chauffeur);
        if (c.ok) {
            // un client à sec paie ce qu'il a : le chauffeur le voit et peut porter plainte
            long prix = Tarifs.taxi(c.metres), paye = Math.min(prix, Math.max(0, Economy.balance(s, c.client)));
            if (paye > 0 && Economy.withdraw(s, c.client, paye, "Course de taxi")) Services.paie(s, c.chauffeur, paye, "taxi", "Course de taxi");
            else paye = 0;
            Services.dit(client, "taxi", "Course terminée : " + ServerEco.money(paye));
            Services.dit(chauffeur, "taxi", paye < prix ? "Le client n'a pu payer que " + ServerEco.money(paye) + " sur " + ServerEco.money(prix) : "Course payée : " + ServerEco.money(paye));
        } else {
            Services.dit(client, "taxi", "Course annulée");
            Services.dit(chauffeur, "taxi", "Course annulée");
        }
        for (ServerPlayer p : new ServerPlayer[]{client, chauffeur}) if (p != null) envoie(s, null, p);
    }

    public static void tick(MinecraftServer s) {
        if (COURSES.isEmpty() || s.getTickCount() % 20 != 3) return;
        for (Course c : List.copyOf(COURSES)) {
            ServerPlayer client = s.getPlayerList().getPlayer(c.client), chauffeur = s.getPlayerList().getPlayer(c.chauffeur);
            if (client == null || chauffeur == null) {
                fin(s, c);
                continue;
            }
            if (!c.ok) continue;
            Vec3 ici = chauffeur.position();
            if (client.level() == chauffeur.level() && client.distanceToSqr(chauffeur) < 144) {
                double d = c.la == null ? 0 : ici.distanceTo(c.la);
                if (d > .5 && d < 100) c.metres += d; // au-delà, c'est une téléportation
                c.la = ici;
            } else c.la = null;
            Component m = Component.literal("Taxi · " + Math.round(c.metres) + " m · " + ServerEco.money(Tarifs.taxi(c.metres)));
            client.displayClientMessage(m, true);
            chauffeur.displayClientMessage(m, true);
            envoie(s, c, client);
        }
    }

    private static void envoie(MinecraftServer s, Course c, ServerPlayer seul) {
        for (UUID u : c == null ? List.of(seul.getUUID()) : List.of(c.chauffeur, c.client)) {
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (p == null) continue;
            CompoundTag t = new CompoundTag();
            t.putString("a", "taxi");
            if (c != null) {
                boolean ch = c.chauffeur.equals(u);
                t.putBoolean("chauffeur", ch);
                t.putBoolean("ok", c.ok);
                t.putString("nom", ServerEco.name(s, ch ? c.client : c.chauffeur));
                t.putLong("prix", Tarifs.taxi(c.metres));
                t.putInt("metres", (int) c.metres);
            }
            Net.toPlayer(p, t);
        }
    }
}
