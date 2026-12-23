package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.block.PylonBlock;
import com.electricity.block.PylonBlockEntity;
import com.electricity.block.PylonStyle;
import com.electricity.client.model.Models;
import com.electricity.item.LineItem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.qualityoflife.client.Champ;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fils des lignes aériennes. Les supports, eux, sont dans le maillage des chunks (PylonModel). */
public final class PylonRenderer implements BlockEntityRenderer<PylonBlockEntity> {
    private static final ResourceLocation WIRE = ElectricityMod.id("textures/block/line.png");

    private static boolean seen(BlockPos p, double x0, double y0, double z0, double x1, double y1, double z1) {
        return Champ.voit(new AABB(p.getX() + Math.min(x0, x1), p.getY() + Math.min(y0, y1), p.getZ() + Math.min(z0, z1), p.getX() + Math.max(x0, x1), p.getY() + Math.max(y0, y1), p.getZ() + Math.max(z0, z1)));
    }

    @Override
    public void render(PylonBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockPos pos = be.getBlockPos();
        PylonStyle style = be.style();
        Direction f = be.getBlockState().getValue(DeviceBlock.FACING);
        // Passe d'ombre des shaders : jamais les fils, plus fins qu'un point de l'image d'ombre.
        if (Champ.ombre()) return;
        // Sans l'API de rendu de Fabric, le chunk ne sait pas montrer le support : on le dessine ici.
        if (!RendererAccess.INSTANCE.hasRenderer() && seen(pos, -6, 0, -6, 7, style.height + 1, 7)) {
            int top = style.height > 1 ? LevelRenderer.getLightColor(level, pos.above(style.height)) : light;
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - f.toYRot()));
            pose.translate(-0.5, 0, -0.5);
            VertexConsumer v = buffers.getBuffer(RenderType.cutoutMipped());
            for (BakedQuad q : Models.quads(style.id, "pylon")) v.putBulkData(pose.last(), q, 1, 1, 1, top, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        for (long l : be.lines) {
            BlockPos o = BlockPos.of(l);
            // Une seule des deux extrémités dessine la ligne ; si l'autre n'est pas chargée chez le joueur, celle-ci s'en charge.
            if (pos.asLong() > l && level.getBlockEntity(o) instanceof PylonBlockEntity) continue;
            BlockPos d = o.subtract(pos);
            if (!seen(pos, Math.min(0, d.getX()) - 6, Math.min(0, d.getY()) - 4, Math.min(0, d.getZ()) - 6, Math.max(0, d.getX()) + 7, Math.max(0, d.getY()) + 26, Math.max(0, d.getZ()) + 7)) continue;
            var s = level.getBlockState(o);
            if (s.getBlock() instanceof PylonBlock b) line(pose, buffers, level, pos, style, f, o, b.style, s.getValue(DeviceBlock.FACING));
            else line(pose, buffers, level, pos, style, f, o, style, f);
        }
        preview(be, partial, pose, buffers, style, f);
    }

    /** La bobine en main : un fil suit le joueur depuis le support choisi. */
    private static void preview(PylonBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, PylonStyle style, Direction f) {
        var p = Minecraft.getInstance().player;
        if (p == null || !be.getBlockPos().equals(LineItem.from(p.getMainHandItem()))) return;
        Vec3 hand = p.getEyePosition(partial).add(p.getViewVector(partial).scale(0.8)).add(0, -0.45, 0), o = Vec3.atLowerCornerOf(be.getBlockPos());
        wire(pose, buffers, be.getLevel(), be.getBlockPos(), style.hook(style.wires() / 2, f), hand.subtract(o));
    }

    private static void line(PoseStack pose, MultiBufferSource buffers, Level level, BlockPos a, PylonStyle sa, Direction fa, BlockPos b, PylonStyle sb, Direction fb) {
        Vec3 gap = Vec3.atLowerCornerOf(b.subtract(a));
        int n = Math.min(sa.wires(), sb.wires());
        // Le support d'en face peut être tourné dans l'autre sens : on garde l'ordre qui ne croise pas les fils.
        double same = 0, back = 0;
        for (int i = 0; i < n; i++) {
            Vec3 h = sa.hook(pick(i, n, sa.wires()), fa);
            same += h.distanceTo(sb.hook(pick(i, n, sb.wires()), fb).add(gap));
            back += h.distanceTo(sb.hook(pick(n - 1 - i, n, sb.wires()), fb).add(gap));
        }
        for (int i = 0; i < n; i++) wire(pose, buffers, level, a, sa.hook(pick(i, n, sa.wires()), fa), sb.hook(pick(same <= back ? i : n - 1 - i, n, sb.wires()), fb).add(gap));
    }

    /** Fil i sur n, réparti sur les accroches d'un support qui en a davantage. */
    private static int pick(int i, int n, int all) { return n == 1 ? all / 2 : Math.round(i * (all - 1F) / (n - 1)); }

    /** Fil tendu : une chaînette faite de bandes tournées vers la caméra, épaissies de loin pour ne pas scintiller. */
    private static void wire(PoseStack pose, MultiBufferSource buffers, Level level, BlockPos at, Vec3 a, Vec3 b) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(at.getX(), at.getY(), at.getZ()), along = b.subtract(a);
        double length = along.length(), sag = Math.min(4, length * length * 0.0011 + length * 0.008);
        if (length < 0.05) return;
        // De loin, la courbe se voit moins : moins de morceaux.
        double far = Math.max(0, cam.distanceTo(a.add(b).scale(0.5)) - length / 2);
        int n = Math.max(3, (int) (Math.min(22, length / 4 + 4) / (far > 90 ? 2.5 : far > 40 ? 1.6 : 1)));
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(WIRE));
        var m = pose.last();
        int light = LightTexture.pack(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at.offset((int) Math.floor(a.x), (int) Math.floor(a.y), (int) Math.floor(a.z))), 15);
        Vec3 last = null, side = null;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            Vec3 q = a.add(along.scale(t)).add(0, -4 * sag * t * (1 - t), 0), dir = along.add(0, -4 * sag * (1 - 2 * t), 0), eye = cam.subtract(q), r = dir.cross(eye);
            r = r.lengthSqr() < 1e-9 ? new Vec3(0, 0.02, 0) : r.normalize().scale(Math.max(0.011, Math.min(0.09, eye.length() * 0.0013)));
            if (last != null) {
                put(v, m, last.subtract(side), 0, 0, light);
                put(v, m, last.add(side), 1, 0, light);
                put(v, m, q.add(r), 1, 1, light);
                put(v, m, q.subtract(r), 0, 1, light);
            }
            last = q;
            side = r;
        }
    }

    private static void put(VertexConsumer v, PoseStack.Pose m, Vec3 p, float u, float w, int light) {
        v.vertex(m.pose(), (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(), 0, 1, 0).endVertex();
    }

    @Override public boolean shouldRenderOffScreen(PylonBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 256; }
}
