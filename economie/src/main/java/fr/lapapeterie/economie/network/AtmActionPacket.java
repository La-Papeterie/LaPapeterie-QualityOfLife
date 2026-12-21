package fr.lapapeterie.economie.network;

import fr.lapapeterie.economie.bank.AtmService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : action demandée au distributeur. Le code est revérifié à chaque opération. */
public class AtmActionPacket {
    public enum Action {
        /** Commander une carte (première carte ou opposition) avec le code choisi. */
        ORDER_CARD,
        /** Saisie du code pour accéder au compte. */
        UNLOCK,
        WITHDRAW,
        DEPOSIT_ALL
    }

    public final BlockPos pos;
    public final Action action;
    public final long cents;
    public final String pin;

    public AtmActionPacket(BlockPos pos, Action action, long cents, String pin) {
        this.pos = pos;
        this.action = action;
        this.cents = cents;
        this.pin = pin;
    }

    public AtmActionPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.action = buf.readEnum(Action.class);
        this.cents = buf.readLong();
        this.pin = buf.readUtf(8);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeLong(cents);
        buf.writeUtf(pin, 8);
    }

}
