package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.economie.client.PinField;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.PumpActionPacket;
import fr.lapapeterie.vehicules.network.PumpStatePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Écran de la pompe : faire le plein (client) ou régler les prix de la station (gérant). */
public class PumpScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int HEIGHT = 280;
    /** Bulles, carburant accepté et bouton de conversion. */
    private static final int FUELS_HEIGHT = 100;

    private PumpStatePacket state;
    private int selected = -1;
    private String quantityText = "";
    private String pinText = "";
    private EditBox quantityBox;
    private EditBox pinBox;
    private EditBox nameBox;
    private String bizChoice = null;
    private final List<EditBox> priceBoxes = new ArrayList<>();
    private int left;
    private int top;

    public PumpScreen(PumpStatePacket state) {
        super(Component.literal("Station-service"));
        this.state = state;
    }

    public BlockPos getPos() {
        return state.pos;
    }

    public boolean isConfig() {
        return state.isConfig();
    }

    public void update(PumpStatePacket newState) {
        this.state = newState;
        if (quantityBox != null) {
            quantityText = quantityBox.getValue();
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
        priceBoxes.clear();
        quantityBox = null;
        pinBox = null;
        nameBox = null;
        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .bounds(left + WIDTH - 18, top + 3, 14, 14).build());
        if (state.isConfig()) {
            initConfig();
        } else if (state.sessionActive) {
            initSession();
        } else {
            initCustomer();
        }
    }

    private void send(PumpActionPacket packet) {
        ModNetwork.sendToServer(packet);
    }

    // -------------------------------------------------------------- Client

    private void initSession() {
        if (state.sessionMine) {
            addRenderableWidget(Button.builder(Component.literal("Arrêter la distribution"),
                            b -> send(PumpActionPacket.simple(state.pos, PumpActionPacket.Action.STOP)))
                    .bounds(left + 10, top + 170, WIDTH - 20, 20).build());
        }
    }

    private void initCustomer() {
        int y = top + 76;
        boolean mismatch = false;
        for (int i = 0; i < state.products.size(); i++) {
            int compat = state.products.get(i).compat();
            if (compat == PumpStatePacket.OTHER_FUEL) {
                mismatch = true;
            }
        }
        // Bulles : tous les carburants de la station ; ceux que ce véhicule n'accepte pas sont grisés
        int count = Math.max(1, state.products.size());
        int gap = 10;
        int bubble = Math.min(44, (WIDTH - 20 + gap) / count - gap);
        int bx = left + (WIDTH - count * (bubble + gap) + gap) / 2;
        for (int i = 0; i < state.products.size(); i++) {
            FuelBubble b = new FuelBubble(bx, y + 4, bubble, state.products.get(i), i);
            b.active = usable(state.products.get(i));
            if (!b.active && selected == i) {
                selected = -1;
            }
            addRenderableWidget(b);
            bx += bubble + gap;
        }
        if (state.conversion != PumpStatePacket.NO_CONVERSION) {
            initConversion(top + 153);
        }
        y += FUELS_HEIGHT;

        if (mismatch && state.hasVehicle) {
            addRenderableWidget(Button.builder(Component.literal("Vidanger le réservoir (" + state.tankLabel + ")"),
                            b -> send(PumpActionPacket.simple(state.pos, PumpActionPacket.Action.DRAIN)))
                    .bounds(left + 10, y, WIDTH - 20, 16).build());
            y += 18;
        }

        y += 4;
        quantityBox = new EditBox(font, left + 10, y, 120, 18, Component.literal("Quantité"));
        quantityBox.setHint(Component.literal("Quantité (vide = plein)"));
        quantityBox.setMaxLength(8);
        quantityBox.setValue(quantityText);
        addRenderableWidget(quantityBox);
        addRenderableWidget(Button.builder(Component.literal("+5"), b -> addQuantity(5)).bounds(left + 135, y - 1, 34, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+10"), b -> addQuantity(10)).bounds(left + 172, y - 1, 34, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Le plein"), b -> quantityBox.setValue(""))
                .bounds(left + 209, y - 1, WIDTH - 219, 20).build());

        y += 24;
        pinBox = PinField.create(font, left + 10, y + 1, 52, 18, "Code");
        pinBox.setValue(pinText);
        addRenderableWidget(pinBox);
        int payWidth = (WIDTH - 24 - 56) / 2;
        Button card = Button.builder(Component.literal("Payer par carte"), b -> buy(true))
                .bounds(left + 66, y, payWidth, 20).build();
        card.active = state.hasCard && state.hasVehicle;
        addRenderableWidget(card);
        Button cash = Button.builder(Component.literal("Payer en espèces"), b -> buy(false))
                .bounds(left + 70 + payWidth, y, payWidth, 20).build();
        cash.active = state.hasVehicle;
        addRenderableWidget(cash);
    }

    private static boolean usable(PumpStatePacket.Product product) {
        return product.compat() != PumpStatePacket.INCOMPATIBLE && product.compat() != PumpStatePacket.NO_ENGINE;
    }

    /** Conversion du moteur : le premier clic annonce ce qui va se passer, le second paie par carte. */
    private void initConversion(int y) {
        boolean e85 = state.conversion == PumpStatePacket.TO_E85;
        String price = MoneyFormat.format(state.conversionPrice);
        boolean[] sure = {false};
        Button button = Button.builder(Component.literal((e85 ? "Convertir à l'E85 : " : "Revenir à l'essence : ") + price), b -> {
            if (!sure[0]) {
                sure[0] = true;
                b.setMessage(Component.literal("Payer " + price + " par carte et vider le réservoir ?"));
                return;
            }
            if (pinBox.getValue().length() != 4) {
                b.setMessage(Component.literal("Tapez le code de la carte, puis cliquez ici"));
                setFocused(pinBox);
                return;
            }
            send(PumpActionPacket.convert(state.pos, e85, state.plate, pinBox.getValue()));
        }).bounds(left + 10, y, WIDTH - 20, 16).build();
        button.active = state.hasCard;
        addRenderableWidget(button);
    }

    private String bizLabel() {
        int i = state.bizIds.indexOf(bizChoice);
        return i < 0 ? "aucune (ventes au gérant)" : state.bizNames.get(i);
    }

    private void addQuantity(double amount) {
        double current = parseQuantity();
        quantityBox.setValue(format(Math.max(0, current) + amount));
    }

    /** Quantité saisie, ou -1 pour « le plein ». */
    private double parseQuantity() {
        String text = quantityBox == null ? quantityText : quantityBox.getValue();
        if (text == null || text.isBlank()) {
            return -1;
        }
        try {
            return Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String format(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    private void buy(boolean byCard) {
        if (selected < 0) {
            return;
        }
        quantityText = quantityBox.getValue();
        String pin = pinBox == null ? "" : pinBox.getValue();
        if (byCard && pin.length() != 4) {
            pinBox.setFocused(true);
            setFocused(pinBox);
            return;
        }
        pinText = pin;
        send(PumpActionPacket.buy(state.pos, selected, parseQuantity(), byCard, byCard ? pin : ""));
    }

    // -------------------------------------------------------------- Gérant

    private void initConfig() {
        int y = top + 56;
        if (state.mode == PumpStatePacket.Mode.CONFIG_TOTEM) {
            nameBox = new EditBox(font, left + WIDTH - 150, top + 36, 140, 16, Component.literal("Nom"));
            nameBox.setMaxLength(20);
            nameBox.setValue(state.stationName);
            addRenderableWidget(nameBox);
            if (bizChoice == null) {
                bizChoice = state.bizSelected;
            }
            if (!state.bizIds.isEmpty()) {
                addRenderableWidget(Button.builder(Component.literal("Entreprise : " + bizLabel()), b -> {
                    int i = state.bizIds.indexOf(bizChoice);
                    bizChoice = i + 1 >= state.bizIds.size() ? "" : state.bizIds.get(i + 1);
                    b.setMessage(Component.literal("Entreprise : " + bizLabel()));
                }).bounds(left + 10, top + HEIGHT - 86, WIDTH - 20, 18).build());
            }
            y += 8;
        }
        for (PumpStatePacket.Product product : state.products) {
            EditBox box = new EditBox(font, left + WIDTH - 90, y, 80, 16, Component.literal(product.name()));
            box.setMaxLength(10);
            box.setValue(MoneyFormat.format(product.price()).replace(" €", "").replace(" ", ""));
            addRenderableWidget(box);
            priceBoxes.add(box);
            y += 22;
        }
        addRenderableWidget(Button.builder(Component.literal("Enregistrer les prix"), b -> {
            long[] prices = new long[priceBoxes.size()];
            for (int i = 0; i < prices.length; i++) {
                prices[i] = MoneyFormat.parse(priceBoxes.get(i).getValue());
            }
            send(PumpActionPacket.savePrices(state.pos, prices, nameBox == null ? "" : nameBox.getValue(), bizChoice == null ? "" : bizChoice));
        }).bounds(left + 10, top + HEIGHT - 44, WIDTH - 20, 20).build());
    }

    // -------------------------------------------------------------- Rendu

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF1C1F23);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFFECEFF2);
        graphics.fill(left, top, left + WIDTH, top + 20, 0xFFC8102E);
        String title = switch (state.mode) {
            case CONFIG_TOTEM -> "Totem de la station — prix";
            case CONFIG_PUMP -> "Station-service — Espace gérant";
            default -> state.stationName.isEmpty() ? "Station-service" : "Station " + state.stationName;
        };
        graphics.drawString(font, title, left + 8, top + 6, 0xFFFFFF, false);
        if (!state.ownerName.isEmpty()) {
            String owner = "Gérant : " + state.ownerName;
            graphics.drawString(font, owner, left + WIDTH - 24 - font.width(owner), top + 6, 0xFFD6DC, false);
        }

        if (state.isConfig()) {
            renderConfig(graphics);
        } else if (state.sessionActive) {
            renderSession(graphics);
        } else {
            renderCustomer(graphics);
        }

        if (!state.message.isEmpty()) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(state.message, WIDTH - 10),
                    left + WIDTH / 2, top + HEIGHT - 16, state.error ? 0xD32F2F : 0x1F7A3A);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderConfig(GuiGraphics graphics) {
        String info = state.mode == PumpStatePacket.Mode.CONFIG_TOTEM
                ? "Prix de toute la station (totem + pompes) en €"
                : state.linked ? "Prix de la station (totem)" : "Prix de cette pompe (non reliée à une station)";
        graphics.drawString(font, info, left + 10, top + 26, 0x333333, false);
        if (state.mode == PumpStatePacket.Mode.CONFIG_TOTEM) {
            graphics.drawString(font, "Nom de la station", left + 10, top + 40, 0x222222, false);
        }
        graphics.drawString(font, "Chiffre d'affaires : " + MoneyFormat.format(state.turnover), left + 10,
                top + HEIGHT - 58, 0x1F7A3A, false);
        int y = top + 60 + (state.mode == PumpStatePacket.Mode.CONFIG_TOTEM ? 8 : 0);
        for (PumpStatePacket.Product product : state.products) {
            graphics.drawString(font, product.name() + " (€/" + product.unit() + ")", left + 10, y, 0x222222, false);
            y += 22;
        }
    }

    private void renderVehicle(GuiGraphics graphics) {
        graphics.fill(left + 8, top + 24, left + WIDTH - 8, top + 70, 0xFF111416);
        if (!state.hasVehicle) {
            graphics.drawCenteredString(font, "Approchez votre véhicule de la pompe", left + WIDTH / 2, top + 42, 0xF0B429);
            return;
        }
        String plate = state.plate.isEmpty() ? "SANS PLAQUE" : state.plate;
        graphics.drawString(font, font.plainSubstrByWidth(state.vehicleName, WIDTH - 110), left + 12, top + 28, 0xF0B429, false);
        int px = left + WIDTH - 88;
        graphics.fill(px, top + 26, px + 76, top + 38, 0xFFFFFFFF);
        graphics.fill(px, top + 26, px + 7, top + 38, 0xFF1F3E8C);
        graphics.fill(px + 69, top + 26, px + 76, top + 38, 0xFF1F3E8C);
        graphics.drawCenteredString(font, plate, px + 38, top + 28, 0x111111);

        double unit = Math.max(1, state.mbPerUnit);
        double level = state.level / unit;
        double capacity = state.capacity / unit;
        String measure = state.products.stream().filter(p -> p.name().equals(state.tankLabel)).map(PumpStatePacket.Product::unit).findFirst().orElse("L");
        String tank = String.format(Locale.FRANCE, "Réservoir : %.1f / %.1f %s — %s", level, capacity, measure, state.tankLabel);
        graphics.drawString(font, font.plainSubstrByWidth(tank, WIDTH - 24), left + 12, top + 43, 0xFFFFFF, false);
        int barWidth = WIDTH - 24;
        graphics.fill(left + 12, top + 56, left + 12 + barWidth, top + 64, 0xFF333333);
        int filled = capacity <= 0 ? 0 : (int) (barWidth * Math.min(1, level / capacity));
        graphics.fill(left + 12, top + 56, left + 12 + filled, top + 64, 0xFF2FBF5A);
    }

    private void renderCustomer(GuiGraphics graphics) {
        renderVehicle(graphics);
        if (state.hasVehicle) {
            String accepted = "Ce véhicule accepte : " + state.accepted;
            graphics.drawString(font, accepted, left + (WIDTH - font.width(accepted)) / 2, top + 141, 0x333333, false);
        }
        int extra = 0;
        for (PumpStatePacket.Product product : state.products) {
            if (product.compat() == PumpStatePacket.OTHER_FUEL) {
                extra = 18;
                break;
            }
        }
        int estimateY = top + 76 + FUELS_HEIGHT + extra + 4 + 24 + 24;
        if (selected >= 0 && selected < state.products.size()) {
            PumpStatePacket.Product product = state.products.get(selected);
            double unit = Math.max(1, state.mbPerUnit);
            double space = Math.max(0, (state.capacity - state.level) / unit);
            double quantity = parseQuantity();
            double served = quantity <= 0 ? space : Math.min(quantity, space);
            long estimate = Math.round(served * product.price());
            graphics.drawString(font, String.format(Locale.FRANCE, "Estimation : %.2f %s = %s (payé au litre servi)",
                    served, product.unit(), MoneyFormat.format(estimate)), left + 10, estimateY, 0x222222, false);
        } else {
            graphics.drawString(font, "Choisissez un carburant", left + 10, estimateY, 0x777777, false);
        }
        String wallet = "Liquide : " + MoneyFormat.format(state.cash) + (state.hasCard ? "  |  Carte : OK" : "  |  Pas de carte");
        graphics.drawString(font, wallet, left + 10, estimateY + 11, 0x555555, false);
    }

    private void renderSession(GuiGraphics graphics) {
        renderVehicle(graphics);
        PompeBlockEntity pump = Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getBlockEntity(state.pos) instanceof PompeBlockEntity p ? p : null;
        int y = top + 82;
        graphics.fill(left + 30, y, left + WIDTH - 30, y + 78, 0xFF0A0C0D);
        if (pump == null) {
            return;
        }
        int cx = left + WIDTH / 2;
        graphics.drawCenteredString(font, pump.getDispProduct() + " — " + MoneyFormat.format(pump.getDispUnitPrice()) + "/" + pump.getDispUnit(),
                cx, y + 8, 0xFFFFFF);
        graphics.pose().pushPose();
        graphics.pose().translate(cx, y + 26, 0);
        graphics.pose().scale(2, 2, 1);
        graphics.drawCenteredString(font, MoneyFormat.format(pump.getDispAmount()), 0, 0, 0xFFB52E);
        graphics.pose().popPose();
        graphics.drawCenteredString(font, String.format(Locale.FRANCE, "%.2f %s", pump.getDispUnits(), pump.getDispUnit()),
                cx, y + 52, 0xFFB52E);
        graphics.drawCenteredString(font, pump.isDispensing() ? "Distribution en cours…" : "Distribution terminée",
                cx, y + 66, pump.isDispensing() ? 0x2FBF5A : 0xAAAAAA);
        if (!state.sessionMine) {
            graphics.drawCenteredString(font, "Pompe occupée", cx, top + 174, 0xD32F2F);
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Fin de distribution : on revient à l'écran normal
        if (state.sessionActive && Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getBlockEntity(state.pos) instanceof PompeBlockEntity pump && !pump.isDispensing()) {
            PumpStatePacket before = state;
            state = new PumpStatePacket(state.pos, state.mode, state.ownerName, state.stationName, state.linked, state.products,
                    state.hasVehicle, state.vehicleName, state.plate, state.level, state.capacity, state.tankLabel,
                    state.mbPerUnit, state.cash, state.hasCard, state.turnover, false, false,
                    "Distribution terminée — voir le ticket dans le chat.", false);
            state.accepted = before.accepted;
            state.conversion = before.conversion;
            state.conversionPrice = before.conversionPrice;
            rebuildWidgets();
        }
    }

    /** Bulle ronde de carburant : couleur du carburant, nom court, prix au-dessous. */
    private final class FuelBubble extends net.minecraft.client.gui.components.AbstractButton {
        private final PumpStatePacket.Product product;
        private final int index;

        FuelBubble(int x, int y, int size, PumpStatePacket.Product product, int index) {
            super(x, y, size, size + 12, Component.literal(product.name()));
            this.product = product;
            this.index = index;
        }

        @Override
        public void onPress() {
            selected = index;
            update(state);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int size = getWidth();
            int cx = getX() + size / 2;
            int cy = getY() + size / 2;
            int r = size / 2;
            boolean chosen = selected == index;
            int color = active ? colorOf(product.name()) : 0xFFC3C8CD;
            for (int dy = -r; dy <= r; dy++) {
                int half = (int) Math.sqrt((double) r * r - dy * dy);
                if (chosen || active && isHovered()) {
                    g.fill(cx - half - 2, cy + dy, cx + half + 2, cy + dy + 1, chosen ? 0xFF111111 : 0xFF888888);
                }
                g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
            }
            String shortName = shortName(product.name());
            if (active) g.drawCenteredString(font, shortName, cx, cy - 4, 0xFFFFFF);
            else g.drawString(font, shortName, cx - font.width(shortName) / 2, cy - 4, 0x8A9097, false);
            g.drawCenteredString(font, MoneyFormat.format(product.price()), cx, getY() + size + 3, chosen ? 0x111111 : active ? 0x444444 : 0xA4AAB0);
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private static String shortName(String name) {
        String n = name.toUpperCase(Locale.ROOT);
        if (n.contains("E85") || n.contains("THANOL")) return "E85";
        if (n.contains("98")) return "98";
        if (n.contains("E10") || n.contains("95")) return "E10";
        if (n.contains("GAZOLE") || n.contains("DIESEL") || n.contains("B7")) return "B7";
        if (n.contains("LEC")) return "⚡";
        return name.length() > 4 ? name.substring(0, 4) : name;
    }

    private static int colorOf(String name) {
        return switch (shortName(name)) {
            case "E85" -> 0xFF1F6FD0;
            case "E10" -> 0xFF2E9E3F;
            case "98" -> 0xFF176B2A;
            case "B7" -> 0xFFD9A514;
            case "⚡" -> 0xFF19A7C9;
            default -> 0xFF666666;
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
