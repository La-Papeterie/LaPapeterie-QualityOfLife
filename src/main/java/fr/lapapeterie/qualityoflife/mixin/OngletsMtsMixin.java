package fr.lapapeterie.qualityoflife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Les packs de véhicules n'ajoutent pas leurs onglets : tous leurs objets sont dans la page « Véhicules » de Quality of Life. Sans effet si le mod change. */
@Pseudo
@Mixin(targets = "mcinterface1201.DeferredRegister", remap = false)
public class OngletsMtsMixin {
    @WrapOperation(method = "register", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_2378;method_10230(Lnet/minecraft/class_2378;Lnet/minecraft/class_2960;Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private Object qualityoflife$onglet(Registry<?> registre, ResourceLocation id, Object objet, Operation<Object> op) {
        return objet instanceof net.minecraft.world.item.CreativeModeTab ? objet : op.call(registre, id, objet);
    }
}
