package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.ClientEvents;
import mcinterface1201.InterfaceInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Devant un véhicule, MTS bloque l'usage des objets ordinaires : pas celui de nos clés. */
@Mixin(value = InterfaceInput.class, remap = false)
public abstract class CleEnMainMixin {
    @Inject(method = "onIVInteractionKeyMapping", at = @At("HEAD"), cancellable = true, require = 1)
    private static void cle(boolean isUseItem, CallbackInfoReturnable<Boolean> c) {
        if (isUseItem && ClientEvents.cle()) c.setReturnValue(false);
    }
}
