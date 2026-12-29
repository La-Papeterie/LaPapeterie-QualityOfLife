package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.mts.Voisins;
import minecrafttransportsimulator.baseclasses.VehicleGroundDeviceCollection;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Encadre la recherche du sol d'un véhicule, voir {@link Voisins}. */
@Mixin(value = VehicleGroundDeviceCollection.class, remap = false)
public abstract class SolMtsMixin {
    @Shadow @Final private EntityVehicleF_Physics vehicle;

    @Inject(method = "updateCollisions", at = @At("HEAD"))
    private void qol$debut(boolean chenilles, CallbackInfo c) {
        Voisins.debut(vehicle);
    }

    @Inject(method = "updateCollisions", at = @At("RETURN"))
    private void qol$fin(boolean chenilles, CallbackInfo c) {
        Voisins.fin();
    }
}
