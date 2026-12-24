package fr.lapapeterie.qualityoflife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Le magasin pose n'importe quelle recette dans la table, même jamais débloquée (beaucoup de mods ne débloquent pas les leurs), sauf si la règle doLimitedCrafting l'interdit. */
@Mixin(ServerPlaceRecipe.class)
public class RecettesConnuesMixin {
    @WrapOperation(method = "recipeClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/stats/ServerRecipeBook;contains(Lnet/minecraft/world/item/crafting/Recipe;)Z"))
    private boolean qualityoflife$connue(ServerRecipeBook livre, Recipe<?> r, Operation<Boolean> op, ServerPlayer p) {
        return !p.level().getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || op.call(livre, r);
    }
}
