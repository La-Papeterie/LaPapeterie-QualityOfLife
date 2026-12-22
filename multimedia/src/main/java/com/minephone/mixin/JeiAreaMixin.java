package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.minephone.skills.client.InventorySkin;
import com.minephone.skills.client.JeiSkin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Place occupée par l'inventaire, vue par JEI : elle comprend la carte du personnage. Sans effet si JEI est absent. */
@Pseudo
@Mixin(targets = "mezz.jei.common.gui.GuiProperties", remap = false)
public class JeiAreaMixin {
    @ModifyExpressionValue(method = "create", at = @At(value = "INVOKE", target = "Lmezz/jei/common/platform/IPlatformScreenHelper;getGuiLeft(Lnet/minecraft/class_465;)I"), require = 0)
    private static int multimedia$left(int left, @Local(argsOnly = true) AbstractContainerScreen<?> s) {
        return left - JeiSkin.card(s, left);
    }

    @ModifyExpressionValue(method = "create", at = @At(value = "INVOKE", target = "Lmezz/jei/common/platform/IPlatformScreenHelper;getXSize(Lnet/minecraft/class_465;)I"), require = 0)
    private static int multimedia$width(int width, @Local(argsOnly = true) AbstractContainerScreen<?> s) {
        return width + JeiSkin.card(s, InventorySkin.left(s.width, width));
    }
}
