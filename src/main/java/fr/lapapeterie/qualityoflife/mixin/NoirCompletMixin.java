package fr.lapapeterie.qualityoflife.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sans lampe ni ciel, le jeu garde un fond gris, plus clair encore avec la luminosité : on l'enlève. Le plein air ne change pas, même la nuit. */
@Mixin(LightTexture.class)
abstract class NoirCompletMixin {
    @Shadow @Final private NativeImage lightPixels;

    @Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"))
    private void qol$noir(float partial, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.level.dimensionType().hasSkyLight() || mc.level.effects().forceBrightLightmap()
                || mc.player.hasEffect(MobEffects.NIGHT_VISION) || mc.player.hasEffect(MobEffects.CONDUIT_POWER)) return;
        int fond = lightPixels.getPixelRGBA(0, 0);
        for (int ciel = 0; ciel < 15; ciel++) for (int bloc = 0; bloc < 16; bloc++) {
            int c = lightPixels.getPixelRGBA(bloc, ciel), sortie = 0xFF000000;
            for (int d = 0; d < 24; d += 8) sortie |= Math.max(0, (c >> d & 255) - (fond >> d & 255) * (15 - ciel) / 15) << d;
            lightPixels.setPixelRGBA(bloc, ciel, sortie);
        }
    }
}
