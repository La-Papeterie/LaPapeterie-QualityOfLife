package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.client.AccueilVue;
import fr.lapapeterie.mobilier.client.AtelierVue;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pas de barre de vie ni de viseur par-dessus l'établi. */
@Mixin(value = Gui.class, priority = 500)
public class AtelierHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mobilier$cache(GuiGraphics g, float pt, CallbackInfo ci) {
        if (AtelierVue.actif() || AccueilVue.actif()) ci.cancel();
    }
}
