package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.economie.client.PinField;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.PrefectureActionPacket;
import fr.lapapeterie.vehicules.network.PrefectureStatePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Borne de la préfecture : immatriculer, demander un duplicata, céder un véhicule. */
public class PrefectureScreen extends Screen {
    private static final int WIDTH = 330;
    private static final int HEIGHT = 260;
    private static final int ROW_HEIGHT = 24;

    private PrefectureStatePacket state;
    private EditBox buyerBox;
    private EditBox pinBox;
    private String pinText = "";
    private String buyerText = "";
    private int left;
    private int top;

    public PrefectureScreen(PrefectureStatePacket state) {
        super(Component.literal("Préfecture"));
        this.state = state;
    }

    public BlockPos getPos() {
        return state.pos;
    }

    public void update(PrefectureStatePacket newState) {
        this.state = newState;
        if (buyerBox != null) {
            buyerText = buyerBox.getValue();
        }
        if (pinBox != null) {
            pinText = newState.error ? "" : pinBox.getValue();
        }
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .bounds(left + WIDTH - 18, top + 3, 14, 14).build());

        int y = top + 40;
        for (PrefectureStatePacket.Entry entry : state.entries) {
            int bx = left + WIDTH - 130;
            if (entry.plate().isEmpty()) {
                Button register = Button.builder(Component.literal("Immatriculer " + MoneyFormat.format(state.registrationPrice)),
                        b -> send(PrefectureActionPacket.Action.REGISTER, entry)).bounds(bx, y, 120, 18).build();
                register.active = entry.canRegister();
                addRenderableWidget(register);
            } else if (entry.isHolder()) {
                addRenderableWidget(Button.builder(Component.literal("Duplicata"),
                        b -> send(PrefectureActionPacket.Action.DUPLICATE, entry)).bounds(bx, y, 58, 18).build());
                addRenderableWidget(Button.builder(Component.literal("Céder"),
                        b -> send(PrefectureActionPacket.Action.TRANSFER, entry)).bounds(bx + 62, y, 58, 18).build());
            }
            y += ROW_HEIGHT;
        }

        buyerBox = new EditBox(font, left + 140, top + HEIGHT - 50, WIDTH - 214, 16, Component.literal("Acheteur"));
        buyerBox.setHint(Component.literal("Nom de l'acheteur"));
        buyerBox.setMaxLength(32);
        buyerBox.setValue(buyerText);
        addRenderableWidget(buyerBox);
        // Joueurs à proximité : un clic remplit le nom
        int nx = left + 8;
        for (String name : state.nearby) {
            int w = Math.min(90, font.width(name) + 10);
            if (nx + w > left + WIDTH - 8) {
                break;
            }
            addRenderableWidget(Button.builder(Component.literal(name), b -> buyerBox.setValue(name))
                    .bounds(nx, top + HEIGHT - 68, w, 14).build());
            nx += w + 4;
        }

        pinBox = PinField.create(font, left + WIDTH - 66, top + HEIGHT - 50, 58, 16, "Code CB");
        pinBox.setValue(pinText);
        addRenderableWidget(pinBox);
    }

    private void send(PrefectureActionPacket.Action action, PrefectureStatePacket.Entry entry) {
        String target = buyerBox == null ? "" : buyerBox.getValue();
        if (action == PrefectureActionPacket.Action.TRANSFER && target.isBlank()) {
            buyerBox.setFocused(true);
            setFocused(buyerBox);
            return;
        }
        String pin = pinBox == null ? "" : pinBox.getValue();
        if (pin.length() != 4) {
            pinBox.setFocused(true);
            setFocused(pinBox);
            return;
        }
        pinText = pin;
        ModNetwork.sendToServer(new PrefectureActionPacket(state.pos, action, entry.vehicle(), target, pin));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF15181B);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFFF4F5F7);
        // Bandeau tricolore
        int third = WIDTH / 3;
        graphics.fill(left, top, left + third, top + 4, 0xFF1F3E8C);
        graphics.fill(left + third, top, left + 2 * third, top + 4, 0xFFFFFFFF);
        graphics.fill(left + 2 * third, top, left + WIDTH, top + 4, 0xFFD23A3A);
        graphics.drawString(font, "Préfecture — Certificats d'immatriculation", left + 8, top + 9, 0x1F3E8C, false);
        graphics.drawString(font, "Véhicules à proximité de la borne :", left + 8, top + 26, 0x555555, false);

        int y = top + 40;
        if (state.entries.isEmpty()) {
            graphics.drawString(font, "Aucun véhicule. Garez-vous près de la borne.", left + 10, y + 4, 0x999999, false);
        }
        for (PrefectureStatePacket.Entry entry : state.entries) {
            graphics.fill(left + 6, y - 2, left + WIDTH - 6, y + ROW_HEIGHT - 4, 0xFFE3E7EC);
            graphics.drawString(font, font.plainSubstrByWidth(entry.model(), WIDTH - 230), left + 10, y + 1, 0x222222, false);
            if (entry.plate().isEmpty()) {
                String info = entry.canRegister() ? "Non immatriculé" : "Non immatriculé (conduisez-le d'abord)";
                graphics.drawString(font, font.plainSubstrByWidth(info, WIDTH - 230), left + 10, y + 10, 0xB3261E, false);
            } else {
                int px = left + WIDTH - 210;
                graphics.fill(px, y, px + 72, y + 12, 0xFFFFFFFF);
                graphics.fill(px, y, px + 6, y + 12, 0xFF1F3E8C);
                graphics.fill(px + 66, y, px + 72, y + 12, 0xFF1F3E8C);
                graphics.drawCenteredString(font, entry.plate(), px + 36, y + 2, 0x111111);
                graphics.drawString(font, "Titulaire : " + entry.holder(), left + 10, y + 10, 0x555555, false);
            }
            y += ROW_HEIGHT;
        }

        graphics.drawString(font, "Cession (" + MoneyFormat.format(state.transferPrice) + ") à :", left + 8, top + HEIGHT - 46, 0x333333, false);
        String info = "Duplicata : " + MoneyFormat.format(state.duplicatePrice) + "  •  Paiement par carte (code à droite)"
                + (state.hasCard ? "" : " (aucune carte !)");
        graphics.drawString(font, font.plainSubstrByWidth(info, WIDTH - 16), left + 8, top + HEIGHT - 28,
                state.hasCard ? 0x777777 : 0xB3261E, false);

        if (!state.message.isEmpty()) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(state.message, WIDTH - 10),
                    left + WIDTH / 2, top + HEIGHT - 14, state.error ? 0xD32F2F : 0x1F7A3A);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
