package com.electricity.client.mixin;

import com.electricity.client.bord.Conduite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.GameRenderer;

/** À la barre, on vise depuis la caméra du poste et non depuis les yeux du joueur. */
@Mixin(value = GameRenderer.class, priority = 2000)
abstract class ViseeBarreMixin {
    @Inject(method = "pick", at = @At("TAIL"))
    private void electricity$vise(float pt, CallbackInfo ci) { Conduite.vise(); }
}
