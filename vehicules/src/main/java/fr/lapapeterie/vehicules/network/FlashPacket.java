package fr.lapapeterie.vehicules.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Serveur → client : flash blanc à l'écran du conducteur flashé. */
public class FlashPacket {
    public FlashPacket() {}

    public FlashPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        ((Runnable) (fr.lapapeterie.vehicules.client.FlashOverlay::trigger)).run();
    }
}
