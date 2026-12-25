package fr.lapapeterie.qualityoflife.mixin;

import fr.lapapeterie.qualityoflife.noir.ReglagesShaders;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Noir complet avec les shaders, au chargement du pack. Iris enregistre ensuite ces valeurs avec les réglages du pack. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
abstract class ShadersNoirMixin {
    @ModifyArg(method = "loadExternalShaderpack", at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/shaderpack/ShaderPack;<init>(Ljava/nio/file/Path;Ljava/util/Map;Lcom/google/common/collect/ImmutableList;)V", remap = false), index = 1, remap = false, require = 0)
    private static Map<String, String> qol$noir(Map<String, String> choisis) { return ReglagesShaders.noir(choisis); }
}
