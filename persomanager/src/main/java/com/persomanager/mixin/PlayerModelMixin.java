package com.persomanager.mixin;

import com.persomanager.client.Morph;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Repère les couches extérieures du skin (veste, manches, pantalon) et termine la pose (coudes et genoux).
 * Priorité basse = appliqué en premier : sport, téléphone et emotes se posent ensuite par-dessus.
 */
@Mixin(value = PlayerModel.class, priority = 800)
public class PlayerModelMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void persomanager$tag(ModelPart root, boolean slim, CallbackInfo ci) { Morph.tag((PlayerModel<?>) (Object) this); }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void persomanager$animate(net.minecraft.world.entity.LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        com.persomanager.client.PlayerAnim.finish((PlayerModel<?>) (Object) this, e);
    }

    /** Bras fins : le modèle place la main lui-même, sans passer par HumanoidModel. */
    @Inject(method = "translateToHand", at = @At("TAIL"))
    private void persomanager$hand(net.minecraft.world.entity.HumanoidArm side, com.mojang.blaze3d.vertex.PoseStack ps, CallbackInfo ci) {
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        com.persomanager.client.Joints.hand(side == net.minecraft.world.entity.HumanoidArm.LEFT ? m.leftArm : m.rightArm, ps);
    }
}
