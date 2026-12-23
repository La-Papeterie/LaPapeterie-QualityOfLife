package com.electricity.client.model;

import com.electricity.block.LampBlock;
import com.electricity.block.LampBlockEntity.Look;
import com.electricity.item.Bulb;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4fc;

/** Luminaire : corps, diffuseur, ampoule (si elle est vissée) et verre clair. Allumé, le diffuseur et l'ampoule brillent à la couleur réglée. */
final class LampModel extends Models.Fixed implements FabricBakedModel {
    private final TextureAtlasSprite lit, glass;
    private final Mesh body, glow, bulb, pane;
    /** Corniche : corps et ruban tournés vers chaque côté, pour refermer un angle de pièce. */
    private final Mesh[][] corners;
    private final boolean strip;
    private final List<BakedQuad> plainLit;

    LampModel(String name, int base, Matrix4fc turn, List<TextureAtlasSprite> t) {
        super(join(seat(Models.mesh(name), base).turned(turn).bake(t.get(0), false), seat(Models.optional(name + "_glow"), base).turned(turn).bake(t.get(0), false)), t.get(0));
        lit = t.get(1);
        glass = t.get(2);
        body = seat(Models.mesh(name), base).turned(turn);
        glow = seat(Models.optional(name + "_glow"), base).turned(turn);
        strip = name.startsWith("led_step") || name.equals("led_cornice");
        corners = name.equals("led_cornice") ? new Mesh[4][] : null;
        if (corners != null) for (int i = 0; i < 4; i++) {
            Matrix4fc m = BlockModelRotation.by(0, (i + 2) % 4 * 90).getRotation().getMatrix();
            corners[i] = new Mesh[]{Models.mesh(name).turned(m), Models.optional(name + "_glow").turned(m)};
        }
        bulb = Models.optional(name + "_bulb").turned(turn);
        pane = Models.optional(name + "_verre").turned(turn);
        List<BakedQuad> shine = new ArrayList<>();
        for (Mesh m : new Mesh[]{glow, bulb}) for (BakedQuad q : m.bake(lit, false)) shine.add(new BakedQuad(q.getVertices(), 0, q.getDirection(), lit, false));
        plainLit = join(body.bake(lit, false), shine);
    }

    /** Bande de marche descendue sur la dalle ou l'escalier d'en dessous. */
    private static Mesh seat(Mesh m, int base) { return base == 0 ? m : base == 1 ? m.moved(0, -8, 0) : Mesh.join(m.moved(0, -8, 0), m.moved(0, 0, 8)); }

    private static List<BakedQuad> join(List<BakedQuad> a, List<BakedQuad> b) {
        List<BakedQuad> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r) {
        if (side != null) return List.of();
        return s != null && s.getValue(LampBlock.LEVEL) > 0 ? plainLit : quads;
    }

    @Override public boolean isVanillaAdapter() { return false; }

    @Override
    public void emitBlockQuads(BlockAndTintGetter view, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
        Look look = ((FabricBlockView) view).getBlockEntityRenderData(pos) instanceof Look l ? l : new Look(Bulb.NONE, false, 0xFFFFFF, 0);
        var r = RendererAccess.INSTANCE.getRenderer();
        // Rubans : lumière lissée d'un bloc à l'autre, sinon chaque raccord se voit.
        RenderMaterial matte = r.materialFinder().disableDiffuse(true).ambientOcclusion(strip ? TriState.TRUE : TriState.FALSE).find();
        RenderMaterial shining = r.materialFinder().disableDiffuse(true).ambientOcclusion(TriState.FALSE).emissive(true).find();
        QuadEmitter e = ctx.getEmitter();
        Mesh body = this.body, glow = this.glow;
        if (corners != null) {
            BlockState next = view.getBlockState(pos.relative(state.getValue(LampBlock.FACING)));
            if (next.is(state.getBlock()) && next.getValue(LampBlock.FACING).getAxis() != state.getValue(LampBlock.FACING).getAxis()) {
                Mesh[] c = corners[next.getValue(LampBlock.FACING).get2DDataValue()];
                body = Mesh.join(body, c[0]);
                glow = Mesh.join(glow, c[1]);
            }
        }
        if (look.lit()) {
            // Le corps reçoit un peu de la couleur de l'ampoule ; la source, elle, a un cœur plus clair.
            emit(body, lit, e, matte, mix(0xFFFFFF, look.rgb(), (strip ? 0.12F : 0.45F) * look.power()));
            int hot = scale(mix(look.rgb(), 0xFFFFFF, 0.18F), 0.6F + 0.4F * look.power());
            emit(glow, lit, e, shining, hot);
            emit(bulb, lit, e, shining, mix(hot, 0xFFFFFF, 0.25F));
        } else {
            emit(body, sprite, e, matte, 0xFFFFFF);
            emit(glow, sprite, e, matte, 0xFFFFFF);
            if (look.bulb() != Bulb.NONE) emit(bulb, sprite, e, matte, 0xFFFFFF);
        }
        emit(pane, glass, e, r.materialFinder().disableDiffuse(true).ambientOcclusion(TriState.FALSE).blendMode(BlendMode.TRANSLUCENT).find(), 0xFFFFFF);
    }

    private static void emit(Mesh m, TextureAtlasSprite s, QuadEmitter e, RenderMaterial mat, int rgb) {
        for (float[] q : m.quads) {
            for (int i = 0; i < 4; i++) {
                int a = i * Mesh.STRIDE;
                e.pos(i, q[a], q[a + 1], q[a + 2]).uv(i, s.getU(q[a + 3] * 16), s.getV(q[a + 4] * 16)).normal(i, q[a + 5], q[a + 6], q[a + 7]).color(i, 0xFF000000 | rgb);
            }
            e.material(mat);
            e.emit();
        }
    }

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) out |= Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return out;
    }

    private static int scale(int c, float k) { return mix(0, c, Math.min(1, k)); }
}
