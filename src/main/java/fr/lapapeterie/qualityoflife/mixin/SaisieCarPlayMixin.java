package fr.lapapeterie.qualityoflife.mixin;

import com.minephone.client.CarPlay;
import mcinterface1201.InterfaceInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MTS lit le clavier lui-même, écran ouvert ou non. Quand on écrit dans CarPlay, il ne voit plus aucune touche : pied levé, volant droit. */
@Mixin(value = InterfaceInput.class, remap = false)
public abstract class SaisieCarPlayMixin {
    @Inject(method = "isKeyPressed", at = @At("HEAD"), cancellable = true, require = 1)
    private void saisie(int touche, CallbackInfoReturnable<Boolean> c) {
        if (CarPlay.ecrit()) c.setReturnValue(false);
    }
}
