package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.service.PumpService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : faire le plein, l'arrêter, vidanger, ou régler les prix (gérant). */
public class PumpActionPacket {
    public enum Action { BUY, STOP, DRAIN, SAVE_PRICES, CONVERT }

    public final BlockPos pos;
    public final Action action;
    public final int productIndex;
    /** Quantité en litres (ou kWh) ; 0 ou moins = le plein. */
    public final double quantity;
    public final boolean payByCard;
    public final long[] prices;
    public final String pin;
    /** Nom de la station (réglage du totem). */
    public final String text;
    /** Entreprise choisie pour le totem (identifiant MineBusiness, vide = aucune). */
    public String business = "";

    public PumpActionPacket(BlockPos pos, Action action, int productIndex, double quantity, boolean payByCard,
                            long[] prices, String pin, String text) {
        this.pos = pos;
        this.action = action;
        this.productIndex = productIndex;
        this.quantity = quantity;
        this.payByCard = payByCard;
        this.prices = prices;
        this.pin = pin;
        this.text = text;
    }

    public static PumpActionPacket buy(BlockPos pos, int productIndex, double quantity, boolean payByCard, String pin) {
        return new PumpActionPacket(pos, Action.BUY, productIndex, quantity, payByCard, new long[0], pin, "");
    }

    public static PumpActionPacket simple(BlockPos pos, Action action) {
        return new PumpActionPacket(pos, action, -1, 0, false, new long[0], "", "");
    }

    /** Conversion à l'E85, ou retour à l'essence ; la plaque affichée au joueur, pour ne pas convertir un autre véhicule. */
    public static PumpActionPacket convert(BlockPos pos, boolean e85, String plate, String pin) {
        return new PumpActionPacket(pos, Action.CONVERT, e85 ? 1 : 0, 0, true, new long[0], pin, plate);
    }

    public static PumpActionPacket savePrices(BlockPos pos, long[] prices, String stationName, String business) {
        PumpActionPacket p = new PumpActionPacket(pos, Action.SAVE_PRICES, -1, 0, false, prices, "", stationName);
        p.business = business;
        return p;
    }

    public PumpActionPacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos();
        action = buf.readEnum(Action.class);
        productIndex = buf.readVarInt();
        quantity = buf.readDouble();
        payByCard = buf.readBoolean();
        prices = buf.readLongArray(null, 64);
        pin = buf.readUtf(8);
        text = buf.readUtf(32);
        business = buf.readUtf(64);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeVarInt(productIndex);
        buf.writeDouble(quantity);
        buf.writeBoolean(payByCard);
        buf.writeLongArray(prices);
        buf.writeUtf(pin, 8);
        buf.writeUtf(text, 32);
        buf.writeUtf(business, 64);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            PumpService.handle(player, this);
        }
    }
}
