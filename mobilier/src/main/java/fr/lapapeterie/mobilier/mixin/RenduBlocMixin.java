package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.client.PeintureClient;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sans Sodium : même chose dans le moteur du jeu. */
@Mixin(value = ModelBlockRenderer.class, priority = 900)
public class RenduBlocMixin {
    @ModifyVariable(method = "tesselateBlock", at = @At("HEAD"), argsOnly = true)
    private BakedModel mobilier$peint(BakedModel m, BlockAndTintGetter l, BakedModel m2, net.minecraft.world.level.block.state.BlockState s, BlockPos p) {
        return PeintureClient.habille(p, m);
    }
}
