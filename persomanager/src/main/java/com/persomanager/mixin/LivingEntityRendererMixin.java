package com.persomanager.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.persomanager.client.Morph;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Délimite le rendu d'un personnage : la forme de son corps n'est appliquée que pendant ce temps. */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void persomanager$begin(LivingEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) { Morph.begin(e); }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void persomanager$end(LivingEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) { Morph.end(e); }
}
