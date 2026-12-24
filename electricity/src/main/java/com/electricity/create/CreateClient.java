package com.electricity.create;

import com.electricity.ElectricityMod;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.state.BlockState;

/** Arbre tournant de la dynamo, avec Flywheel ou sans. */
public final class CreateClient {
    private CreateClient() {}

    public static void init() {
        SimpleBlockEntityVisualizer.builder(ElectricityMod.DYNAMO_ENTITY).factory(OrientedRotatingVisual.<DynamoBlockEntity>of(AllPartialModels.SHAFT_HALF)::create).skipVanillaRender(be -> true).apply();
        SimpleBlockEntityVisualizer.builder(ElectricityMod.ARBRE_ENTITY).factory(OrientedRotatingVisual.<com.electricity.bord.ArbreEntity>of(AllPartialModels.SHAFT_HALF)::create).skipVanillaRender(be -> true).apply();
        BlockEntityRenderers.register(ElectricityMod.ARBRE_ENTITY, ctx -> new KineticBlockEntityRenderer<com.electricity.bord.ArbreEntity>(ctx) {
            @Override
            protected SuperByteBuffer getRotatedModel(com.electricity.bord.ArbreEntity be, BlockState s) { return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, s); }
        });
        BlockEntityRenderers.register(ElectricityMod.DYNAMO_ENTITY, ctx -> new KineticBlockEntityRenderer<DynamoBlockEntity>(ctx) {
            @Override
            protected SuperByteBuffer getRotatedModel(DynamoBlockEntity be, BlockState s) { return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, s); }
        });
    }
}
