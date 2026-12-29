package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.service.PrefectureService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.function.Supplier;

/** Client → serveur : démarche à la préfecture. */
public class PrefectureActionPacket {
    public enum Action {
        REGISTER(false), DUPLICATE(false), TRANSFER(false),
        /** Première clé, gratuite ; double ; clé perdue : nouvelle serrure. */
        CLE(true), DOUBLE(true), PERDUE(true);

        public final boolean cle;

        Action(boolean cle) {
            this.cle = cle;
        }
    }

    public final BlockPos pos;
    public final Action action;
    public final UUID vehicle;
    public final String target;
    public final String pin;

    public PrefectureActionPacket(BlockPos pos, Action action, UUID vehicle, String target, String pin) {
        this.pin = pin;
        this.pos = pos;
        this.action = action;
        this.vehicle = vehicle;
        this.target = target;
    }

    public PrefectureActionPacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos();
        action = buf.readEnum(Action.class);
        vehicle = buf.readUUID();
        target = buf.readUtf(32);
        pin = buf.readUtf(8);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeUUID(vehicle);
        buf.writeUtf(target, 32);
        buf.writeUtf(pin, 8);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            PrefectureService.handle(player, this);
        }
    }
}
