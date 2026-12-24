package com.minephone.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inconscient ou menotté, on ne se relève pas avec Maj, ni d'un lit ni d'un véhicule. */
@Mixin(Player.class)
public class InconscientPlayerMixin {
    @Inject(method = "wantsToStopRiding", at = @At("RETURN"), cancellable = true)
    private void multimedia$reste(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && (Object) this instanceof ServerPlayer p && (com.minephone.sante.ServerSante.inconscient(p) || com.minephone.justice.ServerJustice.menotte(p))) cir.setReturnValue(false);
    }
}
