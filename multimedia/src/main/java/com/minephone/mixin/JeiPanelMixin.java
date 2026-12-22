package com.minephone.mixin;

import com.minephone.skills.client.JeiSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fonds, boutons, recherche et défilement de JEI (voir {@link JeiSkin}). JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.common.gui.elements.DrawableNineSliceTexture", remap = false)
public class JeiPanelMixin {
    @Shadow @Final private ResourceLocation location;

    @Inject(method = "draw(Lnet/minecraft/class_332;IIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void multimedia$draw(GuiGraphics g, int x, int y, int w, int h, CallbackInfo ci) {
        if (JeiSkin.draw(g, location, x, y, w, h)) ci.cancel();
    }
}
