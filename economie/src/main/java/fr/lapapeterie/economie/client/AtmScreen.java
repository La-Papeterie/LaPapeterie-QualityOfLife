package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.AtmActionPacket;
import fr.lapapeterie.economie.network.AtmStatePacket;
import fr.lapapeterie.economie.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Écran du distributeur automatique de billets.
 * Trois états : commander une carte (choix du code), saisir le code, puis opérations sur le compte.
 */
public class AtmScreen extends Screen {
    private static final int WIDTH = 280;
    private static final int HEIGHT = 250;
    private static final int[] QUICK_AMOUNTS = {10, 20, 50, 100, 200};

    private AtmStatePacket state;
    /** Code validé par le serveur, renvoyé avec chaque opération (gardé seulement tant que l'écran est ouvert). */
    private String pin = "";
    private boolean ordering;
    private String amountText = "";
    private EditBox amountBox;
    private EditBox pinBox;
    private EditBox pinConfirmBox;
    private int left;
    private int top;

    public AtmScreen(AtmStatePacket state) {
        super(Component.literal("Distributeur"));
        this.state = state;
    }

    public BlockPos getPos() {
        return state.pos;
    }

    public void update(AtmStatePacket newState) {
        if (!newState.unlocked) {
            pin = "";
        }
        if (newState.unlocked || (!newState.error && ordering)) {
            ordering = false;
        }
        this.state = newState;
        if (amountBox != null) {
            amountText = amountBox.getValue();
        }
        rebuildWidgets();
    }

    private boolean showOrderForm() {
        return ordering || !state.hasCard || state.cardBlocked;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        amountBox = null;
        pinBox = null;
        pinConfirmBox = null;

        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .bounds(left + WIDTH - 18, top + 3, 14, 14).build());

        if (showOrderForm()) {
            initOrderForm();
        } else if (!state.unlocked) {
            initPinEntry();
        } else {
            initAccount();
        }
    }

    private void initOrderForm() {
        pinBox = PinField.create(font, left + 40, top + 92, 90, 18, "Code (4 chiffres)");
        pinConfirmBox = PinField.create(font, left + 150, top + 92, 90, 18, "Confirmer");
        addRenderableWidget(pinBox);
        addRenderableWidget(pinConfirmBox);
        setInitialFocus(pinBox);
        addRenderableWidget(Button.builder(
                        Component.literal("Commander ma carte (" + MoneyFormat.format(state.cardPrice) + ")"),
                        b -> orderCard())
                .bounds(left + 10, top + 120, WIDTH - 20, 20).build());
        if (state.hasCard && !state.cardBlocked) {
            addRenderableWidget(Button.builder(Component.literal("Annuler"), b -> {
                ordering = false;
                rebuildWidgets();
            }).bounds(left + 10, top + 144, WIDTH - 20, 16).build());
        }
    }

    private void orderCard() {
        String code = pinBox.getValue();
        if (code.length() != 4) {
            localError("Choisissez un code de 4 chiffres.");
            return;
        }
        if (!code.equals(pinConfirmBox.getValue())) {
            localError("Les deux codes ne correspondent pas.");
            return;
        }
        send(AtmActionPacket.Action.ORDER_CARD, 0, code);
    }

    private void initPinEntry() {
        pinBox = PinField.create(font, left + (WIDTH - 90) / 2, top + 92, 90, 18, "Code");
        addRenderableWidget(pinBox);
        setInitialFocus(pinBox);
        addRenderableWidget(Button.builder(Component.literal("Valider"), b -> submitPin())
                .bounds(left + (WIDTH - 90) / 2, top + 116, 90, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Carte perdue ? Faire opposition"), b -> {
            ordering = true;
            rebuildWidgets();
        }).bounds(left + 10, top + 146, WIDTH - 20, 16).build());
    }

    private void submitPin() {
        String code = pinBox.getValue();
        if (code.length() == 4) {
            pin = code;
            send(AtmActionPacket.Action.UNLOCK, 0, code);
        }
    }

    private void initAccount() {
        int x = left + 10;
        int buttonWidth = (WIDTH - 20 - 4 * 4) / QUICK_AMOUNTS.length;
        for (int amount : QUICK_AMOUNTS) {
            final long cents = amount * 100L;
            addRenderableWidget(Button.builder(Component.literal(amount + " €"),
                            b -> send(AtmActionPacket.Action.WITHDRAW, cents, pin))
                    .bounds(x, top + 70, buttonWidth, 20).build());
            x += buttonWidth + 4;
        }

        amountBox = new EditBox(font, left + 10, top + 95, 150, 18, Component.literal("Montant"));
        amountBox.setMaxLength(12);
        amountBox.setHint(Component.literal(state.billsOnly ? "Autre montant (x 5 €)" : "Autre montant"));
        amountBox.setValue(amountText);
        addRenderableWidget(amountBox);
        addRenderableWidget(Button.builder(Component.literal("Retirer"), b -> {
            long cents = MoneyFormat.parse(amountBox.getValue());
            if (cents > 0) {
                amountText = "";
                send(AtmActionPacket.Action.WITHDRAW, cents, pin);
            }
        }).bounds(left + 165, top + 94, WIDTH - 175, 20).build());

        addRenderableWidget(Button.builder(
                        Component.literal("Déposer tout mon liquide (" + MoneyFormat.format(state.cash) + ")"),
                        b -> send(AtmActionPacket.Action.DEPOSIT_ALL, 0, pin))
                .bounds(left + 10, top + 118, WIDTH - 20, 20).build());

        addRenderableWidget(Button.builder(
                        Component.literal("Faire opposition / nouvelle carte (" + MoneyFormat.format(state.cardPrice) + ")"),
                        b -> {
                            ordering = true;
                            rebuildWidgets();
                        })
                .bounds(left + 10, top + 141, WIDTH - 20, 16).build());
    }

    private void localError(String message) {
        state = new AtmStatePacket(state.pos, state.hasCard, state.cardBlocked, state.unlocked, state.attemptsLeft,
                state.holder, state.maskedCard, state.balance, state.cash, state.cardPrice, state.billsOnly,
                state.history, message, true);
    }

    private void send(AtmActionPacket.Action action, long cents, String code) {
        ModNetwork.sendToServer(new AtmActionPacket(state.pos, action, cents, code));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Entrée valide le code
        if ((keyCode == 257 || keyCode == 335) && pinBox != null && pinBox.isFocused()) {
            if (showOrderForm()) {
                orderCard();
            } else {
                submitPin();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);

        // Façade du distributeur
        graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF0E1625);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF22344F);
        graphics.fill(left, top, left + WIDTH, top + 20, 0xFF0F5FA8);
        graphics.drawString(font, "La Papeterie Banque — Distributeur", left + 8, top + 6, 0xFFFFFF, false);

        // Écran LCD
        graphics.fill(left + 8, top + 24, left + WIDTH - 8, top + 66, 0xFF0B2E22);
        int textColor = 0x7CFFB2;
        int cx = left + WIDTH / 2;
        if (showOrderForm()) {
            graphics.drawCenteredString(font, state.cardBlocked ? "Votre carte est bloquée" : "Commander une carte bancaire", cx, top + 30, textColor);
            graphics.drawCenteredString(font, "Choisissez votre code secret (4 chiffres)", cx, top + 44, 0x4FB88A);
            graphics.drawCenteredString(font, "Ne le communiquez à personne !", cx, top + 54, 0x4FB88A);
        } else if (!state.unlocked) {
            graphics.drawCenteredString(font, "Carte de " + state.holder + "  " + state.maskedCard, cx, top + 30, textColor);
            graphics.drawCenteredString(font, "Composez votre code", cx, top + 44, 0xFFFFFF);
            graphics.drawCenteredString(font, state.attemptsLeft + " essai(s) restant(s)", cx, top + 54, 0x4FB88A);
        } else {
            graphics.drawString(font, "Titulaire : " + state.holder, left + 12, top + 27, textColor, false);
            graphics.drawString(font, "Carte : " + state.maskedCard, left + 12, top + 37, textColor, false);
            graphics.drawString(font, "Solde : " + MoneyFormat.format(state.balance), left + 12, top + 47,
                    state.balance < 0 ? 0xFF6B6B : 0xFFFFFF, false);
            graphics.drawString(font, "Liquide sur vous : " + MoneyFormat.format(state.cash), left + 12, top + 57, textColor, false);
        }

        // Historique (seulement une fois le code validé)
        if (state.unlocked && !showOrderForm()) {
            int historyTop = top + 162;
            graphics.drawString(font, "Dernières opérations", left + 10, historyTop, 0xA9C1E0, false);
            graphics.fill(left + 8, historyTop + 10, left + WIDTH - 8, historyTop + 72, 0xFF18263B);
            int y = historyTop + 13;
            if (state.history.isEmpty()) {
                graphics.drawString(font, "Aucune opération", left + 12, y, 0x7F8EA3, false);
            }
            for (String line : state.history) {
                String trimmed = font.plainSubstrByWidth(line, WIDTH - 24);
                int color = line.contains("+") ? 0x8FE3A0 : 0xE6E6E6;
                graphics.drawString(font, trimmed, left + 12, y, color, false);
                y += 10;
            }
        }

        if (!state.message.isEmpty()) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(state.message, WIDTH - 10),
                    cx, top + HEIGHT - 12, state.error ? 0xFF6B6B : 0x8FE3A0);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
