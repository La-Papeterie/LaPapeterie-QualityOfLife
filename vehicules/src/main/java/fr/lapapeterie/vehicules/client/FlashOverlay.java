package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import fr.lapapeterie.vehicules.fabric.RegisterGuiOverlaysEvent;
import fr.lapapeterie.vehicules.fabric.TickEvent;

/** Flash blanc plein écran quand le joueur se fait flasher par un radar. */
public final class FlashOverlay {
    private static final int DURATION = 14;
    private static int ticksLeft;

    private FlashOverlay() {}

    public static void trigger() {
        ticksLeft = DURATION;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.playSound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.0F, 1.8F);
        }
    }
    public static final class ModEvents {
        private ModEvents() {}
        public static void registerOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("flash_radar", (gui, graphics, partialTick, width, height) -> {
                if (ticksLeft > 0) {
                    float progress = (ticksLeft - partialTick) / DURATION;
                    int alpha = (int) (Math.max(0, Math.min(1, progress)) * 230);
                    graphics.fill(0, 0, width, height, (alpha << 24) | 0xFFFFFF);
                }
            });
        }
    }
    public static final class ForgeEvents {
        private ForgeEvents() {}
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END && ticksLeft > 0) {
                ticksLeft--;
            }
        }
    }
}
