package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.Compteur;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Les messages au-dessus de la barre d'objets remontent au-dessus du compteur de la voiture. */
@Mixin(Gui.class)
public abstract class MessageCompteurMixin {
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0), index = 1)
    private float remonte(float y) {
        return Compteur.visible() ? y - 24 : y;
    }
}
