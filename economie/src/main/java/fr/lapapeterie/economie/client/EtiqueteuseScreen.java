package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.network.ShopActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Réglage du prix de l'étiqueteuse. */
public class EtiqueteuseScreen extends Screen {
    private final long price;
    private EditBox box;

    private EtiqueteuseScreen(long price) {
        super(Component.literal("Étiqueteuse"));
        this.price = price;
    }

    public static void open(long price) {
        Minecraft.getInstance().setScreen(new EtiqueteuseScreen(price));
    }

    @Override
    protected void init() {
        int x = width / 2 - 80;
        int y = height / 2 - 20;
        box = new EditBox(font, x, y, 100, 18, Component.literal("Prix"));
        box.setMaxLength(10);
        box.setValue(price > 0 ? MoneyFormat.format(price).replace(" €", "").replace("€", "").trim() : "");
        box.setHint(Component.literal("Prix unitaire €"));
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.literal("OK"), b -> save()).bounds(x + 104, y - 1, 56, 20).build());
    }

    private void save() {
        long cents = box.getValue().isBlank() ? 0 : MoneyFormat.parse(box.getValue());
        if (cents >= 0) {
            ModNetwork.sendToServer(new ShopActionPacket(BlockPos.ZERO, ShopActionPacket.Action.LABEL_PRICE, "", cents));
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, "Prix des articles à étiqueter (0 = retirer les étiquettes)", width / 2, height / 2 - 40, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }
}
