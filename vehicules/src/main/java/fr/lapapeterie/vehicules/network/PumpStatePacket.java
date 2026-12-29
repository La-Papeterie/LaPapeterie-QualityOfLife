package fr.lapapeterie.vehicules.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Serveur → client : état de la pompe (écran client) ou des prix (écran gérant / totem). */
public class PumpStatePacket {
    public enum Mode { CUSTOMER, CONFIG_PUMP, CONFIG_TOTEM }

    /** Compatibilité d'un carburant avec le véhicule devant la pompe. */
    public static final int OK = 0;
    public static final int INCOMPATIBLE = 1;
    public static final int OTHER_FUEL = 2;
    public static final int NO_ENGINE = 3;

    public record Product(String name, String unit, long price, int compat) {}

    public final BlockPos pos;
    public final Mode mode;
    public final String ownerName;
    public final String stationName;
    /** Les prix sont ceux du totem de la station. */
    public final boolean linked;
    public final List<Product> products;
    public final boolean hasVehicle;
    public final String vehicleName;
    public final String plate;
    public final double level;
    public final double capacity;
    public final String tankLabel;
    public final int mbPerUnit;
    public final long cash;
    public final boolean hasCard;
    public final long turnover;
    public final boolean sessionActive;
    public final boolean sessionMine;
    public final String message;
    public final boolean error;
    /** Totem : entreprises MineBusiness du gérant et entreprise choisie. */
    public List<String> bizIds = new ArrayList<>();
    public List<String> bizNames = new ArrayList<>();
    public String bizSelected = "";
    /** Conversion proposée au titulaire de la carte grise. */
    public static final int NO_CONVERSION = 0, TO_E85 = 1, TO_PETROL = 2;
    /** Carburant accepté par le véhicule, en toutes lettres. */
    public String accepted = "";
    public int conversion = NO_CONVERSION;
    public long conversionPrice;

    public PumpStatePacket(BlockPos pos, Mode mode, String ownerName, String stationName, boolean linked,
                           List<Product> products, boolean hasVehicle, String vehicleName, String plate, double level,
                           double capacity, String tankLabel, int mbPerUnit, long cash, boolean hasCard, long turnover,
                           boolean sessionActive, boolean sessionMine, String message, boolean error) {
        this.pos = pos;
        this.mode = mode;
        this.ownerName = ownerName;
        this.stationName = stationName;
        this.linked = linked;
        this.products = products;
        this.hasVehicle = hasVehicle;
        this.vehicleName = vehicleName;
        this.plate = plate;
        this.level = level;
        this.capacity = capacity;
        this.tankLabel = tankLabel;
        this.mbPerUnit = mbPerUnit;
        this.cash = cash;
        this.hasCard = hasCard;
        this.turnover = turnover;
        this.sessionActive = sessionActive;
        this.sessionMine = sessionMine;
        this.message = message;
        this.error = error;
    }

    /** Ferme l'écran de cette pompe : aucun carburant dans la liste. */
    public static PumpStatePacket ferme(BlockPos pos) {
        return new PumpStatePacket(pos, Mode.CUSTOMER, "", "", false, List.of(), false, "", "", 0, 0, "", 1, 0, false, 0, true, true, "", false);
    }

    public boolean estFerme() {
        return mode == Mode.CUSTOMER && products.isEmpty() && sessionMine && mbPerUnit == 1;
    }

    public PumpStatePacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos();
        mode = buf.readEnum(Mode.class);
        ownerName = buf.readUtf();
        stationName = buf.readUtf();
        linked = buf.readBoolean();
        int size = buf.readVarInt();
        products = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            products.add(new Product(buf.readUtf(), buf.readUtf(), buf.readLong(), buf.readVarInt()));
        }
        hasVehicle = buf.readBoolean();
        vehicleName = buf.readUtf();
        plate = buf.readUtf();
        level = buf.readDouble();
        capacity = buf.readDouble();
        tankLabel = buf.readUtf();
        mbPerUnit = buf.readVarInt();
        cash = buf.readLong();
        hasCard = buf.readBoolean();
        turnover = buf.readLong();
        sessionActive = buf.readBoolean();
        sessionMine = buf.readBoolean();
        message = buf.readUtf();
        error = buf.readBoolean();
        int nb = buf.readVarInt();
        for (int i = 0; i < nb; i++) {
            bizIds.add(buf.readUtf());
            bizNames.add(buf.readUtf());
        }
        bizSelected = buf.readUtf();
        accepted = buf.readUtf();
        conversion = buf.readVarInt();
        conversionPrice = buf.readLong();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(mode);
        buf.writeUtf(ownerName);
        buf.writeUtf(stationName);
        buf.writeBoolean(linked);
        buf.writeVarInt(products.size());
        for (Product product : products) {
            buf.writeUtf(product.name());
            buf.writeUtf(product.unit());
            buf.writeLong(product.price());
            buf.writeVarInt(product.compat());
        }
        buf.writeBoolean(hasVehicle);
        buf.writeUtf(vehicleName);
        buf.writeUtf(plate);
        buf.writeDouble(level);
        buf.writeDouble(capacity);
        buf.writeUtf(tankLabel);
        buf.writeVarInt(mbPerUnit);
        buf.writeLong(cash);
        buf.writeBoolean(hasCard);
        buf.writeLong(turnover);
        buf.writeBoolean(sessionActive);
        buf.writeBoolean(sessionMine);
        buf.writeUtf(message);
        buf.writeBoolean(error);
        buf.writeVarInt(bizIds.size());
        for (int i = 0; i < bizIds.size(); i++) {
            buf.writeUtf(bizIds.get(i));
            buf.writeUtf(bizNames.get(i));
        }
        buf.writeUtf(bizSelected);
        buf.writeUtf(accepted);
        buf.writeVarInt(conversion);
        buf.writeLong(conversionPrice);
    }

    public boolean isConfig() {
        return mode != Mode.CUSTOMER;
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.ClientPacketHandler.handlePump(this))).run();
    }
}
