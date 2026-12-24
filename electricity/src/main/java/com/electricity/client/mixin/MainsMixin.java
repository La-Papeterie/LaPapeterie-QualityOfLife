package com.electricity.client.mixin;

import com.electricity.client.bord.Conduite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;

/** À la barre, les deux mains sont sur les commandes ({@link Conduite}) : celles du jeu ne se dessinent pas. */
@Mixin(ItemInHandRenderer.class)
abstract class MainsMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void electricity$mains(float pt, PoseStack m, MultiBufferSource.BufferSource b, LocalPlayer j, int light, CallbackInfo ci) { if (Conduite.active()) ci.cancel(); }
}
