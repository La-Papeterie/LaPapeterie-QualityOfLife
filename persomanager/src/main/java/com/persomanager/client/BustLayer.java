package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Poitrine en relief des personnages féminins, texturée avec leur propre skin (peau ou soutien-gorge). */
public class BustLayer<T extends net.minecraft.world.entity.LivingEntity, M extends net.minecraft.client.model.HumanoidModel<T>> extends RenderLayer<T, M> {

    public BustLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        CharacterData d = CharacterStore.of(p);
        if (d == null || !d.female() || d.bust <= 0.1f) return;
        M m = getParentModel();
        if (!m.body.visible) return;
        // même type de rendu que le corps : la texture générée du personnage est substituée par TintedBuffers
        Bust.render(m.body, d.bust, 0f, ps, buffers.getBuffer(m.renderType(getTextureLocation(p))), light, LivingEntityRenderer.getOverlayCoords(p, 0f));
    }
}
