package fr.lapapeterie.qualityoflife.mixin;

import mcinterface1201.BuilderEntityExisting;
import minecrafttransportsimulator.entities.components.AEntityB_Existing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Le véhicule porté par une entité Minecraft : la livraison retire les deux ensemble. */
@Mixin(value = BuilderEntityExisting.class, remap = false)
public interface EntiteMtsAccess {
    @Accessor("entity")
    AEntityB_Existing entite();
}
