package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.qualityoflife.noir.Portes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Porte animée (MalisisDoors), dessinée à chaque image avec une seule lumière : celle du côté d'où on la regarde. */
@Mixin(LevelRenderer.class)
abstract class LumiereRenduPorteMixin {
    @ModifyVariable(method = "getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), argsOnly = true)
    private static BlockPos qol$cote(BlockPos pos, BlockAndTintGetter level, BlockState s) {
        Direction d = s.hasBlockEntity() ? Portes.bouche(s) : null;
        if (d == null) return pos;
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(pos));
        return c.x * d.getStepX() + c.y * d.getStepY() + c.z * d.getStepZ() > 0.4 ? pos.relative(d) : pos;
    }
}
