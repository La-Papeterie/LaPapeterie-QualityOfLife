package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.Mobilier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Une table de craft se pose en grand établi, sur deux blocs. Celles qui sont déjà dans le monde (villages, maisons) restent sur un bloc. */
@Mixin(BlockItem.class)
public abstract class EtabliPoseMixin {
    @Shadow
    protected abstract boolean canPlace(BlockPlaceContext c, BlockState s);

    @Inject(method = "getPlacementState", at = @At("HEAD"), cancellable = true)
    private void mobilier$etabli(BlockPlaceContext c, CallbackInfoReturnable<BlockState> cir) {
        if ((Object) this != Items.CRAFTING_TABLE) return;
        BlockState s = Mobilier.BLOCS.get("grand_etabli").getStateForPlacement(c);
        cir.setReturnValue(s != null && canPlace(c, s) ? s : null);
    }
}
