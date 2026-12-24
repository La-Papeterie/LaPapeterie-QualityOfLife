package fr.lapapeterie.vehicules.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.vehicules.chantier.TasBlock;
import fr.lapapeterie.vehicules.chantier.TasBlockEntity;
import fr.lapapeterie.vehicules.chantier.Vrac;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Tas en vrac : une seule pente continue d'une case à l'autre, au lieu de marches. */
public class TasRenderer implements BlockEntityRenderer<TasBlockEntity> {
    private static final int[] CX = {0, 0, 1, 1}, CZ = {0, 1, 1, 0};

    public TasRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public void render(TasBlockEntity t, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        BlockAndTintGetter l = t.getLevel();
        BlockPos p = t.getBlockPos();
        Vrac v = t.dessus();
        if (l == null || v == null || l.getBlockState(p.above()).getBlock() instanceof TasBlock) return; // seule la case du haut dessine sa colonne
        TextureAtlasSprite s = Minecraft.getInstance().getBlockRenderer().getBlockModel(v.bloc.defaultBlockState()).getParticleIcon();
        VertexConsumer c = buf.getBuffer(Sheets.solidBlockSheet());
        PoseStack.Pose m = pose.last();
        int lum = LevelRenderer.getLightColor(l, p.above());
        float[] y = new float[4];
        for (int i = 0; i < 4; i++) y[i] = coin(l, p, CX[i], CZ[i]);
        float h = t.getBlockState().getValue(TasBlock.COUCHES) / 8f + .04f;
        for (int i = 0; i < 4; i++) {
            int k = (i + 1) % 4;
            // Centre en décalé selon la case : la surface ne fait pas de motif régulier.
            float[] o = {.5f + ((p.getX() * 7 + p.getZ() * 3) & 3) * .06f - .09f, h, .5f + ((p.getX() * 3 + p.getZ() * 5) & 3) * .06f - .09f};
            float[] a = {CX[i], y[i], CZ[i]}, b = {CX[k], y[k], CZ[k]};
            float ux = a[0] - o[0], uy = a[1] - o[1], uz = a[2] - o[2], wx = b[0] - o[0], wy = b[1] - o[1], wz = b[2] - o[2];
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx, n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            for (float[] q : new float[][]{o, a, b, b})
                c.vertex(m.pose(), q[0], q[1], q[2]).color(255, 255, 255, 255).uv(s.getU(q[0] * 16), s.getV(q[2] * 16)).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(lum).normal(m.normal(), nx / n, ny / n, nz / n).endVertex();
        }
    }

    /** Hauteur d'un coin, commune aux quatre cases qui se touchent : zéro au bord du tas, moyenne dedans ; un mur ne compte pas. */
    private static float coin(BlockAndTintGetter l, BlockPos p, int cx, int cz) {
        float t = 0;
        int n = 0;
        for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
            BlockPos q = p.offset(cx + dx, 0, cz + dz);
            BlockState s = l.getBlockState(q);
            if (s.getBlock() instanceof TasBlock) {
                int k = 0;
                while (k < 4 && l.getBlockState(q.above(k + 1)).getBlock() instanceof TasBlock) k++;
                t += k + l.getBlockState(q.above(k)).getValue(TasBlock.COUCHES) / 8f;
            } else if (s.isSolidRender(l, q)) continue;
            else {
                // Le tas continue-t-il plus bas dans cette colonne ? Sinon la pente s'arrête au sol.
                int k = 1;
                while (k < 5 && !(l.getBlockState(q.below(k)).getBlock() instanceof TasBlock) && !l.getBlockState(q.below(k)).isSolidRender(l, q.below(k))) k++;
                BlockState b = l.getBlockState(q.below(k));
                if (!(b.getBlock() instanceof TasBlock)) return k < 5 ? 1 - k : 0;
                t += b.getValue(TasBlock.COUCHES) / 8f - k;
            }
            n++;
        }
        return n == 0 ? 1 : t / n;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
