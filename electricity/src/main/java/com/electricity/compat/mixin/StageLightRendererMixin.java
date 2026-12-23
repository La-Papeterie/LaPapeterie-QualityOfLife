package com.electricity.compat.mixin;

import com.cinematv.block.StageLightBlockEntity;
import com.electricity.compat.ClubLights;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Projecteur de scène : tache de lumière à l'arrivée de son faisceau. */
@Pseudo
@Mixin(targets = "com.cinematv.client.StageLightRenderer", remap = false)
abstract class StageLightRendererMixin {
    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void electricity$stage(StageLightBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) { ClubLights.stage(be); }
}
