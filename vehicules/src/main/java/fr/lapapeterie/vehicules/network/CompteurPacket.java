package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.mts.CompteurChoix;
import fr.lapapeterie.vehicules.mts.Garage;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.function.Supplier;

/** Client → serveur : compteur choisi pour une voiture. Mêmes conditions que les réglages de MTS : l'outil en main, à côté, voiture déverrouillée. */
public record CompteurPacket(UUID vehicule, int style) {
    public CompteurPacket(FriendlyByteBuf buf) {
        this(buf.readUUID(), buf.readUnsignedByte());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(vehicule);
        buf.writeByte(style);
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ServerPlayer j = context.get().getSender();
        if (j == null || j.isSpectator() || style >= CompteurChoix.STYLES.length || !CompteurChoix.outil(j.getMainHandItem())) return;
        EntityVehicleF_Physics v = MtsBridge.find(j.serverLevel(), vehicule);
        if (v == null || v.lockedVar.isActive || !Garage.voiture(v.definition) || MtsBridge.position(v).distanceToSqr(j.position()) > 100) return;
        CompteurChoix.pose(v, style);
    }
}
