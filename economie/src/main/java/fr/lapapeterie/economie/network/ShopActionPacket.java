package fr.lapapeterie.economie.network;

import fr.lapapeterie.economie.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : action sur une caisse, un TPE ou l'étiqueteuse. */
public class ShopActionPacket {
    public enum Action { SCAN, ADD_LINE, CLEAR, ADD_STAFF, REMOVE_STAFF, BUSINESS, RENAME, PAY_CARD, LABEL_PRICE, CLUB }

    public final BlockPos pos;
    public final Action action;
    public final String text;
    public final long cents;

    public ShopActionPacket(BlockPos pos, Action action, String text, long cents) {
        this.pos = pos;
        this.action = action;
        this.text = text;
        this.cents = cents;
    }

    public ShopActionPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readEnum(Action.class), buf.readUtf(64), buf.readLong());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeUtf(text, 64);
        buf.writeLong(cents);
    }

}
