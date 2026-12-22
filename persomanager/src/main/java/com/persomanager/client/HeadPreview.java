package com.persomanager.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.persomanager.CharacterData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Tête seule du personnage avec une coiffure donnée, pour les vignettes du menu des coupes. */
final class HeadPreview {
    private HeadPreview() {}

    static final long SLOTS = 0x5045_5253_4F00L;

    /** @param fy hauteur regardée (0 haut de la tête, 8 menton) ; {@code close} : gros plan du visage, sans la coiffure 3D qui le cache. */
    static void render(GuiGraphics g, float cx, float cy, float size, CharacterData d, long slot, float yaw, boolean close, float fy) {
        // une texture générée par vignette (UUID fixe), régénérée seulement si l'apparence change
        ResourceLocation tex = SkinTinter.get(new UUID(SLOTS, slot), DefaultPlayerSkin.getDefaultSkin(), d, d.female(), close); // tête entière : la version simple suffit
        if (tex != null) draw(g, cx, cy, size, d, tex, yaw, close, fy);
    }

    static boolean draw(GuiGraphics g, float cx, float cy, float size, CharacterData d, ResourceLocation tex, float yaw, boolean close, float fy) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().playerRenderers.get("default") instanceof PlayerRenderer r)) return false;
        int style = d.hairStyle;
        ModelPart head = r.getModel().head, hat = r.getModel().hat;
        float hx = head.xRot, hy = head.yRot, hz = head.zRot, px = head.x, py = head.y, pz = head.z, sc = head.xScale;
        head.xRot = 0; head.yRot = 0; head.zRot = 0; head.x = 0; head.y = 0; head.z = 0;
        head.xScale = head.yScale = head.zScale = 1f;
        hat.copyFrom(head);

        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150);
        ps.scale(size, size, -size);
        ps.mulPose(Axis.ZP.rotationDegrees(180));
        ps.scale(-1, -1, 1);                         // repère des modèles (y vers le bas)
        ps.mulPose(Axis.XP.rotationDegrees(close ? 0 : -10));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));     // 0 = de face, 25 = trois quarts
        ps.translate(0, (8 - fy) / 16f, 0);           // point regardé au centre de la vignette
        Lighting.setupForEntityInInventory();
        MultiBufferSource.BufferSource buf = g.bufferSource();
        int light = LightTexture.FULL_BRIGHT, ov = OverlayTexture.NO_OVERLAY;
        head.render(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), light, ov);
        hat.render(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), light, ov);
        if (!close) HairLayer.draw(ps, buf, light, ov, head, style, d.hairColor, -99f);
        buf.endBatch();
        Lighting.setupFor3DItems();
        ps.popPose();

        head.xRot = hx; head.yRot = hy; head.zRot = hz; head.x = px; head.y = py; head.z = pz;
        head.xScale = head.yScale = head.zScale = sc;
        return true;
    }
}
