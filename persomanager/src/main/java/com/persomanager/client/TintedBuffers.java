package com.persomanager.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.Map;

/** Redirige les RenderType du skin d'origine vers ceux du skin recoloré. */
public record TintedBuffers(MultiBufferSource delegate, Map<RenderType, RenderType> swap) implements MultiBufferSource {
    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return delegate.getBuffer(swap.getOrDefault(type, type));
    }
}
