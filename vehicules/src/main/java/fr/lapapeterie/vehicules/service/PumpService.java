package fr.lapapeterie.vehicules.service;

import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.money.CashHelper;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.carburant.Carburant;
import fr.lapapeterie.vehicules.carburant.Regle;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.mts.Trappe;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.PumpActionPacket;
import fr.lapapeterie.vehicules.network.PumpStatePacket;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import fr.lapapeterie.vehicules.station.StationPrices;
import fr.lapapeterie.vehicules.station.StationRegistry;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Station-service : plein progressif payé à la fin (montant réellement servi),
 * vidange, prix de station partagés par le totem.
 */
public final class PumpService {
    private static final double MAX_PLAYER_DISTANCE_SQ = 10 * 10;

    /** Noms lisibles des fluides d'Immersive Vehicles qui ne sont pas vendus en station. */
    private static final Map<String, String> FLUID_NAMES = Map.of(
            "lava", "Lave",
            "gasoline", "Essence",
            "diesel", "Gazole",
            "ethanol", "Éthanol",
            "biodiesel", "Biodiesel",
            "electricity", "Électricité",
            "water", "Eau",
            "oil", "Huile");

    private PumpService() {}

    // ------------------------------------------------------------------ Outils

    @Nullable
    private static EntityVehicleF_Physics nearestVehicle(PompeBlockEntity pump) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        List<EntityVehicleF_Physics> vehicles = MtsBridge.vehiclesNear(level, Vec3.atCenterOf(pump.getBlockPos()),
                VehiclesConfig.PUMP_RANGE.get());
        return vehicles.isEmpty() ? null : vehicles.get(0);
    }

    /** Nom affiché d'un fluide : le nom du carburant vendu (SP95, Gazole...), sinon un nom français. */
    public static String fluidLabel(String fluid) {
        if (fluid == null || fluid.isEmpty()) {
            return "vide";
        }
        for (VehiclesConfig.FuelProduct product : VehiclesConfig.fuelProducts()) {
            if (product.fluid().equals(fluid)) {
                return product.name();
            }
        }
        return FLUID_NAMES.getOrDefault(fluid, fluid);
    }

    /** Compatibilité d'un produit de la station : le fluide, et le SP98 des sportives. */
    private static MtsBridge.FuelCheck check(EntityVehicleF_Physics vehicle, VehiclesConfig.FuelProduct product) {
        MtsBridge.FuelCheck fluid = MtsBridge.checkFuel(vehicle, product.fluid());
        return fluid == MtsBridge.FuelCheck.NO_ENGINE || Carburant.convient(Carburant.de(vehicle), product) ? fluid : MtsBridge.FuelCheck.INCOMPATIBLE;
    }

    /** Contenu du réservoir ; l'essence d'une sportive s'appelle SP98. */
    private static String tankLabel(EntityVehicleF_Physics vehicle) {
        String fluid = MtsBridge.fuelFluid(vehicle);
        if (fluid.equals("gasoline") && Carburant.de(vehicle).sp98()) {
            for (VehiclesConfig.FuelProduct p : VehiclesConfig.fuelProducts()) if (p.fluid().equals(fluid) && Regle.estSp98(p.name())) return p.name();
        }
        return fluidLabel(fluid);
    }

    private static long costOf(double mb, int mbPerUnit, long unitPrice) {
        return Math.round(mb / mbPerUnit * unitPrice);
    }

    private static String units(double value, String unit) {
        return String.format(Locale.FRANCE, "%.2f %s", value, unit);
    }

    // ----------------------------------------------------------------- Écrans

    public static void open(ServerPlayer player, PompeBlockEntity pump, String message, boolean error) {
        sendPump(player, pump, PumpStatePacket.Mode.CUSTOMER, message, error);
    }

    public static void openConfig(ServerPlayer player, PompeBlockEntity pump) {
        PriceBoardBlockEntity totem = pump.totem();
        if (totem != null) {
            openTotemConfig(player, totem);
        } else {
            sendPump(player, pump, PumpStatePacket.Mode.CONFIG_PUMP, "", false);
        }
    }

    public static void openTotemConfig(ServerPlayer player, PriceBoardBlockEntity totem) {
        List<PumpStatePacket.Product> products = new ArrayList<>();
        for (StationPrices.Display d : totem.prices().displayList()) {
            products.add(new PumpStatePacket.Product(d.name(), d.unit(), d.price(), PumpStatePacket.OK));
        }
        ModNetwork.sendTo(player, withBusinesses(player, totem, new PumpStatePacket(totem.getBlockPos(), PumpStatePacket.Mode.CONFIG_TOTEM,
                totem.getOwnerName(), totem.getStationName(), true, products, false, "", "", 0, 0, "",
                VehiclesConfig.MB_PER_LITRE.get(), 0, false, turnoverAround(totem), false, false, "", false)));
    }

    /** Ajoute au paquet les entreprises MineBusiness du gérant et celle choisie pour la station. */
    private static PumpStatePacket withBusinesses(ServerPlayer player, PriceBoardBlockEntity totem, PumpStatePacket packet) {
        for (fr.lapapeterie.vehicules.util.BusinessBridge.Business b : fr.lapapeterie.vehicules.util.BusinessBridge.of(player.server, player.getUUID())) {
            packet.bizIds.add(b.id());
            packet.bizNames.add(b.name());
        }
        packet.bizSelected = totem.getBusiness();
        return packet;
    }

    private static long turnoverAround(PriceBoardBlockEntity totem) {
        long total = 0;
        if (totem.getLevel() != null) {
            for (PompeBlockEntity pump : StationRegistry.linkedPumps(totem.getLevel(), totem.getBlockPos())) {
                total += pump.getTurnover();
            }
        }
        return total;
    }

    private static void sendPump(ServerPlayer player, PompeBlockEntity pump, PumpStatePacket.Mode mode, String message, boolean error) {
        EntityVehicleF_Physics vehicle = mode == PumpStatePacket.Mode.CUSTOMER ? nearestVehicle(pump) : null;
        List<PumpStatePacket.Product> products = new ArrayList<>();
        for (VehiclesConfig.FuelProduct product : VehiclesConfig.fuelProducts()) {
            int compat = PumpStatePacket.OK;
            if (vehicle != null) {
                compat = switch (check(vehicle, product)) {
                    case OK -> PumpStatePacket.OK;
                    case INCOMPATIBLE -> PumpStatePacket.INCOMPATIBLE;
                    case OTHER_FUEL_IN_TANK -> PumpStatePacket.OTHER_FUEL;
                    case NO_ENGINE -> PumpStatePacket.NO_ENGINE;
                };
            }
            products.add(new PumpStatePacket.Product(product.name(), product.unit(), pump.getPrice(product), compat));
        }
        String vehicleName = "";
        String plate = "";
        double level = 0;
        double capacity = 0;
        String tankLabel = "";
        if (vehicle != null) {
            vehicleName = MtsBridge.modelName(vehicle);
            RegistrationData.Registration registration = RegistrationData.get(player.server).byVehicle(MtsBridge.id(vehicle));
            plate = registration != null ? registration.plate : "";
            level = MtsBridge.fuelLevel(vehicle);
            capacity = MtsBridge.fuelCapacity(vehicle);
            tankLabel = tankLabel(vehicle);
        }
        PriceBoardBlockEntity totem = pump.totem();
        PompeBlockEntity.Session session = pump.getSession();
        PumpStatePacket packet = new PumpStatePacket(
                pump.getBlockPos(), mode, pump.getOwnerName(), totem != null ? totem.getStationName() : "",
                totem != null, products, vehicle != null, vehicleName, plate, level, capacity, tankLabel,
                VehiclesConfig.MB_PER_LITRE.get(), CashHelper.countCash(player), EconomyAPI.hasValidCard(player),
                mode == PumpStatePacket.Mode.CONFIG_PUMP ? pump.getTurnover() : 0,
                session != null, session != null && session.player.equals(player.getUUID()), message, error);
        if (vehicle != null) {
            Regle regle = Carburant.de(vehicle);
            packet.accepted = regle.nom();
            RegistrationData.Registration registration = RegistrationData.get(player.server).byVehicle(MtsBridge.id(vehicle));
            if (regle.famille() == Regle.Famille.ESSENCE && registration != null && registration.owner.equals(player.getUUID())) {
                packet.conversion = regle.e85() ? PumpStatePacket.TO_PETROL : PumpStatePacket.TO_E85;
                packet.conversionPrice = conversionPrice(!regle.e85());
            }
        }
        ModNetwork.sendTo(player, packet);
    }

    private static long conversionPrice(boolean e85) {
        return MoneyFormat.toCents((e85 ? VehiclesConfig.E85_PRICE : VehiclesConfig.E85_BACK_PRICE).get());
    }

    /** Rafraîchit les afficheurs des pompes reliées à un totem (prix changés, totem posé ou retiré). */
    public static void refreshStation(Level level, BlockPos totem) {
        for (PompeBlockEntity pump : StationRegistry.linkedPumps(level, totem)) {
            pump.refreshDisplay();
        }
    }

    // ---------------------------------------------------------------- Actions

    public static void handle(ServerPlayer player, PumpActionPacket packet) {
        if (player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > MAX_PLAYER_DISTANCE_SQ) {
            return;
        }
        BlockEntity be = player.level().getBlockEntity(packet.pos);
        if (packet.action == PumpActionPacket.Action.SAVE_PRICES) {
            savePrices(player, be, packet);
            return;
        }
        if (!(be instanceof PompeBlockEntity pump)) {
            return;
        }
        switch (packet.action) {
            case BUY -> start(player, pump, packet);
            case STOP -> {
                PompeBlockEntity.Session session = pump.getSession();
                if (session != null && (session.player.equals(player.getUUID()) || pump.canManage(player))) {
                    finishSession(pump, session, "Distribution arrêtée.");
                }
                open(player, pump, "", false);
            }
            case DRAIN -> drain(player, pump);
            case CONVERT -> convert(player, pump, packet);
            default -> {
            }
        }
    }

    private static void savePrices(ServerPlayer player, @Nullable BlockEntity be, PumpActionPacket packet) {
        List<VehiclesConfig.FuelProduct> products = VehiclesConfig.fuelProducts();
        if (be instanceof PriceBoardBlockEntity totem && totem.canEditPrices(player)) {
            apply(totem.prices(), products, packet.prices);
            totem.setStationName(packet.text);
            if (packet.business.isEmpty() || fr.lapapeterie.vehicules.util.BusinessBridge.of(player.server, player.getUUID()).stream().anyMatch(b -> b.id().equals(packet.business))) {
                totem.setBusiness(packet.business);
            }
            totem.refreshDisplay();
            refreshStation(player.level(), totem.getBlockPos());
            fr.lapapeterie.vehicules.station.StationNetworks.get(player.server).publish(totem);
            ModNetwork.sendTo(player, withBusinesses(player, totem, new PumpStatePacket(totem.getBlockPos(), PumpStatePacket.Mode.CONFIG_TOTEM,
                    totem.getOwnerName(), totem.getStationName(), true, configProducts(totem.prices()), false, "", "",
                    0, 0, "", VehiclesConfig.MB_PER_LITRE.get(), 0, false, turnoverAround(totem), false, false,
                    "Prix enregistrés : totem et pompes de la station mis à jour.", false)));
        } else if (be instanceof PompeBlockEntity pump && pump.canManage(player)) {
            PriceBoardBlockEntity totem = pump.totem();
            if (totem != null) {
                if (!totem.canEditPrices(player)) {
                    sendPump(player, pump, PumpStatePacket.Mode.CONFIG_PUMP, "Seul le gérant qui a relié cette station peut changer ses prix.", true);
                    return;
                }
                apply(totem.prices(), products, packet.prices);
                totem.refreshDisplay();
                refreshStation(player.level(), totem.getBlockPos());
                fr.lapapeterie.vehicules.station.StationNetworks.get(player.server).publish(totem);
            } else {
                apply(pump.ownPrices(), products, packet.prices);
                pump.refreshDisplay();
            }
            sendPump(player, pump, PumpStatePacket.Mode.CONFIG_PUMP, "Prix enregistrés.", false);
        }
    }

    private static List<PumpStatePacket.Product> configProducts(StationPrices prices) {
        List<PumpStatePacket.Product> list = new ArrayList<>();
        for (StationPrices.Display d : prices.displayList()) {
            list.add(new PumpStatePacket.Product(d.name(), d.unit(), d.price(), PumpStatePacket.OK));
        }
        return list;
    }

    private static void apply(StationPrices prices, List<VehiclesConfig.FuelProduct> products, long[] values) {
        for (int i = 0; i < Math.min(products.size(), values.length); i++) {
            if (values[i] >= 0) {
                prices.set(products.get(i).name(), values[i]);
            }
        }
    }

    private static void drain(ServerPlayer player, PompeBlockEntity pump) {
        if (pump.getSession() != null) {
            open(player, pump, "Attendez la fin de la distribution.", true);
            return;
        }
        EntityVehicleF_Physics vehicle = nearestVehicle(pump);
        if (vehicle == null) {
            open(player, pump, "Aucun véhicule à proximité de la pompe.", true);
            return;
        }
        RegistrationData.Registration registration = RegistrationData.get(player.server).byVehicle(MtsBridge.id(vehicle));
        if (registration != null && !registration.owner.equals(player.getUUID())) {
            open(player, pump, "Vidange réservée au titulaire de la carte grise.", true);
            return;
        }
        String unit = MtsBridge.fuelFluid(vehicle).equals("electricity") ? "kWh" : "L";
        String label = tankLabel(vehicle);
        double drained = MtsBridge.drainAll(vehicle);
        player.level().playSound(null, pump.getBlockPos(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 0.8F);
        open(player, pump, drained > 0
                ? "Réservoir vidangé : " + units(drained / VehiclesConfig.MB_PER_LITRE.get(), unit) + " de " + label + " retirés."
                : "Le réservoir est déjà vide.", false);
    }

    /** Conversion d'un moteur essence à l'E85, ou retour : payée par carte, réservoir vidé, titulaire de la carte grise seulement. */
    private static void convert(ServerPlayer player, PompeBlockEntity pump, PumpActionPacket packet) {
        if (pump.getSession() != null) {
            open(player, pump, "Attendez la fin de la distribution.", true);
            return;
        }
        EntityVehicleF_Physics vehicle = nearestVehicle(pump);
        if (vehicle == null) {
            open(player, pump, "Aucun véhicule à proximité de la pompe.", true);
            return;
        }
        RegistrationData.Registration registration = RegistrationData.get(player.server).byVehicle(MtsBridge.id(vehicle));
        if (registration == null || !registration.owner.equals(player.getUUID())) {
            open(player, pump, "Conversion réservée au titulaire de la carte grise.", true);
            return;
        }
        if (!registration.plate.equals(packet.text)) {
            open(player, pump, "Ce n'est plus le même véhicule : rien n'a été payé.", true);
            return;
        }
        Regle regle = Carburant.de(vehicle);
        boolean e85 = packet.productIndex == 1;
        if (regle.famille() != Regle.Famille.ESSENCE || regle.e85() == e85) {
            open(player, pump, regle.famille() != Regle.Famille.ESSENCE ? "Seul un moteur essence peut être converti." : "C'est déjà fait.", true);
            return;
        }
        long price = conversionPrice(e85);
        String label = (e85 ? "Conversion E85 - " : "Retour à l'essence - ") + registration.plate;
        if (price > 0) {
            EconomyAPI.PaymentResult result = EconomyAPI.payByCard(player, price, label, packet.pin);
            if (result != EconomyAPI.PaymentResult.OK) {
                open(player, pump, EconomyAPI.describe(result, player), true);
                return;
            }
        }
        Carburant.convertit(vehicle, e85);
        MtsBridge.drainAll(vehicle);
        player.level().playSound(null, pump.getBlockPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        LaPapeterieVehicules.LOGGER.info("[Station {}] {} par {} pour {}", pump.getBlockPos().toShortString(), label, player.getScoreboardName(), MoneyFormat.format(price));
        open(player, pump, (e85 ? "Moteur converti à l'E85" : "Moteur revenu à l'essence") + ", réservoir vidé.", false);
    }

    private static void start(ServerPlayer player, PompeBlockEntity pump, PumpActionPacket packet) {
        if (pump.getSession() != null) {
            open(player, pump, "Pompe occupée : une distribution est en cours.", true);
            return;
        }
        List<VehiclesConfig.FuelProduct> products = VehiclesConfig.fuelProducts();
        if (packet.productIndex < 0 || packet.productIndex >= products.size()) {
            open(player, pump, "Choisissez un carburant.", true);
            return;
        }
        VehiclesConfig.FuelProduct product = products.get(packet.productIndex);
        EntityVehicleF_Physics vehicle = nearestVehicle(pump);
        if (vehicle == null) {
            open(player, pump, "Aucun véhicule à proximité de la pompe.", true);
            return;
        }
        switch (check(vehicle, product)) {
            case NO_ENGINE -> {
                open(player, pump, "Ce véhicule n'a pas de moteur.", true);
                return;
            }
            case INCOMPATIBLE -> {
                open(player, pump, "Ce véhicule n'accepte pas ce carburant.", true);
                return;
            }
            case OTHER_FUEL_IN_TANK -> {
                open(player, pump, "Le réservoir contient du " + tankLabel(vehicle)
                        + " : vidangez-le d'abord.", true);
                return;
            }
            default -> {
            }
        }

        int mbPerUnit = VehiclesConfig.MB_PER_LITRE.get();
        double space = MtsBridge.fuelCapacity(vehicle) - MtsBridge.fuelLevel(vehicle);
        double requested = packet.quantity <= 0 ? space : packet.quantity * mbPerUnit;
        double target = MtsBridge.simulateFill(vehicle, product.fluid(), Math.min(requested, space));
        if (target < 1) {
            open(player, pump, "Le réservoir est déjà plein.", true);
            return;
        }
        long unitPrice = pump.getPrice(product);
        long estimate = costOf(target, mbPerUnit, unitPrice);

        PompeBlockEntity.Session session = new PompeBlockEntity.Session();
        session.byCard = packet.payByCard;
        if (estimate > 0) {
            if (packet.payByCard) {
                // Comme à une vraie pompe : la carte et le code sont vérifiés avant de servir,
                // le montant réellement servi est débité à la fin.
                EconomyAPI.CardInfo card = EconomyAPI.findCard(player);
                if (card == null) {
                    open(player, pump, EconomyAPI.describe(EconomyAPI.PaymentResult.NO_CARD, player), true);
                    return;
                }
                EconomyAPI.PaymentResult pin = EconomyAPI.checkPin(card, packet.pin);
                if (pin != EconomyAPI.PaymentResult.OK) {
                    open(player, pump, EconomyAPI.describe(pin, player), true);
                    return;
                }
                if (EconomyAPI.getBalance(card.owner()) < estimate) {
                    open(player, pump, "Paiement refusé : solde insuffisant pour " + units(target / mbPerUnit, product.unit())
                            + " (" + MoneyFormat.format(estimate) + "). Demandez moins.", true);
                    return;
                }
                session.cardOwner = card.owner();
            } else {
                if (!CashHelper.takeCash(player, estimate)) {
                    open(player, pump, "Pas assez de liquide : " + MoneyFormat.format(estimate) + " à régler d'avance.", true);
                    return;
                }
                session.prepaidCash = estimate;
            }
        }
        session.player = player.getUUID();
        session.playerName = fr.lapapeterie.economie.util.RpNames.of(player);
        session.vehicle = MtsBridge.id(vehicle);
        session.product = product.name();
        session.fluid = product.fluid();
        session.unit = product.unit();
        session.unitPrice = unitPrice;
        session.targetMb = target;
        session.mbPerUnit = mbPerUnit;
        pump.startSession(session);
        player.level().playSound(null, pump.getBlockPos(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.2F);
        ModNetwork.sendTo(player, PumpStatePacket.ferme(pump.getBlockPos())); // les mains libres : il porte le pistolet
    }

    // --------------------------------------------------------------- Distribution

    public static void tickSession(PompeBlockEntity pump, PompeBlockEntity.Session session) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return;
        }
        EntityVehicleF_Physics vehicle = MtsBridge.find(level, session.vehicle);
        if (vehicle == null || MtsBridge.position(vehicle).distanceTo(Vec3.atCenterOf(pump.getBlockPos()))
                > VehiclesConfig.PUMP_RANGE.get() + 2) {
            finishSession(pump, session, "Véhicule trop loin : distribution arrêtée.");
            return;
        }
        if (!Carburant.de(vehicle).accepte(session.fluid)) { // converti depuis une autre pompe pendant le plein
            finishSession(pump, session, "Ce véhicule n'accepte plus ce carburant.");
            return;
        }
        if (!branche(level, pump, session, vehicle)) {
            return;
        }
        double step = VehiclesConfig.FUEL_FLOW.get() * session.mbPerUnit / 20.0;
        double remaining = session.targetMb - session.dispensedMb;
        double wanted = Math.min(step, remaining);
        double filled = MtsBridge.fill(vehicle, session.fluid, wanted);
        session.dispensedMb += filled;
        pump.updateDispense(session.dispensedMb / session.mbPerUnit, costOf(session.dispensedMb, session.mbPerUnit, session.unitPrice));
        if (level.getGameTime() % 30 == 0) {
            level.playSound(null, pump.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.25F, 1.4F);
        }
        if (remaining - filled <= 0.01) {
            finishSession(pump, session, "Distribution terminée.");
        } else if (filled < wanted * 0.5) {
            finishSession(pump, session, "Réservoir plein.");
        }
    }

    /** Mène le pistolet jusqu'au véhicule. Vrai quand il est branché : le carburant peut couler. */
    private static boolean branche(ServerLevel level, PompeBlockEntity pump, PompeBlockEntity.Session session, EntityVehicleF_Physics vehicle) {
        Vec3 trappe = Trappe.de(vehicle, Vec3.atCenterOf(pump.getBlockPos()), 1).pos();
        session.attente++;
        if (pump.getEtape() == PompeBlockEntity.BRANCHE) {
            if (session.trappe != null && session.trappe.distanceToSqr(trappe) > 1) {
                finishSession(pump, session, "Le véhicule a bougé : pistolet débranché.");
                return false;
            }
            return session.attente > 10;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(session.player);
        if (player == null || !player.isAlive() || player.level() != level
                || player.distanceToSqr(Vec3.atCenterOf(pump.getBlockPos())) > Math.pow(VehiclesConfig.PUMP_RANGE.get() + 6, 2)
                || session.attente > VehiclesConfig.PUMP_WAIT.get() * 20) {
            finishSession(pump, session, "Pistolet reposé sans servir.");
            return false;
        }
        if (session.attente > 14 && pres(player, trappe)) {
            if (session.byCard && session.cardOwner != null
                    && EconomyAPI.getBalance(session.cardOwner) < costOf(session.targetMb, session.mbPerUnit, session.unitPrice)) {
                finishSession(pump, session, "Paiement refusé : solde insuffisant."); // dépensé en portant le pistolet
                return false;
            }
            session.attente = 0;
            session.trappe = trappe;
            pump.setEtape(PompeBlockEntity.BRANCHE);
            player.swing(InteractionHand.MAIN_HAND, true);
            level.playSound(null, BlockPos.containing(trappe), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.5F);
        } else if (session.attente % 20 == 15) {
            player.displayClientMessage(Component.literal("Approchez le pistolet de l'arrière du véhicule"), true);
        }
        return false;
    }

    /** À portée de main, sans compter la hauteur : la trappe d'un camion est haute. */
    private static boolean pres(ServerPlayer player, Vec3 p) {
        return Math.hypot(player.getX() - p.x, player.getZ() - p.z) < 2.6 && Math.abs(player.getY() - p.y) < 4;
    }

    /** Arrêt du serveur : tout est réglé tant que les joueurs sont là, avant leur sauvegarde. */
    public static void ferme(net.minecraft.server.MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (PompeBlockEntity pump : StationRegistry.pumps(level)) {
                if (pump.getSession() != null) {
                    finishSession(pump, pump.getSession(), "Le serveur s'arrête : distribution terminée.");
                }
            }
        }
    }

    /** Après le plein, le client rapporte le pistolet. Vrai quand il est à raccrocher ; il revient tout seul si personne ne le rapporte. */
    public static boolean rapporte(PompeBlockEntity pump, int ticks) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        ServerPlayer player = pump.getClient() == null ? null : level.getServer().getPlayerList().getPlayer(pump.getClient());
        Vec3 pos = Vec3.atCenterOf(pump.getBlockPos());
        boolean pose = player == null || player.level() != level || ticks > 160 || player.distanceToSqr(pos) > 256 || ticks > 14 && pres(player, pos);
        if (pose) {
            level.playSound(null, pump.getBlockPos(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.1F);
            if (player != null && ticks <= 160 && player.level() == level) {
                player.swing(InteractionHand.MAIN_HAND, true);
            }
        }
        return pose;
    }

    /** Termine la distribution : paiement du montant servi, monnaie rendue, crédit du gérant, ticket. */
    public static void finishSession(PompeBlockEntity pump, PompeBlockEntity.Session session, String reason) {
        if (pump.getSession() != session) {
            return;
        }
        long cost = costOf(session.dispensedMb, session.mbPerUnit, session.unitPrice);
        double served = session.dispensedMb / session.mbPerUnit;
        String label = "Carburant " + session.product + " " + units(served, session.unit);
        Level level = pump.getLevel();
        ServerPlayer player = level == null || level.getServer() == null ? null
                : level.getServer().getPlayerList().getPlayer(session.player);

        if (session.byCard) {
            if (cost > 0 && session.cardOwner != null) {
                String fullLabel = session.cardOwner.equals(session.player) ? label : label + " (par " + session.playerName + ")";
                if (!EconomyAPI.withdraw(session.cardOwner, cost, fullLabel)) {
                    EconomyAPI.forceWithdraw(session.cardOwner, cost, fullLabel);
                }
            }
        } else {
            long change = session.prepaidCash - cost;
            if (change > 0) {
                if (player != null && player.isAlive()) { // mort : son inventaire est déjà perdu
                    CashHelper.giveCash(player, change, false);
                } else if (level != null) {
                    dropCash(level, pump.getBlockPos(), change);
                }
            }
        }
        if (cost > 0) {
            // Station reliée à une entreprise MineBusiness : la vente va sur son compte (onglet « Ventes »).
            PriceBoardBlockEntity totem = pump.totem();
            boolean sold = totem != null && level != null && level.getServer() != null
                    && fr.lapapeterie.vehicules.util.BusinessBridge.recordSale(level.getServer(), totem.getBusiness(),
                    "station:" + totem.getStationName(), cost, "Carburant " + session.product + " " + units(served, session.unit));
            if (!sold && pump.getOwner() != null) {
                EconomyAPI.deposit(pump.getOwner(), cost, "Vente " + session.product + " à " + session.playerName);
            }
        }
        pump.addTurnover(cost);
        pump.updateDispense(served, cost);
        pump.endSession();
        if (level != null) {
            level.playSound(null, pump.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.7F, 1.4F);
        }
        LaPapeterieVehicules.LOGGER.info("[Station {}] {} : {} de {} pour {}", pump.getBlockPos().toShortString(),
                session.playerName, units(served, session.unit), session.product, MoneyFormat.format(cost));
        if (player != null) {
            fr.lapapeterie.vehicules.util.Chat.send(player, Component.literal("⛽ " + reason + " ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(units(served, session.unit) + " de " + session.product + " à "
                            + MoneyFormat.format(session.unitPrice) + "/" + session.unit + " = ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(MoneyFormat.format(cost)).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(session.byCard ? " (carte)" : " (espèces, monnaie rendue)").withStyle(ChatFormatting.GRAY)));
        }
    }

    private static void dropCash(Level level, BlockPos pos, long cents) {
        // Joueur déconnecté pendant le plein : la monnaie tombe au pied de la pompe.
        List<ItemStack> stacks = new ArrayList<>();
        long remaining = cents;
        for (fr.lapapeterie.economie.money.Denomination d : fr.lapapeterie.economie.money.Denomination.descending()) {
            long count = remaining / d.cents();
            remaining -= count * d.cents();
            while (count > 0) {
                int size = (int) Math.min(64, count);
                stacks.add(new ItemStack(fr.lapapeterie.economie.registry.ModItems.money(d), size));
                count -= size;
            }
        }
        for (ItemStack stack : stacks) {
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack));
        }
    }
}
