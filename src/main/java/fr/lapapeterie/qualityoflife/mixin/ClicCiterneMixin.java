package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.pompiers.Pompiers;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.mcinterface.AWrapperWorld;
import minecrafttransportsimulator.mcinterface.IWrapperPlayer;
import minecrafttransportsimulator.packets.instances.PacketEntityInteract;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clic droit sur un camion-citerne avec un seau, un tuyau ou une lance : c'est pour la citerne, pas pour monter à bord. */
@Mixin(value = PacketEntityInteract.class, remap = false)
public abstract class ClicCiterneMixin {
    @Shadow @Final private boolean rightClick;

    @Inject(method = "handle(Lminecrafttransportsimulator/mcinterface/AWrapperWorld;Lminecrafttransportsimulator/entities/components/AEntityE_Interactable;Lminecrafttransportsimulator/mcinterface/IWrapperPlayer;)Z", at = @At("HEAD"), cancellable = true)
    private void citerne(AWrapperWorld w, AEntityE_Interactable<?> e, IWrapperPlayer p, CallbackInfoReturnable<Boolean> c) {
        if (!rightClick || w.isClient() || LaPapeterieVehicules.server() == null) return;
        ServerPlayer j = LaPapeterieVehicules.server().getPlayerList().getPlayer(p.getID());
        if (j != null && !j.isPassenger() && Pompiers.clic(e, j)) c.setReturnValue(false);
    }
}
