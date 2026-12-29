package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.Tableau;
import minecrafttransportsimulator.baseclasses.TransformationMatrix;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.rendering.RenderInstrument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sur le tableau de bord d'une voiture, les instruments du pack laissent la place à notre compteur. */
@Mixin(value = RenderInstrument.class, remap = false)
public abstract class InstrumentTableauMixin {
    @Inject(method = "drawInstrument", at = @At("HEAD"), cancellable = true, require = 1)
    private static void remplace(AEntityE_Interactable<?> entity, TransformationMatrix transform, int slot, boolean onGUI, boolean blendingEnabled, float partialTicks, CallbackInfo c) {
        if (!onGUI && Tableau.cache(entity, slot)) c.cancel();
    }
}
