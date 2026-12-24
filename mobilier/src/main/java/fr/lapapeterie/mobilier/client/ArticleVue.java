package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.mobilier.Def;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Objets des autres modules dans le catalogue : le bloc posé, à sa vraie taille ; sinon l'objet tel qu'on le tient. */
final class ArticleVue {
    private ArticleVue() {}

    private static List<BakedQuad> faces(BakedModel m, BlockState s) {
        List<BakedQuad> l = new ArrayList<>(m.getQuads(s, null, RandomSource.create(42)));
        for (Direction d : Direction.values()) l.addAll(m.getQuads(s, d, RandomSource.create(42)));
        return l;
    }

    /** Faces du bloc posé, vide s'il n'en a pas (dessiné par un moteur, ou simple objet). */
    private static List<BakedQuad> bloc(ItemStack i) {
        if (!(i.getItem() instanceof BlockItem b)) return List.of();
        BlockState s = b.getBlock().defaultBlockState();
        return s.getRenderShape() != RenderShape.MODEL ? List.of() : faces(Minecraft.getInstance().getBlockRenderer().getBlockModel(s), s);
    }

    static float[] bornes(Def d) {
        ItemStack i = d.article();
        List<BakedQuad> l = bloc(i);
        if (l.isEmpty()) l = faces(Minecraft.getInstance().getItemRenderer().getModel(i, null, null, 0), null);
        if (l.isEmpty()) return new float[]{0, 0, 0, 1, 1, 1};
        float[] b = {9, 9, 9, -9, -9, -9};
        for (BakedQuad q : l) for (int k = 0; k < 4; k++) for (int a = 0; a < 3; a++) {
            float v = Float.intBitsToFloat(q.getVertices()[k * 8 + a]);
            b[a] = Math.min(b[a], v);
            b[a + 3] = Math.max(b[a + 3], v);
        }
        if (tambour(d)) b = new float[]{.1f, 0, .1f, .9f, .89f, .9f};
        return b;
    }

    /** L'enrouleur : son tambour est dessiné par le moteur du bloc, pas par son modèle. */
    private static boolean tambour(Def d) {
        return d.objet.equals("flowcraft:hose_reel");
    }

    static void dessine(Def d, PoseStack pose, MultiBufferSource buf, int light) {
        ItemStack i = d.article();
        Minecraft mc = Minecraft.getInstance();
        List<BakedQuad> l = bloc(i);
        if (l.isEmpty()) {
            pose.pushPose();
            pose.translate(.5, .5, .5);
            mc.getItemRenderer().renderStatic(i, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, null, 0);
            pose.popPose();
            return;
        }
        BlockState s = ((BlockItem) i.getItem()).getBlock().defaultBlockState();
        VertexConsumer c = buf.getBuffer(RenderType.cutoutMipped());
        for (BakedQuad q : l) {
            int rgb = q.isTinted() ? mc.getBlockColors().getColor(s, null, null, q.getTintIndex()) : 0xFFFFFF;
            c.putBulkData(pose.last(), q, (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, light, OverlayTexture.NO_OVERLAY);
        }
        if (tambour(d) && s.getBlock() instanceof net.minecraft.world.level.block.EntityBlock e)
            mc.getBlockEntityRenderDispatcher().renderItem(e.newBlockEntity(net.minecraft.core.BlockPos.ZERO, s), pose, buf, light, OverlayTexture.NO_OVERLAY);
    }
}
