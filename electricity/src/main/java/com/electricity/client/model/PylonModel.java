package com.electricity.client.model;

import com.electricity.block.DeviceBlock;
import com.electricity.block.PylonBlock;
import com.electricity.block.PylonStyle;
import com.electricity.block.PylonStyle.Slice;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Support de ligne aérienne dans le maillage des chunks : chaque case du mât y met sa tranche. Aucun coût par image. */
final class PylonModel extends Models.Fixed implements FabricBakedModel {
    private final Map<Slice, List<BakedQuad>> slices = new ConcurrentHashMap<>();

    PylonModel(TextureAtlasSprite sprite) { super(List.of(), sprite); }

    private List<BakedQuad> slice(Slice s) {
        return slices.computeIfAbsent(s, k -> {
            List<float[]> out = new ArrayList<>();
            for (float[] q : Models.mesh(k.style().id).quads) {
                float mid = (q[1] + q[1 + Mesh.STRIDE] + q[1 + 2 * Mesh.STRIDE] + q[1 + 3 * Mesh.STRIDE]) / 4;
                if (Math.max(0, Math.min(k.style().height - 1, (int) Math.floor(mid))) == k.y()) out.add(q);
            }
            return Mesh.of(out).turned(BlockModelRotation.by(0, (int) (k.facing().toYRot() + 180) % 360).getRotation().getMatrix()).moved(0, -16 * k.y(), 0).bake(sprite, true);
        });
    }

    @Override public boolean isVanillaAdapter() { return false; }

    @Override
    public void emitBlockQuads(BlockAndTintGetter view, BlockState s, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
        Slice k = s.getBlock() instanceof PylonBlock b ? new Slice(b.style, s.getValue(DeviceBlock.FACING), 0) : ((FabricBlockView) view).getBlockEntityRenderData(pos) instanceof Slice x ? x : null;
        if (k == null) return;
        RenderMaterial m = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).ambientOcclusion(TriState.FALSE).find();
        for (BakedQuad q : slice(k)) ctx.getEmitter().fromVanilla(q, m, null).emit();
    }
}
