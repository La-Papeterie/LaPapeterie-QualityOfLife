package com.electricity.compat.mixin;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.cinema.CinemaRoom;
import com.electricity.compat.Cinema;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Régie de cinéma : nos luminaires suivent ses lumières et répondent à son logiciel. */
@Pseudo
@Mixin(targets = "com.cinematv.cinema.CinemaServer", remap = false)
abstract class CinemaServerMixin {
    @Inject(method = "lights", at = @At("HEAD"), require = 0)
    private static void electricity$lights(ServerLevel level, BlockPos pos, ClubDeviceBlockEntity be, CinemaRoom room, long now, CallbackInfo ci) { Cinema.follow(level, pos); }

    @Inject(method = "release", at = @At("HEAD"), require = 0)
    private static void electricity$release(Level level, BlockPos pos, CallbackInfo ci) { Cinema.release(level, pos); }

    @Inject(method = "detect", at = @At("RETURN"), cancellable = true, require = 0)
    private static void electricity$detect(Level level, BlockPos pos, CallbackInfoReturnable<Integer> ci) { ci.setReturnValue(ci.getReturnValueI() + Cinema.detect(level, pos)); }

    @Inject(method = "device", at = @At("HEAD"), cancellable = true, require = 0)
    private static void electricity$device(Level level, BlockPos pos, ClubDeviceBlockEntity be, String action, JsonObject j, CallbackInfo ci) { if (Cinema.device(level, pos, action, j)) ci.cancel(); }
}
