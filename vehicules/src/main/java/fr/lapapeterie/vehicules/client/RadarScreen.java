package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.RadarConfigPacket;
import fr.lapapeterie.vehicules.network.RadarStatePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Réglage d'un radar fixe (limitation et portée). */
public class RadarScreen extends Screen {
    private static final int WIDTH = 250;
    private static final int HEIGHT = 150;
    private static final int[] LIMITS = {30, 50, 70, 80, 90, 110, 130};

    private final RadarStatePacket state;
    private int limit;
    private int range;
    private int left;
    private int top;

    public RadarScreen(RadarStatePacket state) {
        super(Component.literal("Radar fixe"));
        this.state = state;
        this.limit = state.limit;
        this.range = state.range;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int buttonWidth = (WIDTH - 20 - 6 * 3) / LIMITS.length;
        int x = left + 10;
        for (int value : LIMITS) {
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(value)), b -> limit = value)
                    .bounds(x, top + 50, buttonWidth, 20).build());
            x += buttonWidth + 3;
        }
        addRenderableWidget(Button.builder(Component.literal("-5"), b -> limit = Math.max(10, limit - 5))
                .bounds(left + 10, top + 74, 30, 16).build());
        addRenderableWidget(Button.builder(Component.literal("+5"), b -> limit = Math.min(300, limit + 5))
                .bounds(left + 44, top + 74, 30, 16).build());

        addRenderableWidget(Button.builder(Component.literal("-"), b -> range = Math.max(4, range - 2))
                .bounds(left + 150, top + 96, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> range = Math.min(64, range + 2))
                .bounds(left + 174, top + 96, 20, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Enregistrer"), b -> {
            ModNetwork.sendToServer(new RadarConfigPacket(state.pos, limit, range));
            onClose();
        }).bounds(left + 10, top + HEIGHT - 26, WIDTH - 20, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF1A1C1F);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF3A4048);
        graphics.fill(left, top, left + WIDTH, top + 20, 0xFFE2B007);
        graphics.drawString(font, "Radar automatique — réglages", left + 8, top + 6, 0x1A1C1F, false);

        // Panneau de limitation façon panneau routier
        int cx = left + WIDTH - 30;
        int cy = top + 36;
        graphics.fill(cx - 13, cy - 13, cx + 13, cy + 13, 0xFFD32F2F);
        graphics.fill(cx - 10, cy - 10, cx + 10, cy + 10, 0xFFFFFFFF);
        graphics.drawCenteredString(font, String.valueOf(limit), cx, cy - 4, 0x111111);

        graphics.drawString(font, "Vitesse maximale autorisée : " + limit + " km/h", left + 10, top + 30, 0xFFFFFF, false);
        graphics.drawString(font, "Flashs depuis la pose : " + state.flashCount, left + 10, top + 40, 0xB0B8C0, false);
        graphics.drawString(font, "Portée de détection : " + range + " blocs", left + 10, top + 100, 0xFFFFFF, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
