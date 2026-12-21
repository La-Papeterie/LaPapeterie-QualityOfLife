package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.network.ShopActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Terminal de paiement : montant à payer, saisie du code de la carte. */
public class TpeScreen extends Screen {
    private static final int WIDTH = 150;
    private static final int HEIGHT = 200;

    private final BlockPos pos;
    private CompoundTag data;
    private EditBox pinBox;
    private int left;
    private int top;

    public TpeScreen(BlockPos pos, CompoundTag data) {
        super(Component.literal("TPE"));
        this.pos = pos;
        this.data = data;
    }

    public BlockPos getPos() {
        return pos;
    }

    public void update(CompoundTag data) {
        this.data = data;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        pinBox = null;
        if (data.getBoolean("paid")) {
            addRenderableWidget(Button.builder(Component.literal("Retirer la carte"), b -> onClose())
                    .bounds(left + 15, top + 150, WIDTH - 30, 20).build());
            return;
        }
        if (!data.getBoolean("hasCard")) {
            addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(left + 15, top + 150, WIDTH - 30, 20).build());
            return;
        }
        pinBox = PinField.create(font, left + 30, top + 100, WIDTH - 60, 18, "Code");
        addRenderableWidget(pinBox);
        setInitialFocus(pinBox);
        addRenderableWidget(Button.builder(Component.literal("Valider"), b -> submit()).bounds(left + 15, top + 126, WIDTH - 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Annuler"), b -> onClose()).bounds(left + 15, top + 150, WIDTH - 30, 20).build());
    }

    private void submit() {
        if (pinBox != null && pinBox.getValue().length() == 4) {
            ModNetwork.sendToServer(new ShopActionPacket(pos, ShopActionPacket.Action.PAY_CARD, pinBox.getValue(), 0));
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == 257 || keyCode == 335) && pinBox != null) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 3, top - 3, left + WIDTH + 3, top + HEIGHT + 3, 0xFF0D0D0F);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF2A2D33);
        // Écran
        g.fill(left + 10, top + 10, left + WIDTH - 10, top + 90, 0xFFBFD8C0);
        int cx = left + WIDTH / 2;
        g.drawCenteredString(font, font.plainSubstrByWidth(data.getString("shop"), WIDTH - 24), cx, top + 15, 0x1F3A22);
        g.pose().pushPose();
        g.pose().translate(cx, top + 34, 0);
        g.pose().scale(1.6F, 1.6F, 1);
        String total = MoneyFormat.format(data.getLong("total"));
        g.drawString(font, total, -font.width(total) / 2, 0, 0x0E2010, false);
        g.pose().popPose();
        String line;
        int color = 0x1F3A22;
        String message = data.getString("message");
        if (data.getBoolean("paid")) {
            line = "✔ PAIEMENT ACCEPTÉ";
            color = 0x0E6B1E;
        } else if (!message.isEmpty()) {
            line = message;
            color = 0x9B1C1C;
        } else if (!data.getBoolean("hasCard")) {
            line = "Insérez votre carte";
            color = 0x9B1C1C;
        } else {
            line = "Composez votre code";
        }
        int y = top + 60;
        for (var part : font.split(Component.literal(line), WIDTH - 26)) {
            g.drawCenteredString(font, part, cx, y, color);
            y += 10;
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
