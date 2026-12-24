package com.electricity.compat.mixin;

import com.electricity.bord.Navire;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.valkyrienskies.core.api.ships.PhysShip;

/** Eureka freine tout vaisseau sans pilote assis : pas celui que nos moteurs font avancer. Il garde son redressement et ses flotteurs. */
@Pseudo
@Mixin(targets = "org.valkyrienskies.eureka.ship.StabilizeKt", remap = false)
abstract class EurekaStabiliseMixin {
    @ModifyVariable(method = "stabilize", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static boolean electricity$avance(boolean freine, PhysShip navire, Vector3dc omega, Vector3dc vitesse, PhysShip forces, boolean lineaire, boolean lacet) { return freine && !Navire.pilote(navire.getId()); }

    @ModifyVariable(method = "stabilize", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private static boolean electricity$tourne(boolean freine, PhysShip navire, Vector3dc omega, Vector3dc vitesse, PhysShip forces, boolean lineaire, boolean lacet) { return freine && !Navire.pilote(navire.getId()); }
}
