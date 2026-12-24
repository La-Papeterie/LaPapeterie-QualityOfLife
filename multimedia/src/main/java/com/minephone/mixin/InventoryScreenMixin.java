package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.BoutonRetour;
import com.minephone.skills.client.InventorySkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventaire du joueur redessiné et redisposé (voir {@link InventorySkin}). Le magasin « Quality » remplace le livre de recettes. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends EffectRenderingInventoryScreen<InventoryMenu> {
    @Shadow @Final private RecipeBookComponent recipeBookComponent;

    private InventoryScreenMixin(InventoryMenu m, Inventory i, Component t) {
        super(m, i, t);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void multimedia$size(CallbackInfo ci) {
        imageWidth = InventorySkin.WIDTH;
        imageHeight = InventorySkin.HEIGHT;
        InventorySkin.layout(menu);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void multimedia$place(CallbackInfo ci) {
        if (minecraft.gameMode.hasInfiniteItems()) return; // Minecraft a ouvert l'inventaire créatif à la place
        if (recipeBookComponent.isVisible()) recipeBookComponent.toggleVisibility();
        leftPos = InventorySkin.left(width, imageWidth);
        addRenderableWidget(new BoutonRetour(leftPos + (imageWidth - BoutonRetour.LARGE) / 2, topPos + imageHeight + 6, "Ouvrir le magasin"));
    }

    /** Bouton du livre de recettes : il n'est pas ajouté. */
    @WrapOperation(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;addRenderableWidget(Lnet/minecraft/client/gui/components/events/GuiEventListener;)Lnet/minecraft/client/gui/components/events/GuiEventListener;"), require = 0)
    private GuiEventListener multimedia$book(InventoryScreen self, GuiEventListener button, Operation<GuiEventListener> op) {
        return button;
    }

    /** À chaque image : Trinkets recrée ses cases quand l'équipement change. */
    @Inject(method = "render", at = @At("HEAD"))
    private void multimedia$slots(CallbackInfo ci) {
        InventorySkin.layout(menu);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void multimedia$back(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op) {
        if (tex.equals(INVENTORY_LOCATION)) InventorySkin.background(g, x, y, menu);
        else op.call(g, tex, x, y, u, v, w, h);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIFFLnet/minecraft/world/entity/LivingEntity;)V"), require = 0)
    private void multimedia$player(GuiGraphics g, int x, int y, int s, float dx, float dy, LivingEntity e, Operation<Void> op) {
        InventorySkin.card(g, leftPos, topPos, imageHeight, x - dx, y - 50 - dy);
    }

    /** Titre « Fabrication » : redessiné par InventorySkin. */
    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), require = 0)
    private int multimedia$label(GuiGraphics g, Font f, Component t, int x, int y, int c, boolean shadow, Operation<Integer> op) {
        return 0;
    }

    /** Un clic sur la carte du personnage n'est pas « hors de l'inventaire » : il jetterait l'objet tenu. */
    @ModifyReturnValue(method = "hasClickedOutside", at = @At("RETURN"), require = 0)
    private boolean multimedia$outside(boolean out, double mx, double my, int left, int top, int button) {
        return out && !InventorySkin.onCard(mx, my, left, top, imageHeight);
    }
}
