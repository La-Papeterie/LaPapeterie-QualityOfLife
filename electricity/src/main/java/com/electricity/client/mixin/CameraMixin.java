package com.electricity.client.mixin;

import com.electricity.client.bord.Conduite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Shadow;

/** Caméra au poste de pilotage d'un bateau. Priorité haute : après Valkyrien Skies, qui place la sienne. */
@Mixin(value = Camera.class, priority = 2000)
abstract class CameraMixin {
    @Shadow private Vec3 position;
    @Shadow protected abstract void setPosition(Vec3 p);

    @Inject(method = "setup", at = @At("TAIL"))
    private void electricity$poste(BlockGetter l, Entity e, boolean loin, boolean miroir, float pt, CallbackInfo ci) {
        Vec3 p = Conduite.camera(position);
        if (p != null) setPosition(p);
    }
}
