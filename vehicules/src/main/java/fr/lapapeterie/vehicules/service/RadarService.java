package fr.lapapeterie.vehicules.service;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.fines.Fine;
import fr.lapapeterie.vehicules.fines.FineData;
import fr.lapapeterie.vehicules.fines.FineService;
import fr.lapapeterie.vehicules.fines.PhotoStore;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.FlashPacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Excès de vitesse : calcul de l'amende (barème inspiré du barème français), émission de l'avis
 * de contravention et demande de la photo. Rien n'est prélevé directement.
 */
public final class RadarService {
    private RadarService() {}

    /**
     * Vitesse retenue après la marge technique :
     * 5 km/h jusqu'à 100 km/h, 5 % au-delà.
     */
    public static int retainedSpeed(double measured) {
        double margin = measured <= 100 ? 5 : measured * 0.05;
        return (int) Math.floor(measured - margin);
    }

    /** Montants normal et majoré (centimes) selon l'excès retenu. */
    public static long[] amountsFor(int excess, int limit) {
        if (excess >= 50) {
            long base = MoneyFormat.toCents(VehiclesConfig.FINE_LARGE.get());
            return new long[]{base, Math.round(base * VehiclesConfig.FINE_MAJORATION_MULTIPLIER.get())};
        }
        long medium = MoneyFormat.toCents(VehiclesConfig.FINE_MAJORED_MEDIUM.get());
        if (excess >= 20) {
            return new long[]{MoneyFormat.toCents(VehiclesConfig.FINE_MEDIUM.get()), medium};
        }
        if (limit > 50) {
            return new long[]{MoneyFormat.toCents(VehiclesConfig.FINE_SMALL_HIGH_LIMIT.get()),
                    MoneyFormat.toCents(VehiclesConfig.FINE_MAJORED_SMALL.get())};
        }
        return new long[]{MoneyFormat.toCents(VehiclesConfig.FINE_SMALL_LOW_LIMIT.get()), medium};
    }

    public static void flash(ServerLevel level, BlockPos radarPos, Vec3 front, EntityVehicleF_Physics vehicle,
                             int measured, int retained, int limit) {
        RegistrationData.Registration registration = RegistrationData.get(level.getServer()).byVehicle(MtsBridge.id(vehicle));
        UUID driver = MtsBridge.driver(vehicle);
        ServerPlayer driverPlayer = driver == null ? null : level.getServer().getPlayerList().getPlayer(driver);
        String driverName = driverPlayer != null ? fr.lapapeterie.economie.util.RpNames.of(driverPlayer) : "";

        long[] amounts = amountsFor(retained - limit, limit);
        long base = amounts[0];
        long majored = amounts[1];
        if (registration == null) {
            base += MoneyFormat.toCents(VehiclesConfig.FINE_UNREGISTERED.get());
            majored += MoneyFormat.toCents(VehiclesConfig.FINE_MAJORED_MEDIUM.get());
        }

        FineData data = FineData.get(level.getServer());
        Fine fine = new Fine(data.nextId(), System.currentTimeMillis(),
                registration == null ? "" : registration.plate, MtsBridge.id(vehicle), MtsBridge.modelName(vehicle),
                measured, retained, limit, radarPos, driver, driverName, base, majored);
        data.add(fine);

        // Effets : flash lumineux et déclic.
        level.sendParticles(ParticleTypes.FLASH, radarPos.getX() + 0.5, radarPos.getY() + 1.2, radarPos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, radarPos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 1.6F);

        String plate = registration != null ? registration.plate : "SANS PLAQUE";
        requestPhoto(level, radarPos, front, vehicle, fine, driverPlayer, plate);

        if (registration != null) {
            FineService.address(level.getServer(), fine, registration.owner, registration.ownerName);
        } else {
            FineService.notifyPolice(level.getServer(), "Véhicule non immatriculé flashé",
                    "Avis n° " + fine.id + " : " + fine.model + " à " + retained + " km/h. Identifiez le conducteur sur la photo.");
        }
        LaPapeterieVehicules.LOGGER.info("[Radar {}] Avis n° {} : {} à {} km/h (retenu {} / limite {}), {} — conducteur : {}",
                radarPos.toShortString(), fine.id, plate, measured, retained, limit, MoneyFormat.format(base),
                driverName.isEmpty() ? "inconnu" : driverName);

        if (driverPlayer != null) {
            ModNetwork.sendTo(driverPlayer, new FlashPacket());
            fr.lapapeterie.vehicules.util.Chat.fine(driverPlayer, Component.literal("📸 Flashé ! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    .append(Component.literal(retained + " km/h retenus pour " + limit + " km/h autorisés. ")
                            .withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("Un avis de contravention sera adressé au titulaire de la carte grise.")
                            .withStyle(ChatFormatting.GOLD)));
        }
    }

    /** Choisit le joueur dont le client prendra la photo (le conducteur, sinon le joueur le plus proche). */
    private static void requestPhoto(ServerLevel level, BlockPos radarPos, Vec3 front, EntityVehicleF_Physics vehicle,
                                     Fine fine, @Nullable ServerPlayer driver, String plate) {
        Vec3 radarCenter = Vec3.atCenterOf(radarPos);
        ServerPlayer photographer = null;
        if (driver != null && driver.level() == level && driver.position().distanceToSqr(radarCenter) < 160 * 160) {
            photographer = driver;
        } else {
            double best = 96 * 96;
            for (ServerPlayer player : level.players()) {
                double distance = player.position().distanceToSqr(radarCenter);
                if (distance < best) {
                    best = distance;
                    photographer = player;
                }
            }
        }
        if (photographer == null) {
            return;
        }
        Vec3 eye = new Vec3(radarPos.getX() + 0.5 + front.x * 0.6, radarPos.getY() + 0.75,
                radarPos.getZ() + 0.5 + front.z * 0.6);
        Vec3 target = MtsBridge.position(vehicle).add(0, 0.8, 0);
        PhotoStore.expect(fine.id, photographer.getUUID());
        ModNetwork.sendTo(photographer, new FinePackets.TakePhoto(fine.id, eye, target, MtsBridge.id(vehicle),
                "RADAR AUTOMATIQUE  " + FineService.formatDate(fine.time) + "  Avis n° " + fine.id,
                fine.measured + " km/h (retenu " + fine.retained + ")  Limite " + fine.limit + "  " + plate));
    }
}
