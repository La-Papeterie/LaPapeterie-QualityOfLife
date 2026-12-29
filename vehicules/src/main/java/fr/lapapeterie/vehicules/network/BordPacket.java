package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.fabric.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/**
 * Serveur → joueurs à bord : ordinateur de bord.
 * @param instantanee en L (ou kWh) aux 100 km, ou à l'heure si « heure » ; @param autonomie en km ; un nombre négatif est inconnu
 */
public record BordPacket(boolean electrique, boolean heure, float instantanee, float moyenne, float autonomie, float metres, int secondes) {
    public BordPacket(FriendlyByteBuf b) {
        this(b.readBoolean(), b.readBoolean(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt());
    }

    public void encode(FriendlyByteBuf b) {
        b.writeBoolean(electrique).writeBoolean(heure);
        b.writeFloat(instantanee).writeFloat(moyenne).writeFloat(autonomie).writeFloat(metres);
        b.writeVarInt(secondes);
    }

    public void handle(Supplier<PacketContext> context) {
        ((Runnable) (() -> fr.lapapeterie.vehicules.client.BordClient.recoit(this))).run(); // jamais chargé par un serveur dédié
    }
}
