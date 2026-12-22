package com.minephone.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Zone cliquable « voir les recettes » : elle suit la flèche de fabrication du nouvel inventaire. JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.library.plugins.vanilla.VanillaPlugin", remap = false)
public class JeiArrowMixin {
    @ModifyConstant(method = "registerGuiHandlers", constant = @Constant(intValue = 137), require = 0)
    private int multimedia$arrow(int x) {
        return 251;
    }
}
