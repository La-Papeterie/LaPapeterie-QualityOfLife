package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.InventorySkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Liste d'objets : une case par objet, survol doré. JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.overlay.ingredients.IngredientGrid", remap = false)
public class JeiGridMixin {
    @ModifyVariable(method = "draw", at = @At("HEAD"), argsOnly = true, require = 0)
    private boolean multimedia$slots(boolean slots) {
        return true;
    }

    @WrapOperation(method = "drawHighlight", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_51740(Lnet/minecraft/class_1921;IIIIIII)V"), require = 0)
    private static void multimedia$hover(GuiGraphics g, RenderType type, int x, int y, int x2, int y2, int a, int b, int z, Operation<Void> op) {
        InventorySkin.highlight(g, x + 1, y + 1);
    }
}
