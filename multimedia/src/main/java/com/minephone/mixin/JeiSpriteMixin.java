package com.minephone.mixin;

import com.minephone.skills.client.JeiSkin;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cases et onglets de JEI (voir {@link JeiSkin}). JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.common.gui.elements.DrawableSprite", remap = false)
public class JeiSpriteMixin {
    @Shadow @Final private Supplier<TextureAtlasSprite> spriteSupplier;
    @Shadow @Final private int width;
    @Shadow @Final private int height;

    @Inject(method = "draw(Lnet/minecraft/class_332;IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void multimedia$draw(GuiGraphics g, int x, int y, int top, int bottom, int left, int right, CallbackInfo ci) {
        if (top + bottom + left + right == 0 && JeiSkin.draw(g, spriteSupplier.get().contents().name(), x, y, width, height)) ci.cancel();
    }
}
