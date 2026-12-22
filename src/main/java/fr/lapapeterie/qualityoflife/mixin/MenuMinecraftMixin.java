package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.qualityoflife.client.menu.Menus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Échap et options : nos écrans à la place de ceux de Minecraft, d'où qu'on les ouvre. Avant les autres mods (priorité). */
@Mixin(value = Minecraft.class, priority = 2000)
public abstract class MenuMinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen lapapeterie$menus(Screen screen) { return Menus.remplace(screen); }
}
