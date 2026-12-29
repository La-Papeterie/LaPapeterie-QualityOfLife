package fr.lapapeterie.qualityoflife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.lapapeterie.qualityoflife.client.Champ;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Colombages (Domum Ornamentum) et étagères (MineColonies) demandent un nouveau dessin de leur zone pendant qu'elle se dessine, sur un fil de calcul : Sodium plante.
 * Leurs textures sont déjà à jour à ce moment-là, la demande est inutile. Mixin commun aux deux côtés pour être vérifiable sur un serveur.
 */
@Pseudo
@Mixin(targets = {"com.ldtteam.domumornamentum.entity.block.DynamicTimberFrameBlockEntity", "com.minecolonies.core.tileentities.TileEntityRack"}, remap = false)
public class TexturesHorsRenduMixin {
    @WrapOperation(method = "refreshTextureCache", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_1937;method_8413(Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;Lnet/minecraft/class_2680;I)V"), require = 0)
    private void qualityoflife$redessine(Level l, BlockPos p, BlockState avant, BlockState apres, int f, Operation<Void> op) {
        if (!l.isClientSide || Champ.filRendu()) op.call(l, p, avant, apres, f);
    }
}
