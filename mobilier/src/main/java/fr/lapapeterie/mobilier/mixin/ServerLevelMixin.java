package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.Peinture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Un bloc peint qui disparaît perd sa peinture. */
@Mixin(ServerLevel.class)
public class ServerLevelMixin {
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void mobilier$peinture(BlockPos p, BlockState avant, BlockState apres, CallbackInfo ci) {
        ServerLevel l = (ServerLevel) (Object) this;
        if (l.getServer().isSameThread()) Peinture.change(l, p, avant, apres);
    }
}
