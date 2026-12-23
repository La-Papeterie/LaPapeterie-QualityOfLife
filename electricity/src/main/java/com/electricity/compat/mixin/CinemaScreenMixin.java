package com.electricity.compat.mixin;

import com.electricity.client.LightPass;
import com.electricity.compat.Cinema;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Logiciel de gestion : nos luminaires dans la liste des lampes. */
@Pseudo
@Mixin(targets = "com.cinematv.client.gui.CinemaScreen", remap = false)
abstract class CinemaScreenMixin {
    @Shadow(remap = false) private BlockPos room;

    @Inject(method = "devices", at = @At("TAIL"), require = 0)
    private void electricity$lamps(JsonObject j, CallbackInfo ci) { if (j.has("lights")) Cinema.list(LightPass.LAMPS, room, j.getAsJsonArray("lights")); }
}
