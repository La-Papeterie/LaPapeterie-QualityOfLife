package fr.lapapeterie.mobilier.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retire l'étiquette « Missing power » des meubles de MrCrayfish. Sans effet quand son mod n'est pas installé. */
@Pseudo
@Mixin(targets = "com.mrcrayfish.furniture.refurbished.client.gui.overlay.NodeIndicatorOverlay", remap = false)
public class SansCourantMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, require = 0)
    private void mobilier$cache(CallbackInfo ci) {
        ci.cancel();
    }
}
