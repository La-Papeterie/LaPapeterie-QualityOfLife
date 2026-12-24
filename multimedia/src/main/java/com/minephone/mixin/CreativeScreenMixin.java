package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.CreativeSkin;
import com.minephone.skills.client.TrinketHome;
import fr.lapapeterie.qualityoflife.Onglet;
import fr.lapapeterie.qualityoflife.client.OngletVue;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
        CreativeSkin.title(g, multimedia$ours() ? OngletVue.titre() : t.getString(), x, y);
        return 0;
    }

    // ------------------------------------------------------------------ onglet Quality of Life : catégories à gauche

    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;

    @Unique
    private static boolean multimedia$ours() {
        return selectedTab != null && selectedTab == Onglet.ONGLET;
    }

    @Unique
    private void multimedia$fill() {
        if (!multimedia$ours()) return;
        menu.items.clear();
        menu.items.addAll(OngletVue.objets());
        menu.scrollTo(scrollOffs);
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void multimedia$open(CallbackInfo ci) {
        multimedia$fill();
    }

    @Inject(method = "refreshCurrentTabContents", at = @At("TAIL"))
    private void multimedia$refresh(CallbackInfo ci) {
        multimedia$fill();
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void multimedia$pages(GuiGraphics g, float pt, int mx, int my, CallbackInfo ci) {
        if (multimedia$ours()) OngletVue.dessine(g, leftPos, topPos, mx, my);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void multimedia$tip(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (multimedia$ours() && menu.getCarried().isEmpty()) OngletVue.bulle(g, leftPos, topPos, mx, my);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void multimedia$click(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
        if (!multimedia$ours() || !OngletVue.clic(mx, my, leftPos, topPos)) return;
        scrollOffs = 0;
        multimedia$fill();
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void multimedia$scroll(double mx, double my, double d, CallbackInfoReturnable<Boolean> cir) {
        if (multimedia$ours() && OngletVue.roule(mx, my, d, leftPos, topPos)) cir.setReturnValue(true);
    }

    /** Relâcher sur une catégorie n'est pas « hors de l'inventaire » : cela jetterait l'objet tenu. */
    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void multimedia$release(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
        if (multimedia$ours() && OngletVue.dessus(mx, my, leftPos, topPos)) cir.setReturnValue(true);
    }
}
