package com.electricity.compat.mixin;

import com.electricity.compat.PhoneClient;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Icône de notre appli : les autres viennent d'une planche du téléphone. */
@Pseudo
@Mixin(targets = "com.minephone.client.gui.Apps", remap = false)
abstract class AppsMixin {
    @Inject(method = "drawIcon", at = @At("HEAD"), cancellable = true, require = 0)
    private static void electricity$icon(GuiGraphics g, String id, int x, int y, int s, CallbackInfo ci) {
        if (PhoneClient.icon(g, id, x, y, s)) ci.cancel();
    }
}
