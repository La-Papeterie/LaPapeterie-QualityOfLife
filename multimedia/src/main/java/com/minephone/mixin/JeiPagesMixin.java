package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.JeiSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Numéro de page de la liste dans la police des menus. JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.PageNavigation", remap = false)
public class JeiPagesMixin {
    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_25303(Lnet/minecraft/class_327;Ljava/lang/String;III)I"), require = 0)
    private int multimedia$page(GuiGraphics g, Font f, String s, int x, int y, int c, Operation<Integer> op) {
        JeiSkin.text(g, f, s, x, y);
        return 0;
    }
}
