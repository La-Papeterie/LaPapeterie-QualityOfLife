package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.minephone.skills.client.CreativeSkin;
import com.minephone.skills.client.InventorySkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventaire créatif redessiné et redisposé (voir {@link CreativeSkin}). */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeScreenMixin extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;
    @Shadow private boolean scrolling;

    private CreativeScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu m, Inventory i, Component t) {
        super(m, i, t);
    }

    private static boolean multimedia$own() {
        return selectedTab.getType() == CreativeModeTab.Type.INVENTORY;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void multimedia$size(CallbackInfo ci) {
        imageWidth = CreativeSkin.WIDTH;
        imageHeight = CreativeSkin.HEIGHT;
    }

    /** Avant que Minecraft et les autres mods posent leurs éléments : ils partent tous de leftPos. */
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/EffectRenderingInventoryScreen;init()V", shift = At.Shift.AFTER))
    private void multimedia$place(CallbackInfo ci) {
        leftPos = InventorySkin.left(width, imageWidth);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void multimedia$slots(CallbackInfo ci) {
        CreativeSkin.layout(menu, multimedia$own());
        int page = 0;
        for (var c : children())
            if (c instanceof AbstractWidget w && w.getClass().getName().startsWith("net.fabricmc.fabric.impl.client.itemgroup"))
                w.setPosition(leftPos + CreativeSkin.pageX(page++), topPos + CreativeSkin.PAGE_Y);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void multimedia$back(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op) {
        if (w == 12 && h == 15) CreativeSkin.scroller(g, leftPos, topPos, scrollOffs, u == 232);
        else if (tex.getPath().contains("creative_inventory/tab_")) CreativeSkin.background(g, x, y, tex.getPath(), menu);
        else op.call(g, tex, x, y, u, v, w, h);
    }

    /** Minecraft dessine les onglets fermés avant le panneau, qui les couvrirait : ils passent après. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;renderTabButton(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/CreativeModeTab;)V"), require = 0)
    private void multimedia$order(CreativeModeInventoryScreen self, GuiGraphics g, CreativeModeTab tab, Operation<Void> op) {
        if (tab != selectedTab) return;
        for (CreativeModeTab t : net.minecraft.world.item.CreativeModeTabs.tabs()) op.call(self, g, t);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIFFLnet/minecraft/world/entity/LivingEntity;)V"), require = 0)
    private void multimedia$player(GuiGraphics g, int x, int y, int s, float dx, float dy, LivingEntity e, Operation<Void> op) {
        InventorySkin.card(g, leftPos, topPos, imageHeight, x - dx, y - 30 - dy);
    }

    @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void multimedia$tab(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op, @Local(argsOnly = true) CreativeModeTab t) {
        CreativeSkin.tab(g, leftPos + CreativeSkin.tabX(t), topPos + CreativeSkin.tabY(t), t == selectedTab);
    }

    @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItem(Lnet/minecraft/world/item/ItemStack;II)V"), require = 0)
    private void multimedia$icon(GuiGraphics g, ItemStack i, int x, int y, Operation<Void> op, @Local(argsOnly = true) CreativeModeTab t) {
        op.call(g, i, leftPos + CreativeSkin.tabX(t) + 1, topPos + CreativeSkin.tabY(t) + 1);
    }

    @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"), require = 0)
    private void multimedia$count(GuiGraphics g, Font f, ItemStack i, int x, int y, Operation<Void> op, @Local(argsOnly = true) CreativeModeTab t) {
        op.call(g, f, i, leftPos + CreativeSkin.tabX(t) + 1, topPos + CreativeSkin.tabY(t) + 1);
    }

    // Minecraft teste (x, y, 26, 32) au clic et (x + 3, y + 3, 21, 27) au survol : les deux couvrent la pastille, puis on resserre.
    @ModifyReturnValue(method = "getTabX", at = @At("RETURN"))
    private int multimedia$tabX(int x, CreativeModeTab t) {
        return CreativeSkin.tabX(t) - 3;
    }

    @ModifyReturnValue(method = "getTabY", at = @At("RETURN"))
    private int multimedia$tabY(int y, CreativeModeTab t) {
        return CreativeSkin.tabY(t) - 3;
    }

    @ModifyReturnValue(method = "checkTabClicked", at = @At("RETURN"))
    private boolean multimedia$tabClick(boolean in, CreativeModeTab t, double x, double y) {
        return in && CreativeSkin.onTab(t, x, y);
    }

    @WrapOperation(method = "checkTabHovering", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;isHovering(IIIIDD)Z"))
    private boolean multimedia$tabHover(CreativeModeInventoryScreen self, int x, int y, int w, int h, double mx, double my, Operation<Boolean> op, @Local(argsOnly = true) CreativeModeTab t) {
        return op.call(self, x, y, w, h, mx, my) && CreativeSkin.onTab(t, mx - leftPos, my - topPos);
    }

    @Inject(method = "insideScrollbar", at = @At("HEAD"), cancellable = true)
    private void multimedia$bar(double x, double y, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(CreativeSkin.onScroll(x, y, leftPos, topPos));
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void multimedia$drag(double x, double y, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (!scrolling) return;
        scrollOffs = CreativeSkin.scroll(y, topPos);
        menu.scrollTo(scrollOffs);
        cir.setReturnValue(true);
    }

    @ModifyReturnValue(method = "hasClickedOutside", at = @At("RETURN"), require = 0)
    private boolean multimedia$outside(boolean out, double mx, double my, int left, int top, int button) {
        return out && !(multimedia$own() && InventorySkin.onCard(mx, my, left, top, imageHeight));
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), require = 0)
    private int multimedia$title(GuiGraphics g, Font f, Component t, int x, int y, int c, boolean shadow, Operation<Integer> op) {
        CreativeSkin.title(g, t.getString(), x, y);
        return 0;
    }
}
