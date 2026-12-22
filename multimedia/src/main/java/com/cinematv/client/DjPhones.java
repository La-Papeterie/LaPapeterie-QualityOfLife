package com.cinematv.client;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;

/** Casque sur la tête du DJ tant qu'il est derrière sa table : une oreille couverte, l'autre dégagée. Visible par tous. */
public final class DjPhones extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private DjPhones(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, r, helper, ctx) -> {
            if (r instanceof PlayerRenderer pr) helper.register(new DjPhones(pr));
        });
    }

    private static boolean mixing(AbstractClientPlayer p) {
        for (BlockPos b : ClubDeviceBlockEntity.CLIENT_DJ) {
            if (b.distToCenterSqr(p.position()) < 9 && p.level().getBlockEntity(b) instanceof ClubDeviceBlockEntity dj && p.getUUID().equals(dj.djController)
                    && !(dj.deckUrl[0].isEmpty() && dj.deckUrl[1].isEmpty())) return true;
        }
        return false;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float amount, float pt, float age, float yaw, float pitch) {
        if (p.isInvisible() || !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || !mixing(p)) return;
        ps.pushPose();
        getParentModel().getHead().translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f); // pixels de la tête ; y vers le bas
        draw(ps, new DjBooth.Pen(ps, buf, light));
        ps.popPose();
    }

    static void draw(PoseStack ps, DjBooth.Pen pen) {
        int n = 18;
        for (int i = 0; i < n; i++) { // arceau
            double a = Math.PI * (i + .5) / n;
            ps.pushPose();
            ps.translate(Math.cos(a) * 5.05, -4.2 - Math.sin(a) * 5.0, 0);
            ps.mulPose(Axis.ZP.rotation((float) (Math.PI / 2 - a)));
            pen.aim();
            pen.box(-.48f, -.22f, -.8f, .48f, .22f, .8f, 0x1C1E22, false);
            pen.box(-.48f, .22f, -.55f, .48f, .42f, .55f, 0x3A3E46, false);
            ps.popPose();
        }
        cup(ps, pen, 1, 0, 0);
        cup(ps, pen, -1, 2.7f, -1.1f); // l'autre écouteur, derrière l'oreille
        pen.aim();
    }

    private static void cup(PoseStack ps, DjBooth.Pen pen, int side, float back, float up) {
        ps.pushPose();
        ps.translate(side * 4.15f, -3.7f + up, back);
        ps.mulPose(Axis.ZP.rotationDegrees(-90 * side));
        pen.aim();
        pen.cylinder(0, 0, 1.75f, 0, .55f, 24, 0x101114);
        pen.cylinder(0, 0, 1.95f, .55f, 1.25f, 24, 0x2A2D33);
        pen.cylinder(0, 0, 1.45f, 1.25f, 1.4f, 24, 0x4A4F58);
        pen.cylinder(0, 0, 1.2f, 1.4f, 1.44f, 24, 0x2F9BFF, true);
        ps.popPose();
    }
}
