package com.minephone.mixin;

import com.cinematv.entity.SeatEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Un joueur inconscient : les monstres le laissent, et il ne pousse pas celui qui le porte. */
@Mixin(LivingEntity.class)
public class InconscientMixin {
    @Inject(method = "canBeSeenAsEnemy", at = @At("RETURN"), cancellable = true)
    private void multimedia$ignore(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && (Object) this instanceof ServerPlayer p && com.minephone.sante.ServerSante.inconscient(p)) cir.setReturnValue(false);
    }

    @Inject(method = "isPushable", at = @At("RETURN"), cancellable = true)
    private void multimedia$immobile(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && ((LivingEntity) (Object) this).getVehicle() instanceof SeatEntity s && s.style() == SeatEntity.INCONSCIENT) cir.setReturnValue(false);
    }
}
