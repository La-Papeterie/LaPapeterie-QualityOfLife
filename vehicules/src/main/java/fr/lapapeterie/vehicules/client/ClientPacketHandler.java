package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.network.PrefectureStatePacket;
import fr.lapapeterie.vehicules.network.PumpStatePacket;
import fr.lapapeterie.vehicules.network.RadarStatePacket;
import net.minecraft.client.Minecraft;

/** Traitement des paquets côté client (classe chargée uniquement sur le client). */
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handlePump(PumpStatePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (packet.estFerme()) {
            if (minecraft.screen instanceof PumpScreen) {
                minecraft.setScreen(null);
            }
            return;
        }
        if (minecraft.screen instanceof PumpScreen screen && screen.getPos().equals(packet.pos)
                && screen.isConfig() == packet.isConfig()) {
            screen.update(packet);
        } else {
            minecraft.setScreen(new PumpScreen(packet));
        }
    }

    public static void handlePrefecture(PrefectureStatePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PrefectureScreen screen && screen.getPos().equals(packet.pos)) {
            screen.update(packet);
        } else {
            minecraft.setScreen(new PrefectureScreen(packet));
        }
    }

    public static void handleRadar(RadarStatePacket packet) {
        Minecraft.getInstance().setScreen(new RadarScreen(packet));
    }

    public static void handleTotemStyle(fr.lapapeterie.vehicules.network.TotemStylePacket packet) {
        Minecraft.getInstance().setScreen(new TotemStyleScreen(packet));
    }
}
