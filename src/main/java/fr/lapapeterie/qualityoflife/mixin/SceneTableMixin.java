package fr.lapapeterie.qualityoflife.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cinematic Interaction : pas de scène 3D pour la table de craft, le magasin s'ouvre à la place. Les autres blocs gardent la leur. */
@Pseudo
@Mixin(targets = "dev.dyslexic.cinematic.client.Settings", remap = false)
public class SceneTableMixin {
    @Inject(method = "scene", at = @At("HEAD"), cancellable = true, require = 0)
    private static void qualityoflife$table(@Coerce Object genre, CallbackInfoReturnable<Boolean> cir) {
        if (genre instanceof Enum<?> e && e.name().equals("TABLE")) cir.setReturnValue(false);
    }
}
