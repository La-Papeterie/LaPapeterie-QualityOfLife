package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.TotemStylePacket;
import fr.lapapeterie.vehicules.network.TotemStyleSavePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Personnalisation d'un totem de prix avec la clé d'Immersive Vehicles : taille, double face, couleur. */
public class TotemStyleScreen extends Screen {
    private static final int WIDTH = 260;
    private static final int HEIGHT = 170;

    private final TotemStylePacket state;
    private int totemWidth;
    private int totemHeight;
    private boolean doubleSided;
    private int accent;
    private Button sidesButton;
    private int left;
    private int top;

    public TotemStyleScreen(TotemStylePacket state) {
        super(Component.literal("Totem de prix"));
        this.state = state;
        this.totemWidth = state.width;
        this.totemHeight = state.height;
        this.doubleSided = state.doubleSided;
        this.accent = state.accent;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int x = left + 96;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> totemWidth = PriceBoardBlockEntity.clampWidth(totemWidth - 1))
                .bounds(x, top + 30, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> totemWidth = PriceBoardBlockEntity.clampWidth(totemWidth + 1))
                .bounds(x + 24, top + 30, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("-"), b -> totemHeight = PriceBoardBlockEntity.clampHeight(totemHeight - 1))
                .bounds(x, top + 54, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> totemHeight = PriceBoardBlockEntity.clampHeight(totemHeight + 1))
                .bounds(x + 24, top + 54, 20, 16).build());
        sidesButton = addRenderableWidget(Button.builder(sidesLabel(), b -> {
            doubleSided = !doubleSided;
            b.setMessage(sidesLabel());
        }).bounds(left + 10, top + 78, 134, 18).build());
        addRenderableWidget(Button.builder(Component.literal("<"), b -> accent = Math.floorMod(accent - 1, PriceBoardBlockEntity.ACCENTS.length))
                .bounds(left + 10, top + 102, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> accent = Math.floorMod(accent + 1, PriceBoardBlockEntity.ACCENTS.length))
                .bounds(left + 124, top + 102, 20, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Enregistrer"), b -> {
            ModNetwork.sendToServer(new TotemStyleSavePacket(state.pos, totemWidth, totemHeight, doubleSided, accent));
            onClose();
        }).bounds(left + 10, top + HEIGHT - 28, 134, 20).build());
    }

    private Component sidesLabel() {
        return Component.literal(doubleSided ? "Prix : des deux côtés" : "Prix : d'un seul côté");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int accentColor = 0xFF000000 | PriceBoardBlockEntity.ACCENTS[accent];
        graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF1A1C1F);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF3A4048);
        graphics.fill(left, top, left + WIDTH, top + 20, accentColor);
        graphics.drawString(font, "Totem « " + state.stationName + " » — apparence", left + 8, top + 6, 0xFFFFFF, false);

        graphics.drawString(font, "Largeur : " + totemWidth, left + 10, top + 34, 0xFFFFFF, false);
        graphics.drawString(font, "Hauteur : " + totemHeight, left + 10, top + 58, 0xFFFFFF, false);
        graphics.drawCenteredString(font, PriceBoardBlockEntity.ACCENT_NAMES[accent], left + 77, top + 107, accentColor);
        graphics.drawString(font, "Blocs : " + PriceBoardBlockEntity.MIN_WIDTH + "-" + PriceBoardBlockEntity.MAX_WIDTH
                + " × " + PriceBoardBlockEntity.MIN_HEIGHT + "-" + PriceBoardBlockEntity.MAX_HEIGHT, left + 10, top + 126, 0xB0B8C0, false);

        // Aperçu : un carré par bloc, vu de face
        int areaX = left + 154;
        int areaY = top + 28;
        int areaW = WIDTH - 164;
        int areaH = HEIGHT - 40;
        int cell = Math.min(areaW / PriceBoardBlockEntity.MAX_WIDTH, areaH / PriceBoardBlockEntity.MAX_HEIGHT);
        int w = totemWidth * cell;
        int h = totemHeight * cell;
        int x0 = areaX + (areaW - w) / 2;
        int y0 = areaY + areaH - h;
        graphics.fill(x0 - 1, y0 - 1, x0 + w + 1, y0 + h + 1, 0xFF1A1C1F);
        graphics.fill(x0, y0, x0 + w, y0 + h, 0xFF5E5650);
        graphics.fill(x0, y0, x0 + w, y0 + Math.max(2, cell / 3), accentColor);
        int sign = Math.max(cell, h / 6);
        graphics.fill(x0 + 1, y0 + cell / 3 + 1, x0 + w - 1, y0 + sign, 0xFF46403A);
        int rows = Math.max(1, Math.min(6, (h - sign - cell) / Math.max(3, cell / 2)));
        int rowH = (h - sign - cell) / Math.max(1, rows);
        for (int i = 0; i < rows && rowH >= 3; i++) {
            int ry = y0 + sign + 2 + i * rowH;
            graphics.fill(x0 + 1, ry, x0 + Math.max(2, w / 2), ry + rowH - 1, 0xFF0B0B0B);
            graphics.fill(x0 + 2, ry + rowH / 2 - 1, x0 + Math.max(3, w / 2 - 1), ry + rowH / 2, 0xFFFF4A3D);
        }
        graphics.fill(x0, y0 + h - Math.max(2, cell / 3), x0 + w, y0 + h, 0xFF3A3530);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
