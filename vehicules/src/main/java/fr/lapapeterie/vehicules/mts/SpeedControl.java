package fr.lapapeterie.vehicules.mts;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.SpeedStatePacket;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import fr.lapapeterie.vehicules.fabric.TickEvent;
import fr.lapapeterie.vehicules.fabric.ServerStoppedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Régulateur et limiteur de vitesse des véhicules MTS (voitures uniquement).
 * <ul>
 *   <li><b>Régulateur</b> : s'appuie sur le régulateur interne de MTS (variable « autopilot » des voitures),
 *       avec une consigne réglable. Coupé par le frein.</li>
 *   <li><b>Limiteur</b> : le conducteur garde l'accélérateur, mais les gaz sont réduits dès que la vitesse
 *       dépasse la limite, puis rendus en dessous.</li>
 * </ul>
 */
public final class SpeedControl {
    public static final int OFF = 0, CRUISE = 1, LIMIT = 2;
    public static final int MIN_KMH = 10, MAX_KMH = 250, STEP = 5;

    /** Actions envoyées par le client. */
    public static final int ACT_TOGGLE_CRUISE = 0, ACT_TOGGLE_LIMIT = 1, ACT_ADJUST = 2, ACT_TRIP_ZERO = 3;

    private static final class State {
        int mode = OFF;
        int kmh = 50;
        double requested = -1;
        double applied = -1;
        int lastSentMode = -1;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static int ticks;

    private SpeedControl() {}

    /** Paquet client : le joueur doit conduire une voiture MTS. */
    public static void handleAction(ServerPlayer player, int action, int value) {
        EntityVehicleF_Physics vehicle = drivenBy(player);
        if (vehicle == null) {
            player.displayClientMessage(Component.literal("Il faut être au volant d'un véhicule.").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (action == ACT_TRIP_ZERO) { // ordinateur de bord : rien à voir avec la consigne
            if (fr.lapapeterie.vehicules.bord.Bord.zero(vehicle)) player.displayClientMessage(Component.literal("Trajet remis à zéro."), true);
            return;
        }
        if (vehicle.definition.motorized.isAircraft) {
            player.displayClientMessage(Component.literal("Régulateur et limiteur réservés aux véhicules terrestres.").withStyle(ChatFormatting.RED), true);
            return;
        }
        State st = STATES.computeIfAbsent(vehicle.uniqueUUID, id -> new State());
        int current = (int) Math.round(MtsBridge.speedKmh(vehicle) / STEP) * STEP;
        switch (action) {
            case ACT_TOGGLE_CRUISE -> {
                if (st.mode == CRUISE) {
                    setMode(vehicle, st, OFF);
                } else {
                    // Consigne = vitesse actuelle (si on roule), sinon la dernière consigne.
                    if (current >= 30) st.kmh = clamp(current);
                    setMode(vehicle, st, CRUISE);
                }
            }
            case ACT_TOGGLE_LIMIT -> {
                if (st.mode == LIMIT) {
                    setMode(vehicle, st, OFF);
                } else {
                    if (current >= 30 && st.mode == CRUISE) st.kmh = clamp(current);
                    setMode(vehicle, st, LIMIT);
                }
            }
            case ACT_ADJUST -> {
                st.kmh = clamp(st.kmh + Integer.signum(value) * STEP);
                if (st.mode == CRUISE) {
                    vehicle.autopilotValueVar.setTo(st.kmh / 3.6, true);
                }
            }
            default -> {}
        }
        send(player, vehicle, st);
    }

    private static int clamp(int kmh) {
        return Math.max(MIN_KMH, Math.min(MAX_KMH, kmh));
    }

    private static void setMode(EntityVehicleF_Physics vehicle, State st, int mode) {
        if (st.mode == CRUISE && mode != CRUISE) {
            vehicle.autopilotValueVar.setTo(0, true);
        }
        if (st.mode == LIMIT && mode != LIMIT && st.requested >= 0) {
            // Rend au conducteur les gaz qu'il demandait.
            vehicle.throttleVar.setTo(st.requested, true);
        }
        st.mode = mode;
        st.requested = -1;
        st.applied = -1;
        if (mode == CRUISE) {
            vehicle.autopilotValueVar.setTo(st.kmh / 3.6, true);
        }
    }

    private static EntityVehicleF_Physics drivenBy(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return null;
        for (EntityVehicleF_Physics vehicle : MtsBridge.vehiclesNear(level, player.position(), 12)) {
            if (player.getUUID().equals(MtsBridge.driver(vehicle))) {
                return vehicle;
            }
        }
        return null;
    }

    private static void send(ServerPlayer player, EntityVehicleF_Physics vehicle, State st) {
        st.lastSentMode = st.mode;
        ModNetwork.sendTo(player, new SpeedStatePacket(st.mode, st.kmh, (float) MtsBridge.speedKmh(vehicle)));
    }
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || STATES.isEmpty()) {
            return;
        }
        MinecraftServer server = fr.lapapeterie.vehicules.LaPapeterieVehicules.server();
        if (server == null) {
            return;
        }
        ticks++;
        Set<UUID> seen = new HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            try {
                for (EntityVehicleF_Physics vehicle : MtsBridge.vehicles(level)) {
                    State st = STATES.get(vehicle.uniqueUUID);
                    if (st == null) continue;
                    seen.add(vehicle.uniqueUUID);
                    tickVehicle(server, vehicle, st);
                }
            } catch (RuntimeException e) {
                LaPapeterieVehicules.LOGGER.debug("Régulateur : erreur dans {}", level.dimension().location(), e);
            }
        }
        // Véhicules déchargés ou détruits : on garde l'état de ceux qui roulent encore.
        if (ticks % 200 == 0) {
            STATES.keySet().retainAll(seen);
        }
    }

    private static void tickVehicle(MinecraftServer server, EntityVehicleF_Physics vehicle, State st) {
        UUID driverId = MtsBridge.driver(vehicle);
        ServerPlayer driver = driverId == null ? null : server.getPlayerList().getPlayer(driverId);
        double speed = MtsBridge.speedKmh(vehicle);

        if (st.mode == CRUISE) {
            // Frein, frein à main ou conducteur parti : le régulateur se coupe (comme une vraie voiture).
            boolean brake = vehicle.brakeVar.currentValue > 0 || vehicle.parkingBrakeVar.isActive;
            if (brake || driver == null || !vehicle.autopilotValueVar.isActive) {
                setMode(vehicle, st, OFF);
                if (driver != null) {
                    driver.displayClientMessage(Component.literal("Régulateur désactivé").withStyle(ChatFormatting.GOLD), true);
                }
            }
        } else if (st.mode == LIMIT) {
            double max = EntityVehicleF_Physics.MAX_THROTTLE;
            double cur = vehicle.throttleVar.currentValue;
            if (st.applied < 0 || Math.abs(cur - st.applied) > 1e-4) {
                // Le conducteur a changé les gaz depuis notre dernier réglage.
                st.requested = cur;
                st.applied = cur;
            }
            double next = st.applied;
            if (speed > st.kmh + 0.5) {
                next = Math.max(0, st.applied - max / 10);
            } else if (speed < st.kmh - 1.5) {
                next = Math.min(st.requested, st.applied + max / 20);
            }
            next = Math.min(next, st.requested);
            if (Math.abs(next - cur) > 1e-4) {
                vehicle.throttleVar.setTo(next, true);
            }
            st.applied = next;
        }

        // Affichage côté conducteur : 4 fois par seconde tant qu'un mode est actif, puis un dernier envoi à l'arrêt.
        if (driver != null && ticks % 5 == 0 && (st.mode != OFF || st.lastSentMode != OFF)) {
            send(driver, vehicle, st);
        }
    }
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }
}
