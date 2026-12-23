package com.electricity.compat.mixin;

import com.electricity.compat.ClubLights;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Relève les faisceaux au moment où ils sont dessinés : couleur, force et point d'impact. */
@Pseudo
@Mixin(targets = "com.cinematv.client.Fx", remap = false)
abstract class FxMixin {
    @Shadow(remap = false) private static double baseX, baseY, baseZ;
    @Shadow(remap = false) @Final private static Vector3f V0, V1;
    @Shadow(remap = false) public static boolean lastHit;

    @Inject(method = "cone", at = @At("HEAD"), require = 0)
    private static void electricity$cone(VertexConsumer vc, PoseStack pose, float ox, float oy, float oz, float dx, float dy, float dz, float len, float r0, float r1, int rgb, float a0, int segments, CallbackInfo ci) { ClubLights.beam(rgb, a0, r0, r1); }

    @Inject(method = "ray", at = @At("HEAD"), require = 0)
    private static void electricity$ray(VertexConsumer vc, PoseStack pose, float ox, float oy, float oz, float dx, float dy, float dz, float len, float width, int rgb, float a, CallbackInfoReturnable<Float> ci) { ClubLights.beam(rgb, a, width, width); }

    @Inject(method = "clip", at = @At("RETURN"), require = 0)
    private static void electricity$clip(PoseStack pose, float ox, float oy, float oz, float dx, float dy, float dz, float len, CallbackInfoReturnable<Float> ci) {
        if (lastHit) ClubLights.hit(baseX + V0.x, baseY + V0.y, baseZ + V0.z, V1.x, V1.y, V1.z, ci.getReturnValueF(), len);
        else ClubLights.miss();
    }
}
