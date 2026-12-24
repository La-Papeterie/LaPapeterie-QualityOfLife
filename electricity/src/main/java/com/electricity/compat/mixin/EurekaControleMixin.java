package com.electricity.compat.mixin;

import com.electricity.bord.Navire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.world.PhysLevel;

/** Barre d'Eureka : tant que notre bord est allumé, ses touches commandent nos moteurs au lieu de pousser directement le bateau. */
@Pseudo
@Mixin(targets = "org.valkyrienskies.eureka.ship.EurekaShipControl", remap = false)
abstract class EurekaControleMixin {
    @Shadow private int helms;
    @Shadow private int floaters;

    /** Sur un vaisseau sans barre, Eureka remet à chaque calcul la traînée du jeu, qui plafonne un bateau à 16 km/h. */
    @Inject(method = "physTick", at = @At("RETURN"), require = 0)
    private void electricity$trainee(PhysShip navire, PhysLevel monde, CallbackInfo ci) {
        if (Navire.suivi(navire.getId())) navire.setDoFluidDrag(false);
        double notre = Navire.facteur(navire.getId());
        if (!Double.isNaN(notre)) navire.setBuoyantFactor(notre);
        // Sans barre d'Eureka à bord, Eureka oublie ses flotteurs : le bateau coulait. Même calcul que le sien (3333 = 50000 / 15).
        else if (helms < 1 && floaters > 0) navire.setBuoyantFactor(1 + floaters * Math.min(3333 / navire.getMass(), 1));
    }

    @Inject(method = "applyPlayerControl", at = @At("HEAD"), cancellable = true, require = 0)
    private void electricity$pilote(@Coerce Object touches, PhysShip navire, double force, CallbackInfo ci) {
        if (Navire.pilote(navire.getId())) ci.cancel();
    }
}
