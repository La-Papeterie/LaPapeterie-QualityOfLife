package fr.lapapeterie.vehicules.fabric;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Équivalent minimal de {@code RegisterGuiOverlaysEvent} : les overlays sont dessinés via HudRenderCallback. */
public final class RegisterGuiOverlaysEvent {
    public interface Overlay {
        void render(Object gui, GuiGraphics graphics, float partialTick, int width, int height);
    }

    public final List<Overlay> overlays = new ArrayList<>();

    public void registerAboveAll(String id, Overlay overlay) {
        overlays.add(overlay);
    }
}
