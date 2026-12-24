package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.bord.BatterieEntity;
import com.electricity.bord.BorneEntity;
import com.electricity.bord.Navire;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.qualityoflife.client.Champ;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Voyant de la borne et câble jusqu'à la batterie, qui suit le bateau. */
final class BorneRenderer implements BlockEntityRenderer<BorneEntity> {
    private static final ResourceLocation CORDON = ElectricityMod.id("textures/block/cord.png");
    private static final int COTES = 8;
    private static final double R = 0.032;

    @Override
    public void render(BorneEntity be, float partial, PoseStack m, MultiBufferSource b, int light, int overlay) {
        Direction f = be.getBlockState().getValue(DeviceBlock.FACING);
        Dessin.oriente(m, f);
        int c = !be.live ? 0x3A3E44 : be.batterie == 0 ? 0xE8F2FF : be.charge ? 0x59B4FF : 0x46E07A;
        if (be.charge) {
            double k = 0.55 + 0.45 * Math.sin(System.nanoTime() / 3.5e8);
            c = (int) (0x59 * k) << 16 | (int) (0xB4 * k) << 8 | (int) (0xFF * k);
        }
        Dessin.voyant(m, b, "dock_charger_v0", c, light, be.live);
        if (be.batterie == 0) Dessin.piece(m, b, "dock_charger_prise", "dock_charger", light);
        m.popPose();
        if (be.batterie == 0 || Champ.ombre() || !(be.getLevel().getBlockEntity(BlockPos.of(be.batterie)) instanceof BatterieEntity x)) return;
        BlockPos p = be.getBlockPos(), q = x.getBlockPos();
        Vec3 av = Vec3.atLowerCornerOf(f.getNormal()), a = new Vec3(0.5, 0.62, 0.5).add(av.scale(0.3));
        Vec3 fin = Navire.bloc(be.getLevel(), p, Navire.monde(be.getLevel(), q, Vec3.atCenterOf(q).add(0, 0.28, 0))).subtract(p.getX(), p.getY(), p.getZ());
        cable(m, b.getBuffer(RenderType.entityCutoutNoCull(CORDON)), a, a.add(av.scale(0.35)), fin.add(0, 0.5, 0), fin, light);
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
        double u = 1 - t;
        return a.scale(u * u * u).add(b.scale(3 * u * u * t)).add(c.scale(3 * u * t * t)).add(d.scale(t * t * t));
    }

    private static void cable(PoseStack pose, VertexConsumer v, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int light) {
        double l = a.distanceTo(d), mou = Math.min(1.1, 0.2 + l * 0.07);
        int n = Math.max(10, (int) (l * 5));
        var m = pose.last();
        float[][] avant = null;
        Vec3 cote = null, dernier = null;
        double long_ = 0;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, e = 0.01;
            Vec3 p = bezier(a, b, c, d, t).add(0, -4 * mou * t * (1 - t), 0);
            Vec3 dir = bezier(a, b, c, d, Math.min(1, t + e)).subtract(bezier(a, b, c, d, Math.max(0, t - e))).add(0, -4 * mou * (1 - 2 * t) * 2 * e, 0).normalize();
            if (cote == null) cote = Math.abs(dir.x) < 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1);
            cote = cote.subtract(dir.scale(cote.dot(dir))).normalize();
            Vec3 haut = cote.cross(dir);
            float[][] ici = new float[COTES + 1][];
            for (int k = 0; k <= COTES; k++) {
                double w = 2 * Math.PI * k / COTES;
                Vec3 o = cote.scale(Math.cos(w)).add(haut.scale(Math.sin(w)));
                ici[k] = new float[]{(float) (p.x + o.x * R), (float) (p.y + o.y * R), (float) (p.z + o.z * R), (float) o.x, (float) o.y, (float) o.z};
            }
            double suite = dernier == null ? 0 : long_ + p.distanceTo(dernier) * 3;
            if (avant != null) for (int k = 0; k < COTES; k++) {
                sommet(v, m, avant[k], k, long_, light);
                sommet(v, m, avant[k + 1], k + 1, long_, light);
                sommet(v, m, ici[k + 1], k + 1, suite, light);
                sommet(v, m, ici[k], k, suite, light);
            }
            avant = ici;
            dernier = p;
            long_ = suite;
        }
    }

    private static void sommet(VertexConsumer v, PoseStack.Pose m, float[] q, int k, double w, int light) {
        v.vertex(m.pose(), q[0], q[1], q[2]).color(255, 255, 255, 255).uv(k / (float) COTES, (float) w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(), q[3], q[4], q[5]).endVertex();
    }

    @Override public boolean shouldRenderOffScreen(BorneEntity be) { return true; }
}
