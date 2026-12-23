package com.electricity.client.mixin;

import com.electricity.client.FixedLights;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prévient quand un bloc change chez le joueur. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void electricity$changed(BlockPos pos, BlockState old, BlockState now, int flags, CallbackInfo ci) { if (old != now) FixedLights.changed(pos, now); }
}
