package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.LampStyle;
import com.electricity.block.OutletBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Cordons des lampes et des meubles branchés. La fiche est dans le modèle du bloc ; le cordon en part vers le bas, suit le mur,
 * se pose sur ce qu'il trouve (sol, tapis, meuble) et rejoint le pied de l'appareil.
 */
public final class OutletRenderer implements BlockEntityRenderer<OutletBlockEntity> {
    private static final ResourceLocation TEXTURE = ElectricityMod.id("textures/block/cord.png");
    private static final int SIDES = 8;
    private static final double R = 0.0125, STEP = 0.07;

    /** Tracé calculé une fois par seconde : points dans le repère de la prise, et lumière à chaque point. */
    private record Cord(List<Vec3> points, int[] light) {}

    private static final class Drawn {
        long until;
        final List<Cord> cords = new ArrayList<>();
    }

    private static final Map<OutletBlockEntity, Drawn> CACHE = new WeakHashMap<>();

    @Override
    public void render(OutletBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || be.lamps.isEmpty() || fr.lapapeterie.qualityoflife.client.Champ.ombre()) return;
        // Un cordon fait un centimètre d'épaisseur : invisible de loin, et sa boîte tient dans six blocs autour de la prise.
        if (!fr.lapapeterie.qualityoflife.client.Champ.voit(new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(OutletBlockEntity.CORD))
                || be.getBlockPos().distToCenterSqr(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 32 * 32) return;
        List<BlockPos> to = new ArrayList<>();
        for (long l : be.lamps) to.add(BlockPos.of(l));
        Drawn d = CACHE.computeIfAbsent(be, k -> new Drawn());
        long now = level.getGameTime();
        if (now >= d.until || d.cords.size() != to.size() || d.until - now > 20) {
            d.until = now + 20;
            d.cords.clear();
            for (int i = 0; i < to.size(); i++) d.cords.add(lay(level, be, to.get(i), i, to.size()));
        }
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (Cord c : d.cords) tube(pose, v, c);
    }

    /** Pose un cordon : descente le long du mur, puis courbe au sol jusqu'au pied de l'appareil. */
    private static Cord lay(Level level, OutletBlockEntity be, BlockPos to, int index, int count) {
        BlockPos o = be.getBlockPos();
        Direction f = be.getBlockState().getValue(DeviceBlock.FACING);
        Vec3 out = Vec3.atLowerCornerOf(f.getNormal()), side = new Vec3(-out.z, 0, out.x);
        // Bout du manchon de la fiche (voir « plug » dans catalogue.py), un peu écarté s'il y a plusieurs cordons.
        double shift = (index - (count - 1) / 2.0) * 0.03;
        Vec3 a = new Vec3(0.5, 3.5 / 16, 0.5).add(out.scale(-6.5 / 16)).add(side.scale(shift));
        Vec3 foot = new Vec3(to.getX() - o.getX() + 0.5, to.getY() - o.getY(), to.getZ() - o.getZ() + 0.5);
        Vec3 back = new Vec3(a.x - foot.x, 0, a.z - foot.z);
        LampStyle lamp = level.getBlockEntity(to) instanceof LampBlockEntity l && l.getBlockState().getBlock() instanceof com.electricity.block.LampBlock ? l.style() : null;
        // Entrée au bord du pied, du côté de la prise ; un meuble la cache derrière lui.
        Vec3 b = foot.add(back.lengthSqr() < 0.01 ? Vec3.ZERO : back.normalize().scale(lamp == LampStyle.FLOOR_LAMP ? 0 : lamp != null ? 0.2 : 0.42)).add(0, 0.02, 0);

        double base = ground(level, o, a, a.y);
        List<Vec3> p = new ArrayList<>();
        p.add(a.add(0, 0.05, 0));
        p.add(a);
        for (double y = a.y - STEP; y > base + 0.06; y -= STEP) p.add(new Vec3(a.x, y, a.z));
        // Du mou : le cordon part du mur et ondule un peu avant d'arriver.
        Vec3 s = new Vec3(a.x, 0, a.z).add(out.scale(0.04)), e = new Vec3(b.x, 0, b.z);
        double flat = s.distanceTo(e), slack = Math.min(0.35, flat * 0.16) * ((to.hashCode() & 1) == 0 ? 1 : -1);
        Vec3 c1 = s.add(out.scale(Math.min(0.5, flat * 0.4))).add(side.scale(slack)), c2 = e.add(back.lengthSqr() < 0.01 ? Vec3.ZERO : back.normalize().scale(flat * 0.35)).add(side.scale(-slack));
        int n = Math.max(6, (int) (flat * 1.1 / STEP));
        double top = Math.max(a.y, b.y) + 0.1;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            Vec3 q = s.scale(u * u * u).add(c1.scale(3 * u * u * t)).add(c2.scale(3 * u * t * t)).add(e.scale(t * t * t));
            double y = i == n ? b.y : ground(level, o, q, top) + R;
            Vec3 last = p.get(p.size() - 1);
            // Marche ou bord de meuble : le cordon monte ou descend le long.
            for (double h = Math.abs(y - last.y), z = STEP; z < h; z += STEP) p.add(new Vec3(y > last.y ? last.x : q.x, last.y + Math.signum(y - last.y) * z, y > last.y ? last.z : q.z));
            p.add(new Vec3(q.x, y, q.z));
        }
        // Trépied : le cordon remonte au milieu des pieds.
        if (lamp == LampStyle.FLOOR_LAMP) for (double y = STEP; y < 1.05; y += STEP) p.add(b.add(0, y, 0));
        // Arrondit les coudes sans passer sous le sol.
        for (int k = 0; k < 4; k++) for (int i = 2; i < p.size() - 1; i++) {
            Vec3 q = p.get(i), m = p.get(i - 1).add(p.get(i + 1)).scale(0.5);
            Vec3 r = q.scale(0.4).add(m.scale(0.6));
            p.set(i, new Vec3(r.x, Math.max(r.y, base + R), r.z));
        }
        int[] light = new int[p.size()];
        for (int i = 0; i < light.length; i++) light[i] = LevelRenderer.getLightColor(level, o.offset(floor(p.get(i).x), floor(p.get(i).y + 0.03), floor(p.get(i).z)));
        return new Cord(p, light);
    }

    private static int floor(double v) { return (int) Math.floor(v); }

    /** Hauteur de la première surface sous ce point (repère de la prise), sans descendre de plus de six blocs. */
    private static double ground(Level level, BlockPos o, Vec3 q, double from) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        double fx = q.x - Math.floor(q.x), fz = q.z - Math.floor(q.z);
        for (int y = floor(from); y >= floor(from) - 6; y--) {
            m.set(o.getX() + floor(q.x), o.getY() + y, o.getZ() + floor(q.z));
            var shape = level.getBlockState(m).getCollisionShape(level, m);
            double best = Double.NEGATIVE_INFINITY;
            for (var b : shape.toAabbs()) if (fx >= b.minX - 0.01 && fx <= b.maxX + 0.01 && fz >= b.minZ - 0.01 && fz <= b.maxZ + 0.01 && y + b.maxY <= from) best = Math.max(best, y + b.maxY);
            if (best > Double.NEGATIVE_INFINITY) return best;
        }
        return from - 6;
    }

    private static void tube(PoseStack pose, VertexConsumer v, Cord c) {
        var m = pose.last();
        List<Vec3> p = c.points;
        float[][] ring = null;
        double along = 0;
        Vec3 side = null;
        for (int i = 0; i < p.size(); i++) {
            Vec3 d = p.get(Math.min(i + 1, p.size() - 1)).subtract(p.get(Math.max(i - 1, 0))).normalize();
            // Repère transporté : pas de vrille dans les coudes.
            if (side == null) side = Math.abs(d.x) < 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1);
            side = side.subtract(d.scale(side.dot(d))).normalize();
            Vec3 up = side.cross(d);
            float[][] now = new float[SIDES + 1][];
            for (int k = 0; k <= SIDES; k++) {
                double t = 2 * Math.PI * k / SIDES;
                Vec3 n = side.scale(Math.cos(t)).add(up.scale(Math.sin(t)));
                now[k] = new float[]{(float) (p.get(i).x + n.x * R), (float) (p.get(i).y + n.y * R), (float) (p.get(i).z + n.z * R), (float) n.x, (float) n.y, (float) n.z};
            }
            double next = i == 0 ? 0 : along + p.get(i).distanceTo(p.get(i - 1)) * 4;
            if (ring != null) for (int k = 0; k < SIDES; k++) {
                put(v, m, ring[k], k / (float) SIDES, (float) along, c.light[i - 1]);
                put(v, m, ring[k + 1], (k + 1) / (float) SIDES, (float) along, c.light[i - 1]);
                put(v, m, now[k + 1], (k + 1) / (float) SIDES, (float) next, c.light[i]);
                put(v, m, now[k], k / (float) SIDES, (float) next, c.light[i]);
            }
            ring = now;
            along = next;
        }
    }

    private static void put(VertexConsumer v, PoseStack.Pose m, float[] q, float u, float w, int light) {
        v.vertex(m.pose(), q[0], q[1], q[2]).color(255, 255, 255, 255).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(), q[3], q[4], q[5]).endVertex();
    }

    @Override public boolean shouldRenderOffScreen(OutletBlockEntity be) { return true; }
}
