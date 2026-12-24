package com.electricity.client.mixin;

import com.electricity.client.bord.Conduite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;

@Mixin(HumanoidModel.class)
abstract class PosePiloteMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void electricity$pilote(LivingEntity j, float a, float b, float c, float d, float e, CallbackInfo ci) { if (j instanceof net.minecraft.world.entity.player.Player) Conduite.pose((HumanoidModel<?>) (Object) this, j); }
}
