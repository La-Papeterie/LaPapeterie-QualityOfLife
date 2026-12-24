package fr.lapapeterie.mobilier.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.mobilier.client.AccueilVue;
import fr.lapapeterie.mobilier.client.AtelierVue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** À l'établi : objectif plus long, et pas de main ni d'objet tenu devant la caméra. */
@Mixin(GameRenderer.class)
public class AtelierEcranMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double mobilier$objectif(double fov) {
        return AccueilVue.actif() ? 62 : AtelierVue.objectif(fov);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void mobilier$main(PoseStack pose, Camera c, float pt, CallbackInfo ci) {
        if (AtelierVue.actif() || AccueilVue.actif()) ci.cancel();
    }
}
