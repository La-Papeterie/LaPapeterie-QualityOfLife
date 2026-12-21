package com.persomanager.mixin;

import com.persomanager.client.Morph;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

/** Repère les membres de tout modèle humanoïde (joueur, vêtements, armures de Minecraft et des mods). */
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/model/geom/ModelPart;Ljava/util/function/Function;)V", at = @At("TAIL"))
    private void persomanager$tag(ModelPart root, Function<ResourceLocation, ?> type, CallbackInfo ci) { Morph.tag((HumanoidModel<?>) (Object) this); }
}
