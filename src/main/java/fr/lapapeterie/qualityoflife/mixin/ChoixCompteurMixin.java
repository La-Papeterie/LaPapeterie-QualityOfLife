package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.CompteurScreen;
import minecrafttransportsimulator.entities.components.AEntityB_Existing;
import minecrafttransportsimulator.mcinterface.AWrapperWorld;
import minecrafttransportsimulator.mcinterface.IWrapperPlayer;
import minecrafttransportsimulator.packets.instances.PacketEntityGUIRequest;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** La clé d'Immersive Vehicles sur une voiture ouvre d'abord le choix du compteur ; un bouton y mène à l'écran d'origine. */
@Mixin(value = PacketEntityGUIRequest.class, remap = false)
public abstract class ChoixCompteurMixin {
    @Shadow @Final private PacketEntityGUIRequest.EntityGUIType guiRequested;

    @Inject(method = "handle(Lminecrafttransportsimulator/mcinterface/AWrapperWorld;Lminecrafttransportsimulator/entities/components/AEntityB_Existing;Lminecrafttransportsimulator/mcinterface/IWrapperPlayer;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void compteur(AWrapperWorld world, AEntityB_Existing entity, IWrapperPlayer player, CallbackInfoReturnable<Boolean> c) {
        if (guiRequested == PacketEntityGUIRequest.EntityGUIType.INSTRUMENTS && CompteurScreen.ouvre(entity)) c.setReturnValue(true);
    }
}
