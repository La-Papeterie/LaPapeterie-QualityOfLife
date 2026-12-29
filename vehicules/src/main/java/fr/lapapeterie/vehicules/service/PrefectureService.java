package fr.lapapeterie.vehicules.service;

import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.block.PrefectureBlock;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.item.CarteGriseItem;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.mts.VehicleTracker;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.PrefectureActionPacket;
import fr.lapapeterie.vehicules.network.PrefectureStatePacket;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Logique serveur de la borne de préfecture (cartes grises). */
public final class PrefectureService {
    private static final double MAX_PLAYER_DISTANCE_SQ = 8 * 8;
    private static final int MAX_ENTRIES = 6;

    private PrefectureService() {}

    private static boolean canRegister(ServerPlayer player, EntityVehicleF_Physics vehicle) {
        UUID lastDriver = VehicleTracker.lastDriver(MtsBridge.id(vehicle));
        return player.hasPermissions(2) || player.getUUID().equals(lastDriver);
    }

    private static List<EntityVehicleF_Physics> vehiclesAround(ServerPlayer player, BlockPos pos) {
        return MtsBridge.vehiclesNear((ServerLevel) player.level(), Vec3.atCenterOf(pos), VehiclesConfig.PREFECTURE_RANGE.get());
    }

    public static void open(ServerPlayer player, BlockPos pos, String message, boolean error) {
        RegistrationData data = RegistrationData.get(player.server);
        List<PrefectureStatePacket.Entry> entries = new ArrayList<>();
        for (EntityVehicleF_Physics vehicle : vehiclesAround(player, pos)) {
            if (entries.size() >= MAX_ENTRIES) {
                break;
            }
            RegistrationData.Registration registration = data.byVehicle(MtsBridge.id(vehicle));
            entries.add(new PrefectureStatePacket.Entry(
                    MtsBridge.id(vehicle),
                    MtsBridge.modelName(vehicle),
                    registration == null ? "" : registration.plate,
                    registration == null ? "" : registration.ownerName,
                    registration == null && canRegister(player, vehicle),
                    registration != null && (registration.owner.equals(player.getUUID()) || player.hasPermissions(2))));
        }
        ModNetwork.sendTo(player, new PrefectureStatePacket(pos, entries,
                MoneyFormat.toCents(VehiclesConfig.REGISTRATION_PRICE.get()),
                MoneyFormat.toCents(VehiclesConfig.DUPLICATE_PRICE.get()),
                MoneyFormat.toCents(VehiclesConfig.TRANSFER_PRICE.get()),
                EconomyAPI.hasValidCard(player), nearbyNames(player, pos), message, error, cles(player, data),
                MoneyFormat.toCents(VehiclesConfig.CLE_DOUBLE_PRICE.get()),
                MoneyFormat.toCents(VehiclesConfig.CLE_PERDUE_PRICE.get()),
                VehiclesConfig.CLE_DOUBLES.get()));
    }

    private static List<PrefectureStatePacket.Cle> cles(ServerPlayer player, RegistrationData data) {
        return data.byOwner(player.getUUID()).stream().sorted(java.util.Comparator.comparingLong(r -> -r.date)).limit(100)
                .map(r -> new PrefectureStatePacket.Cle(r.vehicle, r.model, r.plate, r.cle > 0, r.doubles)).toList();
    }

    /** Clés : le titulaire seulement, sans que le véhicule soit là. */
    private static void cle(ServerPlayer player, PrefectureActionPacket packet) {
        BlockPos pos = packet.pos;
        RegistrationData data = RegistrationData.get(player.server);
        RegistrationData.Registration r = data.byVehicle(packet.vehicle);
        if (r == null || !r.owner.equals(player.getUUID())) {
            open(player, pos, "Vous n'êtes pas le titulaire de cette carte grise.", true);
            return;
        }
        String message;
        switch (packet.action) {
            case CLE -> {
                if (r.cle > 0) {
                    open(player, pos, "Votre clé a déjà été délivrée : demandez un double.", true);
                    return;
                }
                // la première ne change pas la serrure : une clé MTS déjà liée continue de marcher
                r.cle = 1;
                data.setDirty();
                message = "Clé de " + r.plate + " délivrée.";
            }
            case DOUBLE -> {
                if (r.cle == 0 || r.doubles >= VehiclesConfig.CLE_DOUBLES.get()) {
                    open(player, pos, r.cle == 0 ? "Demandez d'abord votre clé." : "Vous avez déjà tous vos doubles.", true);
                    return;
                }
                if (!pay(player, pos, packet.pin, MoneyFormat.toCents(VehiclesConfig.CLE_DOUBLE_PRICE.get()), "Double de clé " + r.plate)) {
                    return;
                }
                r.doubles++;
                data.setDirty();
                message = "Double de la clé de " + r.plate + " délivré : donnez-le à qui vous voulez.";
            }
            default -> {
                if (r.cle == 0) {
                    open(player, pos, "Aucune clé à annuler : demandez la vôtre.", true);
                    return;
                }
                if (!pay(player, pos, packet.pin, MoneyFormat.toCents(VehiclesConfig.CLE_PERDUE_PRICE.get()), "Nouvelle serrure " + r.plate)) {
                    return;
                }
                data.nouvelleCle(r);
                message = "Toutes les anciennes clés de " + r.plate + " sont annulées. Voici la nouvelle.";
            }
        }
        give(player, fr.lapapeterie.vehicules.item.CleItem.cree(r));
        LaPapeterieVehicules.LOGGER.info("[Préfecture] {} : {} pour {}", fr.lapapeterie.economie.util.RpNames.of(player), packet.action, r.plate);
        open(player, pos, message, false);
    }

    private static List<String> nearbyNames(ServerPlayer viewer, BlockPos pos) {
        List<String> names = new ArrayList<>();
        for (ServerPlayer other : viewer.serverLevel().players()) {
            if (other != viewer && other.distanceToSqr(Vec3.atCenterOf(pos)) < 24 * 24) {
                names.add(fr.lapapeterie.economie.util.RpNames.of(other));
            }
        }
        return names;
    }

    public static void handle(ServerPlayer player, PrefectureActionPacket packet) {
        BlockPos pos = packet.pos;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > MAX_PLAYER_DISTANCE_SQ
                || !(player.level().getBlockState(pos).getBlock() instanceof PrefectureBlock)) {
            return;
        }
        if (packet.action.cle) {
            cle(player, packet);
            return;
        }
        EntityVehicleF_Physics vehicle = null;
        for (EntityVehicleF_Physics candidate : vehiclesAround(player, pos)) {
            if (MtsBridge.id(candidate).equals(packet.vehicle)) {
                vehicle = candidate;
                break;
            }
        }
        if (vehicle == null) {
            open(player, pos, "Véhicule introuvable : approchez-le de la borne.", true);
            return;
        }

        RegistrationData data = RegistrationData.get(player.server);
        RegistrationData.Registration registration = data.byVehicle(packet.vehicle);
        String name = fr.lapapeterie.economie.util.RpNames.of(player);

        switch (packet.action) {
            case REGISTER -> {
                if (registration != null) {
                    open(player, pos, "Ce véhicule est déjà immatriculé (" + registration.plate + ").", true);
                    return;
                }
                if (!canRegister(player, vehicle)) {
                    open(player, pos, "Vous devez avoir conduit ce véhicule pour l'immatriculer.", true);
                    return;
                }
                long price = MoneyFormat.toCents(VehiclesConfig.REGISTRATION_PRICE.get());
                if (!pay(player, pos, packet.pin, price, "Carte grise " + MtsBridge.modelName(vehicle))) {
                    return;
                }
                registration = data.register(packet.vehicle, MtsBridge.modelName(vehicle), player.getUUID(), name, player.getRandom());
                MtsBridge.installPlates(vehicle, VehiclesConfig.PLATE_ITEM.get());
                int fields = MtsBridge.applyPlate(vehicle, registration.plate);
                MtsBridge.drainAll(vehicle);
                give(player, CarteGriseItem.create(registration));
                registration.type = Cles.type(vehicle);
                registration.cle = 1;
                data.setDirty();
                give(player, fr.lapapeterie.vehicules.item.CleItem.cree(registration));
                LaPapeterieVehicules.LOGGER.info("[Préfecture] {} immatricule {} ({})", name, registration.plate, registration.model);
                open(player, pos, "Véhicule immatriculé " + registration.plate
                        + (fields > 0 ? " — plaque posée, voici sa clé." : ". Voici sa clé."), false);
            }
            case DUPLICATE -> {
                if (registration == null || !(registration.owner.equals(player.getUUID()) || player.hasPermissions(2))) {
                    open(player, pos, "Vous n'êtes pas le titulaire de cette carte grise.", true);
                    return;
                }
                if (!pay(player, pos, packet.pin, MoneyFormat.toCents(VehiclesConfig.DUPLICATE_PRICE.get()), "Duplicata carte grise " + registration.plate)) {
                    return;
                }
                MtsBridge.applyPlate(vehicle, registration.plate);
                give(player, CarteGriseItem.create(registration));
                open(player, pos, "Duplicata de la carte grise " + registration.plate + " délivré.", false);
            }
            case TRANSFER -> {
                if (registration == null || !(registration.owner.equals(player.getUUID()) || player.hasPermissions(2))) {
                    open(player, pos, "Vous n'êtes pas le titulaire de cette carte grise.", true);
                    return;
                }
                ServerPlayer buyer = fr.lapapeterie.economie.util.RpNames.find(player.server, packet.target);
                if (buyer == null) {
                    open(player, pos, "Acheteur introuvable : il doit être connecté (nom RP exact).", true);
                    return;
                }
                if (buyer.getUUID().equals(registration.owner)) {
                    open(player, pos, "Ce joueur est déjà le titulaire.", true);
                    return;
                }
                if (!pay(player, pos, packet.pin, MoneyFormat.toCents(VehiclesConfig.TRANSFER_PRICE.get()), "Cession " + registration.plate)) {
                    return;
                }
                String previous = registration.ownerName;
                data.transfer(registration, buyer.getUUID(), fr.lapapeterie.economie.util.RpNames.of(buyer));
                give(buyer, CarteGriseItem.create(registration));
                give(buyer, fr.lapapeterie.vehicules.item.CleItem.cree(registration));
                fr.lapapeterie.vehicules.util.Chat.send(buyer, Component.literal("Vous êtes désormais titulaire du véhicule " + registration.plate
                        + " (" + registration.model + "). Votre carte grise et sa nouvelle clé vous ont été remises.").withStyle(ChatFormatting.GREEN));
                LaPapeterieVehicules.LOGGER.info("[Préfecture] {} cède {} de {} à {}", name, registration.plate, previous,
                        fr.lapapeterie.economie.util.RpNames.of(buyer));
                open(player, pos, "Véhicule " + registration.plate + " cédé à " + fr.lapapeterie.economie.util.RpNames.of(buyer)
                        + ". Les anciennes cartes grises et clés ne sont plus valables.", false);
            }
            default -> {}
        }
    }

    private static boolean pay(ServerPlayer player, BlockPos pos, String pin, long cents, String label) {
        EconomyAPI.PaymentResult result = EconomyAPI.payByCard(player, cents, label, pin);
        if (result != EconomyAPI.PaymentResult.OK) {
            open(player, pos, EconomyAPI.describe(result, player)
                    + (result == EconomyAPI.PaymentResult.INSUFFICIENT_FUNDS ? " (" + MoneyFormat.format(cents) + " requis)" : ""), true);
            return false;
        }
        return true;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
