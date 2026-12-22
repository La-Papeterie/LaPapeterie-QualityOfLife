package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.trinkets.TrinketScreenManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Survie : plus de fenêtre au survol de l'armure, les cases sont toutes affichées. Créatif : fenêtre à nos couleurs. */
@Mixin(value = TrinketScreenManager.class, remap = false)
public class TrinketWindowMixin {
    @Unique
    private static boolean multimedia$survival() {
        return TrinketScreenManager.currentScreen instanceof InventoryScreen;
    }

    @Inject(method = {"update", "drawActiveGroup", "drawExtraGroups"}, at = @At("HEAD"), cancellable = true)
    private static void multimedia$none(CallbackInfo ci) {
        if (!multimedia$survival()) return;
        TrinketScreenManager.removeSelections();
        ci.cancel();
    }

    @Inject(method = "isClickInsideTrinketBounds", at = @At("HEAD"), cancellable = true)
    private static void multimedia$outside(CallbackInfoReturnable<Boolean> cir) {
        if (multimedia$survival()) cir.setReturnValue(false);
    }

    /** L'image de la fenêtre est vide (elle encadrerait aussi les cases de survie) : fond et cases peints ici. */
    @WrapOperation(method = "drawGroup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", remap = true))
    private static void multimedia$window(GuiGraphics g, ResourceLocation tex, int x, int y, int u, int v, int w, int h, Operation<Void> op) {
        g.fill(x, y, x + w, y + h, 0xFF2F3747);
        if (h < 18 || w < 18) return;
        int cx = x + (w - 16) / 2, cy = y + (h - 16) / 2;
        g.fill(cx, cy, cx + 16, cy + 16, 0xFF141924);
    }
}
