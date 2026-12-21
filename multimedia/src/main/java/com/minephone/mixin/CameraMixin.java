package com.minephone.mixin;

import com.minephone.client.FaceTime;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FaceTime : la caméra est au bout du bras. Priorité haute pour passer après les mods de vue à la troisième personne. */
@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void multimedia$facetime(BlockGetter level, Entity e, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        double[] l = FaceTime.lens(e, pt);
        if (l == null) return;
        setRotation((float) l[3], (float) l[4]);
        setPosition(l[0], l[1], l[2]);
    }
}
