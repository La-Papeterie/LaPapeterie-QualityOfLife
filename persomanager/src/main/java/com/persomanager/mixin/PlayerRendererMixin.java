package com.persomanager.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.persomanager.client.ClientEvents;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tête redimensionnée : la tête du modèle est cachée (visible = false) et HeadLayer la dessine à la bonne taille.
 * skipDraw ne suffit pas : Smooth Player Animations dessine son propre maillage et ne regarde que visible.
 */
@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {
    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void persomanager$hideHead(AbstractClientPlayer p, CallbackInfo ci) {
        ClientEvents.hideScaledHead(((PlayerRenderer) (Object) this).getModel());
    }

    /**
     * Enveloppe tout le rendu au lieu de l'arrêter au début : un mod qui ouvre un dessin en entrée et le ferme en sortie
     * (Cinematic Interaction, joueur assis au feu de camp) laissait sinon le sien ouvert, et le jeu plantait
     * (« Pose stack not empty »).
     */
    @WrapMethod(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    private void persomanager$render(AbstractClientPlayer p, float yaw, float pt, com.mojang.blaze3d.vertex.PoseStack ps,
            net.minecraft.client.renderer.MultiBufferSource buf, int light, Operation<Void> original) {
        if (!ClientEvents.onRenderPlayer((PlayerRenderer) (Object) this, p, pt, ps, buf, light)) original.call(p, yaw, pt, ps, buf, light);
    }

    @Inject(method = "renderRightHand", at = @At("HEAD"), cancellable = true)
    private void persomanager$right(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int light, AbstractClientPlayer p, CallbackInfo ci) {
        if (ClientEvents.onRenderArm(ps, buf, light, p, true)) ci.cancel();
    }

    @Inject(method = "renderLeftHand", at = @At("HEAD"), cancellable = true)
    private void persomanager$left(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int light, AbstractClientPlayer p, CallbackInfo ci) {
        if (ClientEvents.onRenderArm(ps, buf, light, p, false)) ci.cancel();
    }
}
