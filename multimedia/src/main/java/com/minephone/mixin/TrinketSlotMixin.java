package com.minephone.mixin;

import dev.emi.trinkets.SurvivalTrinketSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Les cases de Trinkets sont toujours visibles dans la carte « tenue » (deux noms : développement et jeu). */
@Mixin(value = SurvivalTrinketSlot.class, remap = false)
public class TrinketSlotMixin {
    @Inject(method = {"isActive", "method_7682"}, at = @At("HEAD"), cancellable = true)
    private void multimedia$shown(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
