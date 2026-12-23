package com.electricity.compat;

import com.cinematv.block.CinemaDeviceBlock;
import com.cinematv.block.CinemaDeviceBlockEntity;
import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.StageLightBlock;
import com.cinematv.block.StageLightBlockEntity;
import com.cinematv.client.AudioLink;
import com.cinematv.client.DjFx;
import com.electricity.client.LightPass;
import com.electricity.item.Bulb;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Lumière colorée des appareils de cinéma et de boîte de nuit de Quality of Life : là où un laser, une lyre ou un projecteur touche une surface,
 * et autour des stroboscopes, néons et dalles. Les faisceaux sont relevés pendant leur dessin (compat.mixin.FxMixin), donc toujours en rythme.
 * À ne charger que si son module Multimédia est présent, côté client.
 */
public final class ClubLights {
    private static final Set<CinemaDeviceBlockEntity> OLD = ConcurrentHashMap.newKeySet();
    /** Niveau montré des anciennes lampes de cinéma : le bloc change par paliers. */
    private static final Map<CinemaDeviceBlockEntity, float[]> SHOWN = new WeakHashMap<>();
    private static long last;

    /** Faisceau en cours de dessin. */
    private static int rgb;
    private static float power, r0, r1;
    private static boolean open;
    /** Dernier impact, pour le projecteur de scène qui dessine lui-même son faisceau. */
    private static Vec3 at, wall, dir;
    private static float free;

    private ClubLights() {}

    public static void init() {
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> { if (be instanceof CinemaDeviceBlockEntity d && d.kind().light()) OLD.add(d); });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> { if (be instanceof CinemaDeviceBlockEntity d) OLD.remove(d); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> OLD.clear());
        LightPass.SOURCES.add(ClubLights::old);
    }

    // ---------------------------------------------------------------- anciennes lampes de cinéma

    private static void old(List<LightPass.Light> out) {
        var level = Minecraft.getInstance().level;
        long now = System.nanoTime();
        float k = 1 - (float) Math.exp(-Math.min(0.2, (now - last) / 1e9) / 0.3);
        last = now;
        for (CinemaDeviceBlockEntity d : OLD) {
            if (d.isRemoved() || d.getLevel() != level) {
                OLD.remove(d);
                continue;
            }
            BlockState s = d.getBlockState();
            float target = s.getValue(CinemaDeviceBlock.LEVEL) / 15F;
            float[] v = SHOWN.computeIfAbsent(d, x -> new float[]{target});
            v[0] += (target - v[0]) * k;
            if (v[0] < 0.01F) continue;
            Direction f = s.getValue(CinemaDeviceBlock.FACING);
            BlockPos p = d.getBlockPos();
            var kind = d.kind();
            boolean strip = kind == CinemaDeviceBlock.Kind.LED_STEP || kind == CinemaDeviceBlock.Kind.LED_CORNICE;
            if (strip && !LightPass.speaks(level, p, f)) continue;
            Vec3 a = switch (kind) {
                case LED_STEP -> front(p, f, 0.6, s.getValue(CinemaDeviceBlock.BASE) == 0 ? 0.12 : -0.35);
                case LED_CORNICE -> front(p, f, -0.28, 0.9);
                case SCONCE -> front(p, f, -0.25, 0.5);
                default -> front(p, f, 0, 0.85);
            };
            float force = (float) Math.pow(v[0], 2.5) * (kind == CinemaDeviceBlock.Kind.LED_STEP ? 0.5F : 1);
            out.add(Bulb.kelvin(d.rgb) > 0 ? LightPass.white(p, a, d.rgb, force, false) : LightPass.colored(p, a, d.rgb, force, false, false));
        }
    }

    /** Point du bloc, avancé du centre vers l'avant et à cette hauteur. */
    private static Vec3 front(BlockPos p, Direction f, double ahead, double y) { return new Vec3(p.getX() + 0.5 + f.getStepX() * ahead, p.getY() + y, p.getZ() + 0.5 + f.getStepZ() * ahead); }

    // ---------------------------------------------------------------- faisceaux

    /** Un cône ou un rayon va être dessiné. */
    public static void beam(int color, float strength, float from, float to) {
        rgb = color;
        power = strength;
        r0 = from;
        r1 = to;
        open = true;
    }

    /** Il s'arrête ici : longueur parcourue sur la longueur prévue. */
    public static void hit(double x, double y, double z, float dx, float dy, float dz, float length, float max) {
        dir = new Vec3(dx, dy, dz);
        Vec3 p = new Vec3(x + dx * length, y + dy * length, z + dz * length);
        // Face touchée : l'axe dont la coordonnée tombe juste.
        double a = off(p.x), b = off(p.y), c = off(p.z);
        wall = a <= b && a <= c ? new Vec3(-Math.signum(dx), 0, 0) : b <= c ? new Vec3(0, -Math.signum(dy), 0) : new Vec3(0, 0, -Math.signum(dz));
        at = p;
        free = length;
        if (!open) return;
        open = false;
        float k = length / max, core = r0 + (r1 - r0) * k;
        // Rayon fin : un point vif et une petite lueur autour. Cône : une vraie tache.
        if (core < 0.05F) spot(0.45F, 0.07F, 2.8F, rgb, Math.min(1, power));
        else spot(1.1F, core * 1.25F, 5 + core * 3, rgb, Math.min(1.4F, power * 2.4F) * (1 - 0.5F * k));
    }

    /** La lueur part d'un peu au-dessus de la surface, pour s'étaler dessus. */
    private static void spot(float lift, float core, float reach, int color, float force) { LightPass.spot(new LightPass.Spot(at.add(wall.scale(lift)), wall, lift, dir, core, reach, color, force)); }

    public static void miss() {
        open = false;
        at = null;
    }

    private static double off(double v) { return Math.abs(v - Math.rint(v)); }

    /** Projecteur de scène, une fois dessiné. */
    public static void stage(StageLightBlockEntity be) {
        if (at == null) return;
        BlockState s = be.getBlockState();
        float i = 0.03F + 0.97F * be.smoothed, len = StageLightBlockEntity.BEAM_LENGTH * (0.6F + 0.4F * i), core = 0.14F + (0.46F + 1.4F * i) * free / len;
        int id = s.getValue(StageLightBlock.COLOR);
        spot(1.2F, core * 1.2F, 5 + core * 2, id == StageLightBlock.RAINBOW ? Mth.hsvToRgb(System.currentTimeMillis() % 6000 / 6000F, 1, 1) : DyeColor.byId(id).getFireworkColor(), 1.2F * i);
    }

    // ---------------------------------------------------------------- appareils qui éclairent autour d'eux

    public static void device(ClubDeviceBlockEntity be) {
        BlockState s = be.getBlockState();
        if (!(s.getBlock() instanceof ClubDeviceBlock b)) return;
        long now = System.currentTimeMillis();
        BlockPos p = be.getBlockPos();
        Direction f = s.getValue(ClubDeviceBlock.FACING);
        boolean hanging = ClubDeviceBlock.pendu(s);
        int id = s.getValue(ClubDeviceBlock.COLOR);
        switch (b.kind) {
            case STROBE -> flash(p, front(p, f, 0, hanging ? 0.5 : 0.6), AudioLink.color(id, now, 0), 3 * be.smoothed);
            case FLAME_MACHINE -> { if (DjFx.active(p)) flash(p, front(p, f, 0, 1.8), 0xFF8A30, 1.1F + 0.25F * (float) Math.sin(now / 37.0)); }
            case NEON_TUBE, NEON_SIGN, NEON_LOGO -> {
                if (b.kind == ClubDeviceBlock.Kind.NEON_TUBE && !LightPass.speaks(be.getLevel(), p, f)) return;
                Vec3 a = b.kind == ClubDeviceBlock.Kind.NEON_TUBE ? front(p, f, 0, hanging ? 0.75 : 0.25) : front(p, f, -0.15, 0.5);
                flash(p, a, AudioLink.color(id, now, (p.getX() + p.getZ()) * 0.06F), (b.kind == ClubDeviceBlock.Kind.NEON_TUBE ? 0.9F : 0.7F) * level(be, s));
            }
            case BAR_COUNTER, BAR_SHELF, GLASS_SHELF -> LightPass.spot(new LightPass.Spot(front(p, f, b.kind == ClubDeviceBlock.Kind.BAR_COUNTER ? 0.75 : 0.3, 0.45), Vec3.ZERO, 0, Vec3.ZERO, 0, 2.4F, AudioLink.color(id, now, (p.getX() + p.getZ()) * 0.06F), 0.8F * level(be, s)));
            case LED_FLOOR -> {
                var mode = AudioLink.effective(s.getValue(ClubDeviceBlock.MODE));
                var e = AudioLink.forMode(be, s.getValue(ClubDeviceBlock.MODE));
                if (e == null || !be.getLevel().getBlockState(p.above()).isAir()) return;
                // Même vague ou même damier que la dalle.
                boolean on = (p.getX() + p.getZ() + e.beats & 1) == 0;
                float v = mode == StageLightBlock.Mode.BASS ? be.smoothed * (0.35F + 0.65F * (0.5F + 0.5F * (float) Math.sin(now / 250.0 - (p.getX() + p.getZ()) * 0.8))) : on ? 0.25F + 0.75F * be.smoothed : 0.08F;
                int c = AudioLink.color(id, now, id == StageLightBlock.RAINBOW ? (p.getX() * 7 + p.getZ() * 3 + e.beats) % 12 / 12F : 0);
                LightPass.spot(new LightPass.Spot(front(p, f, 0, 1.45), new Vec3(0, 1, 0), 0.45F, Vec3.ZERO, 0, 2.6F, c, 0.55F * v));
            }
            default -> {}
        }
    }

    private static void flash(BlockPos p, Vec3 at, int rgb, float power) { LightPass.flash(LightPass.colored(p, at, rgb, power, false, true)); }

    /** Niveau des néons et du bar : doux sans musique, vivant avec elle. */
    private static float level(ClubDeviceBlockEntity be, BlockState s) { return AudioLink.forMode(be, s.getValue(ClubDeviceBlock.MODE)) == null ? 0.55F : 0.28F + 0.72F * be.smoothed; }
}
