package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.Compteur;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.guis.components.GUIComponentInstrument;
import minecrafttransportsimulator.guis.instances.GUIHUD;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Au volant d'une voiture, l'affichage de MTS laisse la place à notre compteur. Ses autres textes (état, touches du véhicule) restent. */
@Mixin(value = GUIHUD.class, remap = false)
public abstract class CompteurMtsMixin {
    @Shadow @Final private EntityVehicleF_Physics vehicle;
    @Shadow @Final private PartSeat seat;
    @Shadow @Final private List<GUIComponentInstrument> instruments;

    @Inject(method = "setStates", at = @At("TAIL"), require = 1)
    private void cacheCompteurs(CallbackInfo c) {
        if (Compteur.remplace(vehicle, seat)) for (GUIComponentInstrument i : instruments) i.visible = false;
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true, require = 1)
    private void cacheFond(CallbackInfoReturnable<Boolean> c) {
        if (Compteur.remplace(vehicle, seat)) c.setReturnValue(false);
    }
}
