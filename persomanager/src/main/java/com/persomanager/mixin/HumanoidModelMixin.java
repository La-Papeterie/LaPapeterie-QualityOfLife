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

/**
 * Repère les membres de tout modèle humanoïde (joueur, vêtements, armures de Minecraft et des mods) et anime le joueur.
 * Priorité très basse = appliqué en premier : les mods qui posent les bras (volant, armes, micro) passent après et gardent la main.
 */
@Mixin(value = HumanoidModel.class, priority = 100)
public class HumanoidModelMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/model/geom/ModelPart;Ljava/util/function/Function;)V", at = @At("TAIL"))
    private void persomanager$tag(ModelPart root, Function<ResourceLocation, ?> type, CallbackInfo ci) { Morph.tag((HumanoidModel<?>) (Object) this); }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void persomanager$animate(net.minecraft.world.entity.LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if ((Object) this instanceof net.minecraft.client.model.PlayerModel<?> m) com.persomanager.client.PlayerAnim.apply(m, e, limb, amount, age);
    }
}
