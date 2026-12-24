package com.minephone.mixin;

import com.minephone.skills.client.ClientSkills;
import com.minephone.skills.client.GymAnim;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sur une machine, le corps reste face à l'appareil (la souris ne tourne que la tête) ; au banc, il s'allonge sur le dos. */
@Mixin(LivingEntityRenderer.class)
public class LivingRendererGymMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void multimedia$gym(LivingEntity e, PoseStack pose, float age, float bodyYaw, float pt, CallbackInfo ci) {
        if (e.getVehicle() instanceof com.cinematv.entity.SeatEntity s && s.lying()) { // lit, canapé : l'entité est sous la tête
            float k = s.lying(pt);
            boolean side = s.style() == com.cinematv.entity.SeatEntity.SIDE;
            pose.mulPose(Axis.YP.rotationDegrees(bodyYaw - net.minecraft.util.Mth.rotLerp(pt, s.yRotO, s.getYRot())));
            pose.translate(0, 0.75 + (0.625 + (side ? 0.24 : 0.13)) * k, -1.5 * k);
            pose.mulPose(Axis.XP.rotationDegrees(90 * k));
            pose.mulPose(Axis.YP.rotationDegrees(side ? 90 * k : s.style() == com.cinematv.entity.SeatEntity.BELLY ? 180 * k : 0));
            return;
        }
        ClientSkills.Gym g = ClientSkills.GYM.get(e.getUUID());
        if (g == null) {
            ClientSkills.Ended end = ClientSkills.ENDED.get(e.getUUID());
            if (end == null || System.currentTimeMillis() - end.at() > 1000) return;
            g = end.gym();
        }
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw - g.yaw));
        float w = GymAnim.lying(e);
        if (w <= 0) return;
        pose.translate(0, 0.14 * w, 0); // le dos repose sur le coussin
        pose.mulPose(Axis.XP.rotationDegrees(90 * w));
    }
}
