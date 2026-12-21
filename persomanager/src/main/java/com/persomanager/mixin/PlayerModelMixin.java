package com.persomanager.mixin;

import com.persomanager.client.Morph;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Repère les couches extérieures du skin (veste, manches, pantalon). */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void persomanager$tag(ModelPart root, boolean slim, CallbackInfo ci) { Morph.tag((PlayerModel<?>) (Object) this); }
}
