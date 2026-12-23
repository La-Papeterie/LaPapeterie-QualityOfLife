package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.CableBlock;
import com.electricity.block.CablePath;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.SwitchBlockEntity;
import com.electricity.grid.CableType;
import com.electricity.grid.Node;
import com.electricity.grid.Solver;
import com.electricity.item.ToolCaseItem;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Avec le multimètre ou la mallette en main : le réseau, visible à travers les murs, coloré par circuit, avec le sens du courant. */
public final class GridView {
    /** Couleurs des douze circuits, les mêmes que dans l'écran du tableau. */
    public static final int[] CIRCUIT = {0xFFD54A, 0x4AA8FF, 0xFF7A3C, 0x55D68A, 0xC77DFF, 0x37D3D0, 0xFF6FA8, 0xA6D94A, 0x8C9BFF, 0xFFB13C, 0x5CE0B0, 0xE58CFF};
    private static final int SUPPLY = 0xFFFFFF, DEAD = 0x7C8794, HOT = 0xFF3020, ORPHAN = 0xFF9A20;

    private record Seen(BlockPos pos, Node.Kind kind, int mask, int to, int circuit, CableType cable, float volts, float amps, int temp) {}

    private static final class Beam extends RenderType {
        private Beam() { super("", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {}); }

        static final RenderType THROUGH = create("electricity_grid", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 16, false, true, CompositeState.builder()
                .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }

    private static List<Seen> seen = List.of();
    private static List<SwitchBlockEntity> switches = List.of();
    private static boolean showing;
    private static int ticks;

    private GridView() {}

    static void receive(FriendlyByteBuf b) {
        List<Seen> in = new ArrayList<>();
        for (int n = b.readVarInt(); n > 0; n--) {
            in.add(new Seen(BlockPos.of(b.readLong()), Node.Kind.values()[b.readByte()], b.readByte(), b.readByte(), b.readByte(), CableType.values()[b.readByte()], b.readShort() / 10F, b.readShort() / 100F, b.readShort()));
        }
        Minecraft.getInstance().execute(() -> seen = in);
    }

    static void tick(Minecraft mc) {
        boolean on = mc.player != null && mc.level != null && ElectricityMod.seesGrid(mc.player);
        showing = on;
        if (!on) {
            seen = List.of();
            switches = List.of();
        } else if (ticks++ % 10 == 0) {
            List<SwitchBlockEntity> found = new ArrayList<>();
            entities(mc, 2, be -> { if (be instanceof SwitchBlockEntity s) found.add(s); });
            switches = found;
        }
    }

    private static void entities(Minecraft mc, int r, java.util.function.Consumer<net.minecraft.world.level.block.entity.BlockEntity> f) {
        var c = mc.player.chunkPosition();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            var chunk = mc.level.getChunkSource().getChunk(c.x + x, c.z + z, false);
            if (chunk != null) List.copyOf(chunk.getBlockEntities().values()).forEach(f);
        }
    }

    private static int color(Seen s) {
        if (s.kind == Node.Kind.CABLE && (s.temp > Solver.SMOKE || s.amps > s.cable.maxAmps)) return System.currentTimeMillis() / 250 % 2 == 0 ? HOT : 0xFFB0A0;
        if (s.volts < 1) return DEAD;
        if (s.kind == Node.Kind.CABLE) return s.circuit < 0 ? SUPPLY : CIRCUIT[s.circuit % 12];
        return s.kind.load() ? CIRCUIT[s.circuit % 12] : SUPPLY;
    }

    static void render() {
        Minecraft mc = Minecraft.getInstance();
        if (!showing || mc.player == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer v = buffers.getBuffer(Beam.THROUGH);
        Vec3 cam = LightPass.camera;
        Matrix4f m = LightPass.VIEW;
        float pulse = System.currentTimeMillis() % 900 / 900F;
        for (Seen s : seen) {
            float x = (float) (s.pos.getX() + 0.5 - cam.x), y = (float) (s.pos.getY() + 0.5 - cam.y), z = (float) (s.pos.getZ() + 0.5 - cam.z);
            float far = (float) Math.sqrt(x * x + y * y + z * z), fade = Math.max(0.15F, Math.min(1, (26 - far) / 10));
            int c = color(s);
            if (s.kind == Node.Kind.CABLE && mc.level.getBlockState(s.pos).getBlock() instanceof CableBlock) {
                var state = mc.level.getBlockState(s.pos);
                float r = Math.max(0.03F, (float) s.cable.radius / 16 * 1.25F);
                float ox = x - 0.5F, oy = y - 0.5F, oz = z - 0.5F;
                float[] home = CablePath.rest(state);
                float hx = ox + home[0] / 16, hy = oy + home[1] / 16, hz = oz + home[2] / 16, k = r * 1.35F;
                box(v, m, hx - k, hy - k, hz - k, hx + k, hy + k, hz + k, c, 0.6F * fade);
                for (CablePath.Arm arm : CablePath.arms(mc.level, s.pos, state)) {
                    List<float[]> path = arm.points();
                    for (int i = 0; i < path.size() - 1; i++) beam(v, m, ox, oy, oz, path.get(i), path.get(i + 1), r, c, 0.5F * fade);
                    if (arm.dir().get3DDataValue() == s.to && s.amps > 0.005F) {
                        // Une impulsion qui glisse vers le voisin où va le courant, et finit chez lui.
                        List<float[]> way = new ArrayList<>(path);
                        BlockPos np = s.pos.relative(arm.dir());
                        var next = mc.level.getBlockState(np);
                        if (arm.joined() && next.getBlock() instanceof CableBlock) for (CablePath.Arm o : CablePath.arms(mc.level, np, next)) if (o.dir() == arm.dir().getOpposite()) {
                            for (int i = o.points().size() - 2; i >= 0; i--) {
                                float[] q = o.points().get(i);
                                way.add(new float[]{q[0] + 16 * arm.dir().getStepX(), q[1] + 16 * arm.dir().getStepY(), q[2] + 16 * arm.dir().getStepZ()});
                            }
                        }
                        float[] at = along(way, pulse);
                        float px = ox + at[0] / 16, py = oy + at[1] / 16, pz = oz + at[2] / 16, q = r * 1.7F;
                        box(v, m, px - q, py - q, pz - q, px + q, py + q, pz + q, 0xFFFFFF, 0.85F * fade);
                    }
                }
            } else {
                // Une lampe à poser prend son courant à une prise, pas dans un câble.
                boolean plugged = s.kind == Node.Kind.LAMP && mc.level.getBlockEntity(s.pos) instanceof LampBlockEntity l && l.outlet != 0;
                boolean lost = s.kind.load() && s.volts < 1 && s.mask == 0 && !plugged;
                frame(v, m, x, y, z, 0.36F, lost ? ORPHAN : plugged ? SUPPLY : c, (plugged ? 0.35F : 0.8F) * fade);
            }
        }
        ItemStack tool = mc.player.getMainHandItem().is(ElectricityMod.TOOL_CASE) ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
        if (tool.is(ElectricityMod.TOOL_CASE)) {
            BlockPos sel = ToolCaseItem.selected(tool);
            for (SwitchBlockEntity sw : switches) for (int k = 0; k < 2; k++) for (long l : sw.links[k]) {
                boolean mine = sw.getBlockPos().equals(sel) && k == ToolCaseItem.key(tool);
                thread(v, m, sw.getBlockPos().getCenter().subtract(cam), BlockPos.of(l).getCenter().subtract(cam), mine ? 0x40FF90 : 0x40C8FF, mine ? 0.95F : 0.45F, pulse);
            }
            if (sel != null) {
                Vec3 p = sel.getCenter().subtract(cam);
                frame(v, m, (float) p.x, (float) p.y, (float) p.z, 0.42F + 0.04F * (float) Math.sin(pulse * 6.283), 0x40FF90, 1);
            }
        }
        // « Sans test de profondeur » ne le coupe pas s'il était déjà actif.
        RenderSystem.disableDepthTest();
        buffers.endBatch(Beam.THROUGH);
        RenderSystem.enableDepthTest();
    }

    /** Point à la fraction t d'un tracé. */
    private static float[] along(List<float[]> path, float t) {
        float total = 0;
        for (int i = 0; i < path.size() - 1; i++) total += gap(path.get(i), path.get(i + 1));
        float left = total * t;
        for (int i = 0; i < path.size() - 1; i++) {
            float[] a = path.get(i), b = path.get(i + 1);
            float d = gap(a, b);
            if (left <= d && d > 0) {
                float k = left / d;
                return new float[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
            }
            left -= d;
        }
        return path.get(path.size() - 1);
    }

    private static float gap(float[] a, float[] b) { return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])); }

    /** Barre lumineuse entre deux points d'un bloc (en pixels), droite ou en biais. */
    private static void beam(VertexConsumer v, Matrix4f m, float ox, float oy, float oz, float[] a, float[] b, float r, int c, float alpha) {
        org.joml.Vector3f p = new org.joml.Vector3f(ox + a[0] / 16, oy + a[1] / 16, oz + a[2] / 16), q = new org.joml.Vector3f(ox + b[0] / 16, oy + b[1] / 16, oz + b[2] / 16), t = new org.joml.Vector3f(q).sub(p);
        if (t.length() < 1e-4F) return;
        t.normalize();
        org.joml.Vector3f u = (Math.abs(t.y) < 0.9F ? new org.joml.Vector3f(0, 1, 0) : new org.joml.Vector3f(1, 0, 0)).cross(t).normalize().mul(r), w = new org.joml.Vector3f(t).cross(u).normalize().mul(r);
        float cr = (c >> 16 & 255) / 255F, cg = (c >> 8 & 255) / 255F, cb = (c & 255) / 255F;
        int[][] k = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            int[] e = k[i], f = k[(i + 1) % 4];
            corner(v, m, p, u, w, e, cr, cg, cb, alpha);
            corner(v, m, p, u, w, f, cr, cg, cb, alpha);
            corner(v, m, q, u, w, f, cr, cg, cb, alpha);
            corner(v, m, q, u, w, e, cr, cg, cb, alpha);
        }
    }

    private static void corner(VertexConsumer v, Matrix4f m, org.joml.Vector3f p, org.joml.Vector3f u, org.joml.Vector3f w, int[] k, float r, float g, float b, float a) {
        v.vertex(m, p.x + u.x * k[0] + w.x * k[1], p.y + u.y * k[0] + w.y * k[1], p.z + u.z * k[0] + w.z * k[1]).color(r, g, b, a).endVertex();
    }

    /** Fil lumineux en pointillés qui avancent, de l'interrupteur vers la lampe. */
    private static void thread(VertexConsumer v, Matrix4f m, Vec3 a, Vec3 b, int c, float alpha, float pulse) {
        double len = a.distanceTo(b);
        int n = (int) Math.max(2, len * 2.5);
        for (int i = 0; i < n; i++) {
            Vec3 p = a.lerp(b, (i + pulse) / n);
            float r = 0.028F;
            box(v, m, (float) p.x - r, (float) p.y - r, (float) p.z - r, (float) p.x + r, (float) p.y + r, (float) p.z + r, c, alpha);
        }
    }

    private static void frame(VertexConsumer v, Matrix4f m, float x, float y, float z, float h, int c, float a) {
        float t = 0.014F;
        for (int i = 0; i < 4; i++) {
            float p = (i & 1) == 0 ? -h : h, q = (i & 2) == 0 ? -h : h;
            box(v, m, x - h, y + p - t, z + q - t, x + h, y + p + t, z + q + t, c, a);
            box(v, m, x + p - t, y - h, z + q - t, x + p + t, y + h, z + q + t, c, a);
            box(v, m, x + p - t, y + q - t, z - h, x + p + t, y + q + t, z + h, c, a);
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int c, float a) {
        float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, b = (c & 255) / 255F;
        float[][] f = {{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0},
                {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}};
        for (float[] q : f) for (int i = 0; i < 12; i += 3) v.vertex(m, q[i], q[i + 1], q[i + 2]).color(r, g, b, a).endVertex();
    }
}
