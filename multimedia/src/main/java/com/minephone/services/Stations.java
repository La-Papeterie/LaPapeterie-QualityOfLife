package com.minephone.services;

import com.minephone.network.Net;
import fr.lapapeterie.vehicules.carburant.Carburant;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.station.StationPrices;
import fr.lapapeterie.vehicules.station.StationsGps;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Stations-service sur le GPS (un point par totem, avec ses prix), et la plus proche proposée au conducteur en réserve. */
public final class Stations {
    /** Véhicule en réserve → conducteur déjà prévenu. */
    private static final Map<UUID, UUID> PREVENUS = new HashMap<>();

    private Stations() {}

    static void vide() {
        PREVENUS.clear();
    }

    private static CompoundTag station(StationsGps.Station s) {
        CompoundTag t = new CompoundTag();
        t.putString("nom", s.nom());
        t.putString("dim", s.monde());
        t.putInt("x", s.pos().getX());
        t.putInt("y", s.pos().getY());
        t.putInt("z", s.pos().getZ());
        t.putInt("couleur", s.couleur());
        return t;
    }

    static ListTag liste(MinecraftServer s) {
        ListTag l = new ListTag();
        for (StationsGps.Station q : StationsGps.get(s).toutes()) {
            CompoundTag t = station(q);
            ListTag prix = new ListTag();
            for (StationPrices.Display d : q.tarifs().displayList()) {
                CompoundTag c = new CompoundTag();
                c.putString("n", d.name());
                c.putString("u", d.unit());
                c.putLong("c", d.price());
                prix.add(c);
            }
            t.put("prix", prix);
            l.add(t);
        }
        return l;
    }

    static void tick(MinecraftServer s) {
        if (s.getTickCount() % 200 == 109) StationsGps.get(s).verifie(s);
        if (s.getTickCount() % 20 != 9 || VehiclesConfig.RESERVE.get() == 0) return;
        Map<UUID, UUID> encore = new HashMap<>();
        for (ServerLevel l : s.getAllLevels()) for (EntityVehicleF_Physics v : MtsBridge.vehicles(l)) {
            UUID c = MtsBridge.driver(v), id = MtsBridge.id(v), dit = PREVENUS.get(id);
            double plein = MtsBridge.fuelCapacity(v) <= 0 ? 1 : MtsBridge.fuelLevel(v) / MtsBridge.fuelCapacity(v), seuil = VehiclesConfig.RESERVE.get() / 100.;
            if (plein >= seuil + (dit == null ? 0 : .05) || MtsBridge.velo(v) || v.definition.motorized.isAircraft) continue;
            if (c != null && !c.equals(dit)) {
                ServerPlayer p = s.getPlayerList().getPlayer(c);
                if (p != null) propose(p, v);
                dit = c;
            }
            if (dit != null) encore.put(id, dit);
        }
        PREVENUS.clear();
        PREVENUS.putAll(encore);
    }

    /** Station la plus proche qui vend ce que ce véhicule accepte ; de ses produits, le moins cher. Rien s'il n'y en a pas. */
    private static void propose(ServerPlayer p, EntityVehicleF_Physics v) {
        var regle = Carburant.de(v);
        String monde = p.level().dimension().location().toString();
        Vec3 ici = MtsBridge.position(v);
        StationsGps.Station la = null;
        double min = Double.MAX_VALUE;
        for (StationsGps.Station q : StationsGps.get(p.server).toutes()) {
            double d = Math.hypot(q.pos().getX() + .5 - ici.x, q.pos().getZ() + .5 - ici.z);
            if (q.monde().equals(monde) && d < min) {
                min = d;
                la = q;
            }
        }
        if (la == null) return;
        VehiclesConfig.FuelProduct mieux = null;
        StationPrices tarifs = la.tarifs();
        for (VehiclesConfig.FuelProduct f : VehiclesConfig.fuelProducts())
            if (Carburant.convient(regle, f) && (mieux == null || tarifs.get(f) < tarifs.get(mieux))) mieux = f;
        if (mieux == null) return;
        CompoundTag t = station(la);
        t.putString("a", "auto_reserve");
        t.putString("produit", mieux.name());
        t.putString("unite", mieux.unit());
        t.putLong("cents", tarifs.get(mieux));
        t.putInt("plein", (int) Math.round(100 * MtsBridge.fuelLevel(v) / MtsBridge.fuelCapacity(v)));
        Net.toPlayer(p, t);
    }
}
