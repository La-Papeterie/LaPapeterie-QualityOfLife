package com.electricity.client.bord;

import com.electricity.bord.PompeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/** Pompe de ballast : son volant tourne quand elle travaille, et la surface de l'eau se dessine dans la coque. */
final class PompeRenderer implements BlockEntityRenderer<PompeEntity> {
    private static final ResourceLocation EAU = new ResourceLocation("block/water_still");

    @Override
    public void render(PompeEntity be, float partial, PoseStack m, MultiBufferSource b, int light, int overlay) {
        long t = System.nanoTime();
        float dt = be.image == 0 ? 0 : Math.min(0.1F, (t - be.image) / 1e9F);
        be.image = t;
        be.tour = (be.tour + dt * 540 * be.sens) % 360;
        // Le serveur donne la hauteur une fois par seconde : on la rejoint en douceur.
        be.niveauVu = Float.isNaN(be.niveauVu) ? be.niveau : be.niveauVu + (be.niveau - be.niveauVu) * (1 - (float) Math.exp(-dt * 2.5F));
        Dessin.oriente(m, be.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        Dessin.pivote(m, 8, 7, 8, Axis.ZP.rotationDegrees(be.tour));
        Dessin.piece(m, b, "ballast_pump_roue", "ballast_pump", light);
        m.popPose();
        if (be.nappe.length > 0 && be.getLevel() != null) nappe(be, m, b);
    }

    private static void nappe(PompeEntity be, PoseStack m, MultiBufferSource b) {
        BlockPos o = be.getBlockPos();
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(EAU);
        int c = BiomeColors.getAverageWaterColor(be.getLevel(), BlockPos.containing(com.electricity.bord.Navire.monde(be.getLevel(), o, Vec3.atCenterOf(o))));
        float y = be.niveauVu, r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, l = (c & 255) / 255F;
        VertexConsumer v = b.getBuffer(RenderType.translucent());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int jour = 0;
        for (int i = 0; i < be.nappe.length; i++) {
            int x = be.nappe[i] >> 16, z = (short) be.nappe[i];
            // Les cases se suivent : une lumière sur huit suffit.
            if (i % 8 == 0) jour = LevelRenderer.getLightColor(be.getLevel(), p.set(o.getX() + x, o.getY() + (int) Math.floor(y), o.getZ() + z));
            for (int k = 0; k < 8; k++) {
                // Quatre coins vus du dessus, puis les mêmes vus du dessous.
                int q = k < 4 ? k : 7 - k, dx = q >> 1, dz = q == 1 || q == 2 ? 1 : 0;
                v.vertex(m.last().pose(), x + dx, y, z + dz).color(r, g, l, 0.8F).uv(s.getU(dx * 16), s.getV(dz * 16)).uv2(jour).normal(m.last().normal(), 0, k < 4 ? 1 : -1, 0).endVertex();
            }
        }
    }

    @Override public boolean shouldRenderOffScreen(PompeEntity be) { return be.nappe.length > 0; }
    @Override public int getViewDistance() { return 96; }
}
