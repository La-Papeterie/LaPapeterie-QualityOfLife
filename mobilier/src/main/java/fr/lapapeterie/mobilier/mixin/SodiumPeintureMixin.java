package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.client.PeintureClient;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sodium : un bloc peint est construit avec ses faces déjà peintes. Les autres blocs gardent leur chemin rapide. */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext", remap = false)
public class SodiumPeintureMixin {
    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true, remap = false)
    private BakedModel mobilier$peint(BakedModel m, BlockPos p, BlockPos origine, BlockState s, BakedModel m2, long graine) {
        return PeintureClient.habille(p, m);
    }
}
