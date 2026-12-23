package com.persomanager.mixin;

import com.persomanager.client.PlayerAnim;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Personnage dessiné dans un menu : il se tient à l'arrêt, quoi que fasse le joueur dans le monde. */
@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {
    @Inject(method = "renderEntityInInventory", at = @At("HEAD"))
    private static void persomanager$menu(CallbackInfo ci) { PlayerAnim.menu = true; }

    @Inject(method = "renderEntityInInventory", at = @At("RETURN"))
    private static void persomanager$monde(CallbackInfo ci) { PlayerAnim.menu = false; }
}
