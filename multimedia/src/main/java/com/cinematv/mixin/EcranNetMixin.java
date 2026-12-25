package com.cinematv.mixin;

import com.cinematv.client.EcranNet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Priorité haute : appliqué en dernier, donc exécuté après les agrandisseurs d'image, qui finissent eux aussi à la fin de cette méthode. */
@Mixin(value = GameRenderer.class, priority = 2000)
abstract class EcranNetMixin {
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void cinematv$ecrans(float partial, long time, PoseStack pose, CallbackInfo ci) { EcranNet.dessine(); }
}
