package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.carburant.Carburant;
import minecrafttransportsimulator.entities.instances.AEntityVehicleE_Powered;
import minecrafttransportsimulator.entities.instances.EntityFluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chaque véhicule n'accepte que son carburant : pompes et chargeurs de MTS, jerricans, batteries et citernes embarquées. */
@Mixin(value = AEntityVehicleE_Powered.class, remap = false)
public abstract class CarburantMtsMixin {
    @Inject(method = "checkFuelTankCompatibility", at = @At("HEAD"), cancellable = true, require = 1)
    private void refuse(String fluide, CallbackInfoReturnable<AEntityVehicleE_Powered.FuelTankResult> c) {
        if (!Carburant.de((AEntityVehicleE_Powered) (Object) this).accepte(fluide)) c.setReturnValue(AEntityVehicleE_Powered.FuelTankResult.INVALID);
    }

    /** Une citerne embarquée qui alimente le véhicule ne passe pas par le contrôle ci-dessus. */
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lminecrafttransportsimulator/entities/instances/EntityFluidTank;drain(Ljava/lang/String;Ljava/lang/String;DZ)D"), require = 1)
    private double transfert(EntityFluidTank citerne, String fluide, String mod, double max, boolean pourDeVrai) {
        return citerne.getFluid().isEmpty() || Carburant.de((AEntityVehicleE_Powered) (Object) this).accepte(citerne.getFluid()) ? citerne.drain(fluide, mod, max, pourDeVrai) : 0;
    }
}
