package com.persomanager.mixin;

import com.persomanager.client.Morph;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Les élytres reculent quand le dos ou les fessiers prennent du volume. */
@Mixin(ElytraLayer.class)
public class ElytraLayerMixin {
    @ModifyArg(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0), index = 2, require = 0)
    private float persomanager$back(float z) { return z + Morph.behind(2.5f); }
}
