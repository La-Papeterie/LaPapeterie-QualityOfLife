package com.minephone.mixin;

import com.minephone.skills.client.GymAnim;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses de sport (tapis, sac, tractions, banc, haltères), fondues avec la pose normale. Le détail est dans {@link GymAnim}. */
@Mixin(PlayerModel.class)
public class PlayerModelGymMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void multimedia$gym(LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        if (!GymAnim.apply(m, e, age) && !com.minephone.client.FaceTime.pose(m, e) && !fr.lapapeterie.vehicules.client.DeuxRoues.pose(m, e)) return;
        m.rightSleeve.copyFrom(m.rightArm); // le pli du coude et du genou suit
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
        m.jacket.copyFrom(m.body);
        m.hat.copyFrom(m.head);
    }
}
