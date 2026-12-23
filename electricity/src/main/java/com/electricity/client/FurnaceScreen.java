package com.electricity.client;

import com.electricity.block.FurnaceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class FurnaceScreen extends AbstractContainerScreen<FurnaceMenu> {
    FurnaceScreen(FurnaceMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        Paint.image(g, "oven", leftPos, topPos, imageWidth, imageHeight, 0xFFFFFFFF);
        // Résistance : rougit pendant la cuisson, et se remplit avec l'avancement.
        boolean hot = menu.data.get(2) > 0;
        float p = menu.data.get(0) / 1000F, beat = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 260.0);
        Paint.round(g, leftPos + 69, topPos + 41, 36, 4, 2, 0xFF3A3F48);
        if (p > 0) Paint.round(g, leftPos + 69, topPos + 41, Math.max(4, 36 * p), 4, 2, hot ? 0xFF000000 | (int) (255 * beat) << 16 | (int) (96 * beat) << 8 | 20 : 0xFF7A6A60);
        String s = I18n.get("gui.electricity.oven", menu.data.get(1), menu.data.get(2));
        Paint.text(g, s, leftPos + 88, topPos + 62, 0.85F, menu.data.get(1) < 160 ? 0xFFFF6A5A : 0xFF7FD4FF, 1);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        Paint.text(g, title.getString(), 8, 4.5F, 0.95F, 0xFF25282E, 0);
        Paint.text(g, playerInventoryTitle.getString(), 8, 75.5F, 0.8F, 0xFF3B3F47, 0);
    }
}
