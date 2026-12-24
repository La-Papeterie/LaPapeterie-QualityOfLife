package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import java.util.List;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Portes et tiroirs : ils s'ouvrent en douceur, avec un petit rebond, comme ceux de Hands-On Furniture. */
final class MeubleRenderer implements BlockEntityRenderer<MeubleEntity> {
    @Override
    public void render(MeubleEntity e, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Def d = e.def();
        boolean bas = e.getBlockState().getValue(MeubleBlock.BAISSE);
        if (e.litres > 0) {
            pose.pushPose();
            pose.translate(.5, bas ? MeubleBlock.descente(e.getLevel(), e.getBlockPos()) : 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - e.getBlockState().getValue(MeubleBlock.FACING).toYRot()));
            pose.translate(-.5, 0, -.5);
            ArrosoirVue.eau(pose, buf, e.litres / (float) fr.lapapeterie.mobilier.Arrosoir.PLEIN, light, 0, false);
            pose.popPose();
        }
        if (!bas && (d.pieces.length == 0 || !e.bouge() && RendererAccess.INSTANCE.hasRenderer())) return;
        e.anime();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - e.getBlockState().getValue(MeubleBlock.FACING).toYRot()));
        pose.translate(-.5, 0, -.5);
        if (bas) {
            pose.translate(0, MeubleBlock.descente(e.getLevel(), e.getBlockPos()), 0);
            entier(d, e.getBlockState().getValue(MeubleBlock.LIT), 0, e.couleur(), 0xFFFFFF, e.terre(), pose, buf, light);
            pose.popPose();
            return;
        }
        VertexConsumer c = buf.getBuffer(RenderType.cutoutMipped());
        for (int i = 0; i < d.pieces.length; i++) piece(d, i, e.pose[i], e.couleur(), pose, c, light);
        pose.popPose();
        // Pas de lot en attente : au survol d'un objet rangé, Diegesis change la caméra du moteur avant que le lot ne parte, et la porte se dessinait n'importe où.
        if (buf instanceof MultiBufferSource.BufferSource b) b.endBatch(RenderType.cutoutMipped());
    }

    /** Lampe posée sur un meuble plus bas qu'un bloc : elle descend jusqu'à lui. Les autres sont dans le maillage du chunk. */
    static final class Lampe implements BlockEntityRenderer<net.minecraft.world.level.block.entity.BlockEntity> {
        @Override
        public void render(net.minecraft.world.level.block.entity.BlockEntity e, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
            var s = e.getBlockState();
            if (!(s.getBlock() instanceof MeubleBlock b) || !s.getValue(MeubleBlock.BAISSE)) return;
            pose.pushPose();
            pose.translate(.5, MeubleBlock.descente(e.getLevel(), e.getBlockPos()), .5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - s.getValue(MeubleBlock.FACING).toYRot()));
            pose.translate(-.5, 0, -.5);
            int c = ((net.fabricmc.fabric.api.blockview.v2.RenderDataBlockEntity) e).getRenderData() instanceof Integer i ? i : 0xFFFFFF;
            entier(b.def, s.getValue(MeubleBlock.LIT), 0, 0xFFFFFF, c, pose, buf, light);
            pose.popPose();
        }
    }

    static void piece(Def d, int i, float o, int couleur, PoseStack pose, VertexConsumer c, int light) {
        Def.Piece p = d.pieces[i];
        pose.pushPose();
        if (p.m.equals("z")) pose.translate(0, 0, p.a * o / 16);
        else if (p.m.equals("g")) pose.translate(p.a * o / 16, 0, 0);
        else {
            pose.translate(p.p[0] / 16, p.p[1] / 16, p.p[2] / 16);
            pose.mulPose((p.m.equals("y") ? Axis.YP : Axis.XP).rotationDegrees(p.a * o));
            pose.translate(-p.p[0] / 16, -p.p[1] / 16, -p.p[2] / 16);
        }
        met(Modeles.quads(d.modele + "_" + p.g, d.modele), pose, c, 0xFFFFFF, light);
        met(Modeles.quads(d.modele + "_" + p.g + "_t", d.modele), pose, c, couleur, light);
        pose.popPose();
    }

    static void met(List<BakedQuad> l, PoseStack pose, VertexConsumer c, int rgb, int light) {
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        for (BakedQuad q : l) c.putBulkData(pose.last(), q, r, g, b, light, OverlayTexture.NO_OVERLAY);
    }

    /** Meuble complet : catalogue, ou petit objet descendu sur son support. */
    static void entier(Def d, boolean on, float ouvert, int couleur, PoseStack pose, MultiBufferSource buf, int light) {
        entier(d, on, ouvert, couleur, 0xFFFFFF, pose, buf, light);
    }

    static void entier(Def d, boolean on, float ouvert, int couleur, int lueur, PoseStack pose, MultiBufferSource buf, int light) {
        entier(d, on, ouvert, couleur, lueur, null, pose, buf, light);
    }

    /** {@code terre} : ce qui y pousse ; null, au catalogue : garni et en fleur. */
    static void entier(Def d, boolean on, float ouvert, int couleur, int lueur, MeubleEntity.Terre terre, PoseStack pose, MultiBufferSource buf, int light) {
        if (d.objet != null) {
            ArticleVue.dessine(d, pose, buf, light);
            return;
        }
        String t = on && !Modeles.maille(d.modele + "_glow").isEmpty() ? d.modele + "_on" : d.modele;
        VertexConsumer c = buf.getBuffer(RenderType.cutoutMipped());
        met(Modeles.quads(d.modele, t), pose, c, 0xFFFFFF, light);
        met(Modeles.quads(d.modele + "_glow", t), pose, c, lueur, on ? 0xF000F0 : light);
        met(Modeles.quads(d.modele + "_teinte", t), pose, c, couleur, light);
        for (int i = 0; i < d.pieces.length; i++) piece(d, i, ouvert, couleur, pose, c, light);
        if (d.vivant()) PlantesVue.pour(d, terre != null ? terre : new MeubleEntity.Terre(2, List.of(MeubleEntity.garni(d)), java.util.Collections.nCopies(d.trous.length, 3)), 0, (l, rgb) -> met(l, pose, c, rgb, light));
        if (d.verre) met(Modeles.quads(d.modele + "_verre", "verre"), pose, buf.getBuffer(RenderType.translucent()), 0xFFFFFF, light);
    }

    @Override
    public boolean shouldRenderOffScreen(MeubleEntity e) {
        return e.def().parties.length > 0;
    }
}
