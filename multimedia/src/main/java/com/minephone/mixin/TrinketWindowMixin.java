package com.minephone.mixin;

import dev.emi.trinkets.TrinketScreenManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Plus de fenêtre qui s'ouvre au survol de l'armure : les cases sont déjà toutes affichées. */
@Mixin(value = TrinketScreenManager.class, remap = false)
public class TrinketWindowMixin {
    @Inject(method = {"update", "drawActiveGroup", "drawExtraGroups"}, at = @At("HEAD"), cancellable = true)
    private static void multimedia$none(CallbackInfo ci) {
        TrinketScreenManager.removeSelections();
        ci.cancel();
    }

    @Inject(method = "isClickInsideTrinketBounds", at = @At("HEAD"), cancellable = true)
    private static void multimedia$outside(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
