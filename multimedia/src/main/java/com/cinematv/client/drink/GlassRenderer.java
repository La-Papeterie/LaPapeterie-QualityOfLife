package com.cinematv.client.drink;

import com.cinematv.drink.GlassBlock;
import com.cinematv.drink.GlassBlockEntity;
import com.cinematv.drink.GlassContents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Dessine les verres (parois translucides) et leur boisson (couleur du mélange, hauteur selon les doses). */
public class GlassRenderer implements BlockEntityRenderer<GlassBlockEntity> {
    public GlassRenderer(BlockEntityRendererProvider.Context ctx) {}

    private static TextureAtlasSprite sprite(String id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(new ResourceLocation(id));
    }

    @Override
    public void render(GlassBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.count() == 0) return;
        double dy = GlassBlock.drop(be.getLevel(), be.getBlockPos());
        ps.pushPose();
        ps.translate(0, dy, 0);
        for (int i = 0; i < GlassBlockEntity.MAX; i++) {
            if (be.get(i).isEmpty()) continue;
            double[] c = GlassBlockEntity.spot(i);
            if (be.isGlass(i)) {
                if (com.cinematv.drink.GlassItem.isFlute(be.get(i))) flute(ps, buf, (float) c[0], (float) c[1], be.glass(i), light);
                else glass(ps, buf, (float) c[0], (float) c[1], be.glass(i), light);
            }
            else standing(ps, buf, be.get(i), (float) c[0], 0, (float) c[1], 0.55f, light, be.getLevel());
        }
        ps.popPose();
    }

    /** Un verre : fond épais, parois translucides et boisson à la bonne hauteur. */
    public static void glass(PoseStack ps, MultiBufferSource buf, float cx, float cz, GlassContents g, int light) {
        if (!g.empty()) boisson(ps, buf, cx, cz, g, 1.6f, 0.5f, 0.6f + 3.1f * g.doses.size() / GlassContents.MAX, light);
        verre(ps, buf, cx, cz, "verre_pose", 0.75f, light);
    }

    /** Verre posé, à l'échelle {@code k} de l'objet tenu en main. */
    private static void verre(PoseStack ps, MultiBufferSource buf, float cx, float cz, String modele, float k, int light) {
        ps.pushPose();
        ps.translate(cx, 0, cz);
        ps.scale(k, k, k);
        fr.lapapeterie.mobilier.client.Remplace.piece("multimedia", modele, "m_base", ps, buf, light);
        fr.lapapeterie.mobilier.client.Remplace.vitre("multimedia", modele, ps, buf, light);
        ps.popPose();
    }

    /** Boisson : cylindre de rayon {@code r}, de {@code y0} à {@code y1} (pixels), à la couleur du mélange. */
    private static void boisson(PoseStack ps, MultiBufferSource buf, float cx, float cz, GlassContents g, float r, float y0, float y1, int light) {
        VertexConsumer vc = buf.getBuffer(RenderType.translucent());
        TextureAtlasSprite s = sprite("minecraft:block/white_concrete");
        Matrix4f m = ps.last().pose();
        Matrix3f nm = ps.last().normal();
        int c = g.color(), n = 16;
        float rr = (c >> 16 & 255) / 255f, gg = (c >> 8 & 255) / 255f, bb = (c & 255) / 255f, u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        r /= 16;
        y0 /= 16;
        y1 /= 16;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n, b = 2 * Math.PI * (i + 1) / n;
            float ax = cx + r * (float) Math.cos(a), az = cz + r * (float) Math.sin(a), bx = cx + r * (float) Math.cos(b), bz = cz + r * (float) Math.sin(b);
            float nx = (float) Math.cos((a + b) / 2), nz = (float) Math.sin((a + b) / 2);
            quad(vc, m, nm, s, ax, y0, az, ax, y1, az, bx, y1, bz, bx, y0, bz, nx, 0, nz, rr, gg, bb, 0.92f, light, u0, u1, v0, v1);
            quad(vc, m, nm, s, cx, y1, cz, bx, y1, bz, ax, y1, az, cx, y1, cz, 0, 1, 0, Math.min(1, rr * 1.15f), Math.min(1, gg * 1.15f), Math.min(1, bb * 1.15f), 0.95f, light, u0, u1, v0, v1);
        }
    }

    /** Flûte à champagne : pied, tige fine et calice étroit et haut. */
    public static void flute(PoseStack ps, MultiBufferSource buf, float cx, float cz, GlassContents g, int light) {
        if (!g.empty()) boisson(ps, buf, cx, cz, g, 0.62f, 2.9f, 3f + 3f * g.doses.size() / GlassContents.MAX, light);
        verre(ps, buf, cx, cz, "flute_pose", 0.72f, light);
    }

    /** Objet debout (bouteille) : son modèle 3D rond, posé par le bas. */
    public static void standing(PoseStack ps, MultiBufferSource buf, net.minecraft.world.item.ItemStack st, float x, float y, float z, float size, int light,
                                net.minecraft.world.level.Level level) {
        var ir = Minecraft.getInstance().getItemRenderer();
        ps.pushPose();
        ps.translate(x, y + size / 2, z);
        ps.scale(size * 1.6f, size * 1.6f, size * 1.6f);
        ir.renderStatic(st, net.minecraft.world.item.ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, level, 0);
        ps.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f nm, TextureAtlasSprite s,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float r, float g, float b, float a, int light, float u0, float u1, float v0, float v1) {
        vc.vertex(m, ax, ay, az).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, bx, by, bz).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, cx, cy, cz).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, dx, dy, dz).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
    }
}
