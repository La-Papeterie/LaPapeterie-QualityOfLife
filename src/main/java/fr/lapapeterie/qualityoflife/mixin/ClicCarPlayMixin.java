package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.vehicules.client.CarPlayVue;
import minecrafttransportsimulator.entities.instances.EntityPlayerGun;
import minecrafttransportsimulator.mcinterface.IWrapperPlayer;
import minecrafttransportsimulator.systems.ControlSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clic sur l'écran CarPlay : il passe avant les points cliquables de MTS qui sont derrière. */
@Mixin(value = ControlSystem.class, remap = false)
public abstract class ClicCarPlayMixin {
    @Inject(method = "handleClick", at = @At("HEAD"), cancellable = true, require = 1)
    private static void carplay(IWrapperPlayer p, EntityPlayerGun g, boolean gauche, boolean gaucheFin, boolean droite, boolean droiteFin, CallbackInfo c) {
        if ((gauche || droite) && CarPlayVue.clic()) c.cancel();
        // notre clé en main : le clic la fait agir, il n'ouvre ni porte ni siège
        else if (droite && fr.lapapeterie.vehicules.client.ClientEvents.cle()) c.cancel();
    }
}
