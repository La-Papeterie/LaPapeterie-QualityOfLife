package com.electricity.client.mixin;

import com.electricity.client.bord.Conduite;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** À la barre d'un bateau, les touches de marche vont au volant et à la manette. */
@Mixin(KeyboardInput.class)
abstract class BarreMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void electricity$barre(boolean lent, float facteur, CallbackInfo ci) { Conduite.touches((KeyboardInput) (Object) this); }
}
