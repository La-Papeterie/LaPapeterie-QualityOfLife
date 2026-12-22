package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.skills.client.JeiSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Titre et pages des recettes dans la police des menus. JEI n'est pas une dépendance : noms du jeu écrits en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "mezz.jei.common.util.StringUtil", remap = false)
public class JeiTitleMixin {
    @WrapOperation(method = "drawCenteredStringWithShadow*", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_25303(Lnet/minecraft/class_327;Ljava/lang/String;III)I"), require = 0)
    private static int multimedia$page(GuiGraphics g, Font f, String s, int x, int y, int c, Operation<Integer> op) {
        JeiSkin.text(g, f, s, x, y);
        return 0;
    }

    @WrapOperation(method = "drawCenteredStringWithShadow*", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_35720(Lnet/minecraft/class_327;Lnet/minecraft/class_5481;III)I"), require = 0)
    private static int multimedia$title(GuiGraphics g, Font f, FormattedCharSequence s, int x, int y, int c, Operation<Integer> op) {
        JeiSkin.text(g, f, s, x, y);
        return 0;
    }
}
