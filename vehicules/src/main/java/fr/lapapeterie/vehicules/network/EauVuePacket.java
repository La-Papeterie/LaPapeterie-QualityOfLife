package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.pompiers.Reseau;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

/** Client → serveur : il y a de l'eau simulée à cette case (voir {@link Reseau}). branche : le joueur vient d'y plonger son tuyau. */
public record EauVuePacket(BlockPos pos, boolean branche) {
    public EauVuePacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(branche);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer j = context.get().getSender();
        if (j == null) return;
        Reseau.vu(j, pos);
        if (branche) fr.lapapeterie.vehicules.pompiers.Pompiers.plonge(j, pos);
    }
}
