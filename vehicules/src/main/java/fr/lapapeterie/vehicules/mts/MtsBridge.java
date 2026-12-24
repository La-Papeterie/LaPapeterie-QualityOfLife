package fr.lapapeterie.vehicules.mts;

import mcinterface1201.WrapperPlayer;
import mcinterface1201.WrapperWorld;
import minecrafttransportsimulator.entities.components.AEntityD_Definable;
import minecrafttransportsimulator.entities.instances.AEntityVehicleE_Powered.FuelTankResult;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityFluidTank;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.jsondefs.JSONText;
import minecrafttransportsimulator.mcinterface.AWrapperWorld;
import minecrafttransportsimulator.mcinterface.IWrapperEntity;
import minecrafttransportsimulator.mcinterface.IWrapperPlayer;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packets.instances.PacketEntityTextChange;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Point d'accès unique à Immersive Vehicles (MTS).
 * <p>
 * Toutes les références aux classes de MTS sont regroupées ici : si l'API de MTS
 * change, c'est le seul fichier à adapter.
 */
public final class MtsBridge {
    private MtsBridge() {}

    /** Mots-clés reconnus dans le nom des champs texte des véhicules pour y écrire la plaque. */
    private static final String[] PLATE_KEYWORDS = {"plate", "plaque", "licen", "immat", "registration"};

    /** Résultat d'une vérification de compatibilité carburant. */
    public enum FuelCheck {
        OK,
        NO_ENGINE,
        INCOMPATIBLE,
        OTHER_FUEL_IN_TANK
    }

    // -------------------------------------------------------------- Recherche

    /** Tous les véhicules MTS chargés dans ce monde. */
    public static List<EntityVehicleF_Physics> vehicles(ServerLevel level) {
        return vehiclesClient(level);
    }

    /** Pareil, pour n'importe quel monde (y compris côté client). */
    public static List<EntityVehicleF_Physics> vehiclesClient(net.minecraft.world.level.Level level) {
        AWrapperWorld world = WrapperWorld.getWrapperFor(level);
        List<EntityVehicleF_Physics> result = new ArrayList<>();
        for (EntityVehicleF_Physics vehicle : world.getEntitiesOfType(EntityVehicleF_Physics.class)) {
            if (vehicle.isValid) {
                result.add(vehicle);
            }
        }
        return result;
    }

    /** Véhicules à moins de {@code radius} blocs, du plus proche au plus éloigné. */
    public static List<EntityVehicleF_Physics> vehiclesNear(ServerLevel level, Vec3 center, double radius) {
        double radiusSq = radius * radius;
        List<EntityVehicleF_Physics> result = new ArrayList<>();
        for (EntityVehicleF_Physics vehicle : vehicles(level)) {
            if (position(vehicle).distanceToSqr(center) <= radiusSq) {
                result.add(vehicle);
            }
        }
        result.sort(Comparator.comparingDouble(v -> position(v).distanceToSqr(center)));
        return result;
    }

    /** Position actuelle d'un véhicule dans n'importe quel monde (y compris côté client), ou null. */
    @Nullable
    public static Vec3 positionOf(net.minecraft.world.level.Level level, UUID vehicleId) {
        AWrapperWorld world = WrapperWorld.getWrapperFor(level);
        for (EntityVehicleF_Physics vehicle : world.getEntitiesOfType(EntityVehicleF_Physics.class)) {
            if (vehicle.uniqueUUID.equals(vehicleId)) {
                return position(vehicle);
            }
        }
        return null;
    }

    @Nullable
    public static EntityVehicleF_Physics find(ServerLevel level, UUID vehicleId) {
        for (EntityVehicleF_Physics vehicle : vehicles(level)) {
            if (vehicle.uniqueUUID.equals(vehicleId)) {
                return vehicle;
            }
        }
        return null;
    }

    // -------------------------------------------------------------- Passagers

    /** Place passager libre la plus proche, dans un véhicule qui n'est pas verrouillé, ou null. */
    @Nullable
    public static PartSeat place(ServerLevel level, Vec3 pres, double rayon) {
        PartSeat r = null;
        double min = rayon * rayon;
        for (EntityVehicleF_Physics v : vehiclesNear(level, pres, rayon + 10)) {
            if (v.lockedVar.isActive) continue;
            for (APart part : v.allParts) {
                if (!(part instanceof PartSeat s) || s.rider != null || s.placementDefinition.isController || !s.isActiveVar.isActive) continue;
                double d = pres.distanceToSqr(s.position.x, s.position.y, s.position.z);
                if (d > min) continue;
                min = d;
                r = s;
            }
        }
        return r;
    }

    /** Vrai si ce joueur est à une place de conduite. */
    public static boolean conduit(ServerPlayer joueur) {
        return joueur.isPassenger() && WrapperPlayer.getWrapperFor(joueur).getEntityRiding() instanceof PartSeat s && s.placementDefinition.isController;
    }

    /** Fait descendre un joueur, d'un véhicule ou d'un siège. Prévenir MTS tout de suite : un tick plus tard, il le ferait aussi descendre de sa nouvelle place. */
    public static void descend(ServerPlayer joueur) {
        var place = WrapperPlayer.getWrapperFor(joueur).getEntityRiding();
        if (place != null && place.rider != null) place.removeRider();
        joueur.stopRiding();
    }

    /** Assoit un joueur (un blessé, par exemple) à la place passager la plus proche. */
    public static boolean installe(ServerPlayer joueur, Vec3 pres, double rayon) {
        PartSeat s = place(joueur.serverLevel(), pres, rayon);
        if (s == null) return false;
        descend(joueur);
        return s.setRider(WrapperPlayer.getWrapperFor(joueur), true);
    }

    // ------------------------------------------------------------- Propriétés

    public static UUID id(EntityVehicleF_Physics vehicle) {
        return vehicle.uniqueUUID;
    }

    public static Vec3 position(EntityVehicleF_Physics vehicle) {
        return new Vec3(vehicle.position.x, vehicle.position.y, vehicle.position.z);
    }

    /** Vitesse affichée au compteur, en km/h. */
    public static double speedKmh(EntityVehicleF_Physics vehicle) {
        return Math.abs(vehicle.indicatedSpeed) * 3.6;
    }

    /** Nom lisible du modèle (ex : « Renault Clio IV »). */
    public static String modelName(EntityVehicleF_Physics vehicle) {
        if (vehicle.subDefinition != null && vehicle.subDefinition.name != null && !vehicle.subDefinition.name.isEmpty()) {
            return vehicle.subDefinition.name;
        }
        if (vehicle.definition.general != null && vehicle.definition.general.name != null) {
            return vehicle.definition.general.name;
        }
        return vehicle.definition.systemName;
    }

    /** Un vélo se conduit sans permis. */
    public static boolean velo(EntityVehicleF_Physics vehicle) {
        return "lapapeterie_engins".equals(vehicle.definition.packID) && vehicle.definition.systemName.startsWith("velo_");
    }

    /** UUID du joueur au volant, ou null. */
    @Nullable
    public static UUID driver(EntityVehicleF_Physics vehicle) {
        IWrapperEntity controller = vehicle.getController();
        return controller instanceof IWrapperPlayer ? controller.getID() : null;
    }

    // -------------------------------------------------------------- Carburant

    public static double fuelLevel(EntityVehicleF_Physics vehicle) {
        return vehicle.fuelTank.getFluidLevel();
    }

    public static double fuelCapacity(EntityVehicleF_Physics vehicle) {
        return vehicle.fuelTank.getMaxLevel();
    }

    public static String fuelFluid(EntityVehicleF_Physics vehicle) {
        return vehicle.fuelTank.getFluid();
    }

    public static FuelCheck checkFuel(EntityVehicleF_Physics vehicle, String fluid) {
        FuelTankResult result = vehicle.checkFuelTankCompatibility(fluid);
        return switch (result) {
            case VALID -> FuelCheck.OK;
            case NOENGINE -> FuelCheck.NO_ENGINE;
            case MISMATCH -> FuelCheck.OTHER_FUEL_IN_TANK;
            default -> FuelCheck.INCOMPATIBLE;
        };
    }

    /** Quantité (mB) qui peut réellement être ajoutée, sans rien modifier. */
    public static double simulateFill(EntityVehicleF_Physics vehicle, String fluid, double amount) {
        return vehicle.fuelTank.fill(fluid, EntityFluidTank.WILDCARD_FLUID_MOD, amount, false);
    }

    /**
     * Pose la pièce de plaque (ex. « gvp.eu_plate ») dans chaque emplacement libre qui l'accepte,
     * sur le véhicule et sur ses pièces (pare-chocs...). Renvoie le nombre de plaques posées.
     */
    public static int installPlates(EntityVehicleF_Physics vehicle, String plateItemId) {
        int dot = plateItemId.indexOf('.');
        if (dot <= 0) {
            return 0;
        }
        Object found = minecrafttransportsimulator.packloading.PackParser.getItem(plateItemId.substring(0, dot), plateItemId.substring(dot + 1));
        if (!(found instanceof minecrafttransportsimulator.items.components.AItemPart plateItem)) {
            return 0;
        }
        int count = 0;
        List<minecrafttransportsimulator.entities.components.AEntityF_Multipart<?>> holders = new ArrayList<>();
        holders.add(vehicle);
        holders.addAll(vehicle.allParts);
        for (minecrafttransportsimulator.entities.components.AEntityF_Multipart<?> holder : holders) {
            if (holder.definition.parts == null) {
                continue;
            }
            for (int slot = 0; slot < holder.definition.parts.size(); slot++) {
                if (slot < holder.partsInSlots.size() && holder.partsInSlots.get(slot) == null
                        && plateItem.isPartValidForPackDef(holder.definition.parts.get(slot), holder.subDefinition, true)) {
                    if (holder.addPartFromStack(plateItem.getNewStack(null), null, slot, false, false) != null) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /** Vide entièrement le réservoir (vidange). Renvoie la quantité retirée (mB). */
    public static double drainAll(EntityVehicleF_Physics vehicle) {
        return vehicle.fuelTank.drain("", EntityFluidTank.WILDCARD_FLUID_MOD, vehicle.fuelTank.getFluidLevel(), true);
    }

    /** Remplit le réservoir (synchronisé automatiquement avec les clients par MTS). */
    public static double fill(EntityVehicleF_Physics vehicle, String fluid, double amount) {
        return vehicle.fuelTank.fill(fluid, EntityFluidTank.WILDCARD_FLUID_MOD, amount, true);
    }

    // ----------------------------------------------------------------- Plaque

    /**
     * Écrit la plaque d'immatriculation sur tous les champs texte « plaque » du véhicule
     * et de ses pièces (beaucoup de packs ont des plaques en tant que pièces).
     * @return le nombre de champs modifiés.
     */
    public static int applyPlate(EntityVehicleF_Physics vehicle, String plate) {
        int count = applyPlateTo(vehicle, plate);
        for (APart part : new ArrayList<>(vehicle.allParts)) {
            count += applyPlateTo(part, plate);
        }
        return count;
    }

    private static int applyPlateTo(AEntityD_Definable<?> entity, String plate) {
        Set<String> fields = new LinkedHashSet<>();
        for (JSONText text : entity.text.keySet()) {
            if (text.fieldName != null) {
                fields.add(text.fieldName);
            }
        }
        int count = 0;
        for (String field : fields) {
            String lower = field.toLowerCase(Locale.ROOT);
            String value;
            if (lower.contains("country") || lower.contains("pays")) {
                value = "F";
            } else if (lower.equals("code") || isPlateField(field)) {
                value = plate;
            } else {
                continue;
            }
            entity.updateText(field, value);
            InterfaceManager.packetInterface.sendToAllClients(new PacketEntityTextChange(entity, field, value));
            count++;
        }
        return count;
    }

    private static boolean isPlateField(String fieldName) {
        String lower = fieldName.toLowerCase(Locale.ROOT);
        for (String keyword : PLATE_KEYWORDS) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
