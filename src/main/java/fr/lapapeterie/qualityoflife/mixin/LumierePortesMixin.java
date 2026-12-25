package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.qualityoflife.noir.Portes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le jour ne traverse plus une porte pleine fermée. */
@Mixin(LightEngine.class)
abstract class LumierePortesMixin {
    @Inject(method = "isEmptyShape", at = @At("HEAD"), cancellable = true)
    private static void qol$panneau(BlockState s, CallbackInfoReturnable<Boolean> cir) {
        if (Portes.bouche(s) != null) cir.setReturnValue(false);
    }

    @Inject(method = "getOcclusionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
    private static void qol$cote(BlockGetter level, BlockPos pos, BlockState s, Direction d, CallbackInfoReturnable<VoxelShape> cir) {
        Direction bouche = Portes.bouche(s);
        if (bouche != null) cir.setReturnValue(d == bouche ? Shapes.block() : Shapes.empty());
    }

    /** Ouvrir ou fermer recalcule la lumière. */
    @Inject(method = "hasDifferentLightProperties", at = @At("HEAD"), cancellable = true)
    private static void qol$ouverture(BlockGetter level, BlockPos pos, BlockState avant, BlockState apres, CallbackInfoReturnable<Boolean> cir) {
        if (Portes.bouche(avant) != Portes.bouche(apres)) cir.setReturnValue(true);
    }
}
