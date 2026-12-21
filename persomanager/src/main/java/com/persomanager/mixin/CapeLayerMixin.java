package com.persomanager.mixin;

import com.persomanager.client.Morph;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** La cape recule quand le dos ou les fessiers prennent du volume. */
@Mixin(CapeLayer.class)
public class CapeLayerMixin {
    @ModifyArg(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0), index = 2, require = 0)
    private float persomanager$back(float z) { return z + Morph.behind(0.8f); }
}
