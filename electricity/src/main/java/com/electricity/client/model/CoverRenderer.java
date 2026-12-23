package com.electricity.client.model;

import com.electricity.block.CableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

/** Secours quand l'API de rendu de Fabric est absente : dessine le bloc qui cache un câble. */
final class CoverRenderer implements BlockEntityRenderer<CableBlockEntity> {
    @Override
    public void render(CableBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getCover() == null || be.getLevel() == null) return;
        int block = 0, sky = 0;
        for (Direction d : Direction.values()) {
            int l = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(d));
            block = Math.max(block, LightTexture.block(l));
            sky = Math.max(sky, LightTexture.sky(l));
        }
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(be.getCover(), pose, buffers, LightTexture.pack(block, sky), OverlayTexture.NO_OVERLAY);
    }
}
