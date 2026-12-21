package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.network.AtmStatePacket;
import net.minecraft.client.Minecraft;

/** Traitement des paquets côté client (classe chargée uniquement sur le client). */
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleShop(fr.lapapeterie.economie.network.ShopStatePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (packet.screen.equals("tpe")) {
            if (minecraft.screen instanceof TpeScreen screen && screen.getPos().equals(packet.pos)) {
                screen.update(packet.data);
            } else {
                minecraft.setScreen(new TpeScreen(packet.pos, packet.data));
            }
        } else if (minecraft.screen instanceof CaisseScreen screen && screen.getPos().equals(packet.pos)) {
            screen.update(packet.data);
        } else {
            minecraft.setScreen(new CaisseScreen(packet.pos, packet.data));
        }
    }

    public static void handleAtm(AtmStatePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof AtmScreen screen && screen.getPos().equals(packet.pos)) {
            screen.update(packet);
        } else {
            minecraft.setScreen(new AtmScreen(packet));
        }
    }
}
