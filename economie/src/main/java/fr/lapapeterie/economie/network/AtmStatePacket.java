package fr.lapapeterie.economie.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Serveur → client : état du distributeur (ouvre ou met à jour l'écran). */
public class AtmStatePacket {
    public final BlockPos pos;
    /** Une carte active est dans l'inventaire. */
    public final boolean hasCard;
    public final boolean cardBlocked;
    /** Le bon code a été saisi : le compte est affiché. */
    public final boolean unlocked;
    public final int attemptsLeft;
    public final String holder;
    public final String maskedCard;
    public final long balance;
    public final long cash;
    public final long cardPrice;
    public final boolean billsOnly;
    public final List<String> history;
    public final String message;
    public final boolean error;

    public AtmStatePacket(BlockPos pos, boolean hasCard, boolean cardBlocked, boolean unlocked, int attemptsLeft,
                          String holder, String maskedCard, long balance, long cash, long cardPrice, boolean billsOnly,
                          List<String> history, String message, boolean error) {
        this.pos = pos;
        this.hasCard = hasCard;
        this.cardBlocked = cardBlocked;
        this.unlocked = unlocked;
        this.attemptsLeft = attemptsLeft;
        this.holder = holder;
        this.maskedCard = maskedCard;
        this.balance = balance;
        this.cash = cash;
        this.cardPrice = cardPrice;
        this.billsOnly = billsOnly;
        this.history = history;
        this.message = message;
        this.error = error;
    }

    public AtmStatePacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.hasCard = buf.readBoolean();
        this.cardBlocked = buf.readBoolean();
        this.unlocked = buf.readBoolean();
        this.attemptsLeft = buf.readVarInt();
        this.holder = buf.readUtf();
        this.maskedCard = buf.readUtf();
        this.balance = buf.readLong();
        this.cash = buf.readLong();
        this.cardPrice = buf.readLong();
        this.billsOnly = buf.readBoolean();
        int size = buf.readVarInt();
        this.history = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            history.add(buf.readUtf());
        }
        this.message = buf.readUtf();
        this.error = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(hasCard);
        buf.writeBoolean(cardBlocked);
        buf.writeBoolean(unlocked);
        buf.writeVarInt(attemptsLeft);
        buf.writeUtf(holder);
        buf.writeUtf(maskedCard);
        buf.writeLong(balance);
        buf.writeLong(cash);
        buf.writeLong(cardPrice);
        buf.writeBoolean(billsOnly);
        buf.writeVarInt(history.size());
        for (String line : history) {
            buf.writeUtf(line);
        }
        buf.writeUtf(message);
        buf.writeBoolean(error);
    }

}
