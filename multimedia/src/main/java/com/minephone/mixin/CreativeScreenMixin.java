package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.CreativeSkin;
import com.minephone.skills.client.TrinketHome;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventaire créatif au style des menus (voir {@link CreativeSkin}). */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeScreenMixin extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    private CreativeScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu m, Inventory i, Component t) {
        super(m, i, t);
    }

    /** L'inventaire de survie déplace les cases de Trinkets, dont celles du créatif partent. */
    @Inject(method = "selectTab", at = @At("HEAD"))
    private void multimedia$home(CallbackInfo ci) {
        for (Slot s : minecraft.player.inventoryMenu.slots) if (s instanceof TrinketHome t) t.multimedia$home();
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void multimedia$back(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op) {
        if (w == 12 && h == 15) CreativeSkin.scroller(g, x, y, u == 232);
        else if (tex.getPath().contains("creative_inventory/tab_")) CreativeSkin.background(g, x, y, w, h, tex.getPath(), menu);
        else op.call(g, tex, x, y, u, v, w, h);
    }

    @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void multimedia$tab(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op) {
        CreativeSkin.tab(g, x, y, v);
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), require = 0)
    private int multimedia$title(GuiGraphics g, Font f, Component t, int x, int y, int c, boolean shadow, Operation<Integer> op) {
        CreativeSkin.title(g, t.getString(), x, y);
        return 0;
    }
}
