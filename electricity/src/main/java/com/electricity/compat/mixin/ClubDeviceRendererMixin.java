package com.electricity.compat.mixin;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.electricity.client.LightPass;
import com.electricity.compat.ClubLights;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stroboscopes, néons, bar et dalles : leur lumière colore ce qui les entoure. */
@Pseudo
@Mixin(targets = "com.cinematv.client.ClubDeviceRenderer", remap = false)
abstract class ClubDeviceRendererMixin {
    @Inject(method = "renderDevice", at = @At("TAIL"), require = 0)
    private void electricity$device(ClubDeviceBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) { ClubLights.device(be); }

    /** Les taches peintes sur les murs autour d'un néon feraient double emploi. */
    @Inject(method = "neonGlow", at = @At("HEAD"), cancellable = true, require = 0)
    private static void electricity$glow(ClubDeviceBlockEntity be, int color, boolean hanging, Direction facing, long now, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) { if (LightPass.works()) ci.cancel(); }
}
