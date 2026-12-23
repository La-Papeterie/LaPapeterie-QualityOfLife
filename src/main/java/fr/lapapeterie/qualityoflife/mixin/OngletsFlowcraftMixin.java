package fr.lapapeterie.qualityoflife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Flowcraft (Liquids+) n'ajoute pas ses deux onglets : ses objets sont dans celui de Quality of Life. Son onInitialize n'enregistre rien d'autre directement. Noms du jeu en clair, sans effet s'il est absent ou s'il change. */
@Pseudo
@Mixin(targets = "com.flowcraft.fabric.FlowcraftFabric", remap = false)
public class OngletsFlowcraftMixin {
    @WrapOperation(method = "onInitialize", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_2378;method_10230(Lnet/minecraft/class_2378;Lnet/minecraft/class_2960;Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private Object qualityoflife$onglet(Registry<?> registre, ResourceLocation id, Object objet, Operation<Object> op) {
        return objet instanceof net.minecraft.world.item.CreativeModeTab ? objet : op.call(registre, id, objet);
    }
}
