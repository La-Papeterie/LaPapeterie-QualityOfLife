package fr.lapapeterie.vehicules.bord;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.BordPacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import mcinterface1201.WrapperPlayer;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.jsondefs.JSONPart.EngineType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ordinateur de bord, calculé par le serveur pour les véhicules qu'un joueur conduit. Le trajet est gardé dans des variables MTS
 * ({@link #VARS}) : elles sont sauvegardées avec le véhicule, et le suivent s'il est ramassé puis reposé.
 */
public final class Bord {
    /** Ne jamais changer ces noms : les trajets sauvegardés en dépendent. */
    private static final String[] VARS = {"bord_metres", "bord_secondes", "bord_mb", "bord_recent_m", "bord_recent_mb"};

    private static final class Suivi {
        final Trajet trajet = new Trajet();
        Vec3 pos;
    }

    private static final Map<UUID, Suivi> SUIVIS = new HashMap<>();
    private static int ticks;

    private Bord() {}

    public static void vide() {
        SUIVIS.clear();
    }

    private static boolean concerne(EntityVehicleF_Physics v) {
        return v.isValid && !v.definition.motorized.isAircraft && !MtsBridge.velo(v) && !v.engines.isEmpty();
    }

    public static void tick(MinecraftServer s) {
        ticks++;
        Map<EntityVehicleF_Physics, List<ServerPlayer>> aBord = new HashMap<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isPassenger() && WrapperPlayer.getWrapperFor(p).getEntityRiding() instanceof APart a && a.vehicleOn != null && concerne(a.vehicleOn))
                aBord.computeIfAbsent(a.vehicleOn, k -> new ArrayList<>()).add(p);
        }
        SUIVIS.keySet().retainAll(aBord.keySet().stream().map(MtsBridge::id).toList());
        for (var e : aBord.entrySet()) {
            try {
                suit(e.getKey(), e.getValue());
            } catch (RuntimeException x) {
                LaPapeterieVehicules.LOGGER.debug("Ordinateur de bord : véhicule ignoré", x);
            }
        }
    }

    private static void suit(EntityVehicleF_Physics v, List<ServerPlayer> joueurs) {
        Suivi u = SUIVIS.computeIfAbsent(MtsBridge.id(v), k -> lit(v));
        Trajet t = u.trajet;
        Vec3 ici = MtsBridge.position(v), avant = u.pos;
        u.pos = ici;
        boolean marche = false, electrique = false;
        double volume = 0;
        for (PartEngine m : v.engines) {
            marche |= m.running;
            electrique |= m.definition.engine.type == EngineType.ELECTRIC;
            volume += Math.max(0, m.fuelFlow);
        }
        double d = avant == null ? 0 : ici.distanceTo(avant);
        if (d > 20) d = 0; // téléporté
        if (MtsBridge.driver(v) != null && (marche || d > .02)) {
            t.avance(d, .05, marche ? volume : 0);
            ecrit(v, t);
        }
        if (ticks % 10 != 0) return;
        double litre = VehiclesConfig.MB_PER_LITRE.get();
        BordPacket p = new BordPacket(electrique, !marche || t.aLHeure(), marche ? (float) t.instantanee(litre) : 0, (float) t.moyenne(litre),
                (float) t.autonomie(MtsBridge.fuelLevel(v)), (float) t.metres, (int) t.secondes);
        for (ServerPlayer j : joueurs) ModNetwork.sendTo(j, p);
    }

    private static Suivi lit(EntityVehicleF_Physics v) {
        Suivi u = new Suivi();
        double[] d = new double[VARS.length];
        for (int i = 0; i < d.length; i++) d[i] = Math.max(0, v.getOrCreateVariable(VARS[i]).currentValue);
        u.trajet.metres = d[0];
        u.trajet.secondes = d[1];
        u.trajet.mb = d[2];
        u.trajet.recentM = d[3];
        u.trajet.recentMb = d[4];
        return u;
    }

    private static void ecrit(EntityVehicleF_Physics v, Trajet t) {
        double[] d = {t.metres, t.secondes, t.mb, t.recentM, t.recentMb};
        for (int i = 0; i < d.length; i++) v.getOrCreateVariable(VARS[i]).setTo(d[i], false);
    }

    /** Remise à zéro demandée par le conducteur (vérifié par {@code SpeedControl.handleAction}). */
    public static boolean zero(EntityVehicleF_Physics v) {
        Suivi u = SUIVIS.get(MtsBridge.id(v));
        if (u == null) return false;
        u.trajet.zero();
        ecrit(v, u.trajet);
        return true;
    }
}
