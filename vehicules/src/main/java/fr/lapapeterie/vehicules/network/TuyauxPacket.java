package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.pompiers.Source;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Serveur → client : les tuyaux de remplissage posés dans ce monde. */
public record TuyauxPacket(List<Tuyau> tuyaux) {
    public record Tuyau(UUID camion, Source source) {}

    public TuyauxPacket(FriendlyByteBuf buf) {
        this(buf.readList(b -> new Tuyau(b.readUUID(), Source.lit(b.readNbt()))));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeCollection(tuyaux, (b, t) -> {
            b.writeUUID(t.camion);
            b.writeNbt(t.source.ecrit());
        });
    }

    public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> context) {
        fr.lapapeterie.vehicules.client.PompiersClient.recoit(tuyaux);
    }
}
