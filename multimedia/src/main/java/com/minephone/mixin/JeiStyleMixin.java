package com.minephone.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** La liste a toujours sa carte, même si l'option « fond » de JEI est sur « aucun » (le réglage d'origine). JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.common.config.IngredientGridBackgroundStyle", remap = false)
public class JeiStyleMixin {
    @Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true, require = 0)
    private void multimedia$card(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
