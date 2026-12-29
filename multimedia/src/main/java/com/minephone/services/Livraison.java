package com.minephone.services;

import com.minephone.api.Economy;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerRoads;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.livraison.Places;
import fr.lapapeterie.vehicules.livraison.Transfert;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** « Faire livrer » de l'appli Voiture : tout est revérifié à l'arrivée, et rien n'est débité avant. */
public final class Livraison {
    /** @param fin tick d'arrivée */
    private record Demande(String plaque, int fin) {}

    private static final Map<UUID, Demande> DEMANDES = new HashMap<>();
    /** Garde le véhicule chargé le temps de le prendre ; expire tout seul. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("lapapeterie_livraison", Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final int AVANCE = 100, PATIENCE = 400;

    private Livraison() {}

    static void vide() {
        DEMANDES.clear();
    }

    static long prix() {
        return Math.round(VehiclesConfig.LIVRAISON_PRICE.get() * 100);
    }

    /** Secondes avant l'arrivée de ce véhicule, 0 s'il n'est pas attendu. */
    static int attente(MinecraftServer s, UUID joueur, String plaque) {
        Demande d = DEMANDES.get(joueur);
        return d == null || !d.plaque.equals(plaque) ? 0 : Math.max(1, (d.fin - s.getTickCount() + 19) / 20);
    }

    /** @param r carte grise de ce joueur */
    static void demande(ServerPlayer p, RegistrationData.Registration r) {
        MinecraftServer s = p.server;
        String non = DEMANDES.containsKey(p.getUUID()) ? "une livraison est déjà en route" : r.monde.isEmpty() ? "position inconnue, passe une fois à côté du véhicule" : refus(p, r);
        EntityVehicleF_Physics v = non == null ? MtsBridge.find(p.serverLevel(), r.vehicle) : null;
        if (v != null) {
            non = Transfert.refus(v);
            if (non == null && MtsBridge.position(v).distanceTo(p.position()) < 15) non = "le véhicule est juste à côté";
        }
        if (non == null && Economy.balance(s, p.getUUID()) < prix()) non = "solde insuffisant, il faut " + ServerEco.money(prix());
        if (non == null && place(p, v == null ? new Places.Gabarit(2.5, 1, 1.6, .6) : Transfert.gabarit(v)) == null) non = "aucune place libre au bord d'une route près de toi";
        if (non != null) {
            Services.dit(p, "auto", "Livraison impossible : " + non);
            return;
        }
        int delai = VehiclesConfig.LIVRAISON_DELAY.get();
        DEMANDES.put(p.getUUID(), new Demande(r.plate, s.getTickCount() + delai * 20));
        Services.dit(p, "auto", r.plate + " arrive dans " + delai + " s. " + ServerEco.money(prix()) + " seront débités à l'arrivée");
    }

    private static String refus(ServerPlayer p, RegistrationData.Registration r) {
        if (!p.isAlive() || p.isSpectator()) return "tu n'es pas là pour le recevoir";
        return r.monde.equals(p.level().dimension().location().toString()) ? null : "le véhicule est dans un autre monde";
    }

    static void tick(MinecraftServer s) {
        if (DEMANDES.isEmpty() || s.getTickCount() % 10 != 3) return;
        for (Iterator<Map.Entry<UUID, Demande>> i = DEMANDES.entrySet().iterator(); i.hasNext(); ) {
            var e = i.next();
            Demande d = e.getValue();
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            int reste = d.fin - s.getTickCount();
            if (p == null) { // parti : rien n'a été débité
                i.remove();
                continue;
            }
            if (reste > AVANCE) continue;
            var r = RegistrationData.get(s).byPlate(d.plaque);
            String non = r == null || !r.owner.equals(p.getUUID()) ? "ce véhicule n'est plus à toi" : refus(p, r);
            if (non == null) {
                ServerLevel l = p.serverLevel();
                ChunkPos c = new ChunkPos(BlockPos.containing(r.x, r.y, r.z));
                l.getChunkSource().addRegionTicket(TICKET, c, 4, c);
                EntityVehicleF_Physics v = MtsBridge.find(l, r.vehicle);
                if (reste > 0) continue;
                if (v == null || v.ticksExisted < 20) { // MTS finit de le charger : pièces, puis radio
                    if (reste > -PATIENCE) continue;
                    non = "le véhicule est introuvable";
                } else non = livre(p, r, v);
            }
            i.remove();
            if (non != null) Services.dit(p, "auto", "Livraison annulée : " + non + ". Rien n'est débité");
            ServerAuto.envoie(p);
        }
    }

    /** @return pourquoi rien n'a été fait, ou null */
    private static String livre(ServerPlayer p, RegistrationData.Registration r, EntityVehicleF_Physics v) {
        String non = Transfert.refus(v);
        if (non != null) return non;
        Places.Gabarit g = Transfert.gabarit(v);
        Places.Place o = place(p, g);
        if (o == null) return "aucune place libre au bord d'une route près de toi";
        long prix = prix();
        if (prix > 0 && !Economy.withdraw(p.server, p.getUUID(), prix, "Livraison - " + r.plate)) return "solde insuffisant";
        try {
            Transfert.deplace(p.serverLevel(), v, o, g);
        } catch (RuntimeException e) {
            LaPapeterieVehicules.LOGGER.error("Livraison de {} impossible", r.plate, e);
            if (prix > 0) Economy.deposit(p.server, p.getUUID(), prix, "Livraison annulée - " + r.plate);
            return "le livreur a eu un problème";
        }
        r.x = o.x();
        r.y = o.y();
        r.z = o.z();
        RegistrationData.get(p.server).setDirty();
        Services.dit(p, "auto", r.plate + " est livré à " + Math.round(Math.hypot(o.x() - p.getX(), o.z() - p.getZ())) + " m de toi");
        return null;
    }

    /** Au bord de la rue la plus proche ; sans rue enregistrée, sur la route ou le chemin le plus proche. */
    private static Places.Place place(ServerPlayer p, Places.Gabarit g) {
        ServerLevel l = p.serverLevel();
        int rayon = VehiclesConfig.LIVRAISON_RADIUS.get();
        var rues = ServerRoads.voies(PhoneData.get(p.server), l.dimension().location().toString());
        Places.Place o = Transfert.libre(l, Places.rues(rues, p.getX(), p.getY(), p.getZ(), g, rayon), g, 4);
        if (o != null) return o;
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        return Transfert.libre(l, Places.blocs((x, z) -> {
            if (!l.isPositionEntityTicking(b.set(x, p.getBlockY(), z))) return false;
            double y = Transfert.sol(l, x + .5, p.getY(), z + .5, 8, 8);
            if (Double.isNaN(y)) return false;
            String id = BuiltInRegistries.BLOCK.getKey(l.getBlockState(b.setY((int) Math.ceil(y) - 1)).getBlock()).toString();
            return Places.chaussee(id) || id.equals("minecraft:dirt_path");
        }, p.getX(), p.getY(), p.getZ(), g, Math.min(rayon, 40)), g, 8);
    }
}
