package fr.lapapeterie.qualityoflife.mixin;

import mcinterface1201.InterfaceRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Envoi à la carte graphique de ce que MTS a mis en attente : les rétroviseurs ne dessinent que les véhicules utiles. */
@Mixin(value = InterfaceRender.class, remap = false)
public interface RenduMtsAccess {
    @Invoker("renderBuffers")
    static void envoie(float pt, boolean ferme) {
        throw new AssertionError();
    }
}
