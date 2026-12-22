package com.cinematv.client.audio;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlock;
import com.cinematv.block.SoundFx;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.client.cinema.CinemaClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Donne sa voie à chaque enceinte Atmos d'après sa place par rapport à l'écran, et comble les voies avant absentes par l'écran lui-même. */
final class AtmosRoom {
    private static final SoundFx NEUTRAL = new SoundFx();

    static void place(BlockPos source, List<ClubDeviceBlockEntity> found, List<AudioEngine.SpeakerPlan> out, Vec3 ear, boolean alone) {
        var level = Minecraft.getInstance().level;
        BlockPos sc = CinemaClient.screen(source);
        Vec3 screen = Vec3.atCenterOf(sc == null ? source : sc), fwd = null;
        float half = 4;
        if (sc != null && level.getBlockState(sc).hasProperty(ScreenBlock.FACING)) {
            Direction f = level.getBlockState(sc).getValue(ScreenBlock.FACING);
            fwd = new Vec3(-f.getStepX(), 0, -f.getStepZ()); // du public vers l'écran
            if (level.getBlockEntity(sc) instanceof VideoScreenBlockEntity v) {
                half = v.width * 0.4f;
                screen = screen.add(0, v.height * 0.45, 0);
            }
        }
        // Point d'écoute de référence : au milieu des enceintes, en profondeur
        double depth = 0;
        if (fwd == null) fwd = new Vec3(0, 0, -1);
        for (ClubDeviceBlockEntity b : found) {
            Vec3 d = Vec3.atCenterOf(b.getBlockPos()).subtract(screen);
            depth = Math.max(depth, -d.dot(fwd));
        }
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x), ref = screen.subtract(fwd.scale(Math.max(4, depth * 0.55)));
        int[] feeds = new int[found.size()], count = new int[Atmos.FEEDS];
        double[] az = new double[found.size()];
        for (int i = 0; i < feeds.length; i++) {
            ClubDeviceBlockEntity b = found.get(i);
            Vec3 d = Vec3.atCenterOf(b.getBlockPos()).subtract(ref);
            double x = d.dot(right), z = d.dot(fwd), a = Math.atan2(x, z), deg = Math.abs(Math.toDegrees(a));
            az[i] = a;
            boolean r = x > 0;
            feeds[i] = b.kind() == ClubDeviceBlock.Kind.ATMOS_SUB ? Atmos.LFE
                    : b.getBlockState().getValue(ClubDeviceBlock.HANGING) ? r ? Atmos.HR : Atmos.HL
                    : deg < 8 ? Atmos.C : deg < 52 ? r ? Atmos.FR : Atmos.FL : deg < 125 ? r ? Atmos.SR : Atmos.SL : r ? Atmos.BR : Atmos.BL;
            count[feeds[i]]++;
        }
        for (int i = 0; i < feeds.length; i++) {
            ClubDeviceBlockEntity b = found.get(i);
            float g = b.gainAt(ear) / (float) Math.sqrt(count[feeds[i]]);
            out.add(plan(b.getBlockPos(), Vec3.atCenterOf(b.getBlockPos()), ear, g, b.speakerFx, feeds[i], az[i]));
        }
        // Voies avant sans enceinte : elles sortent de l'écran (sans ça, on perdrait les voix). Inutile si d'autres enceintes jouent déjà tout
        if (!alone) return;
        float g = 0;
        for (ClubDeviceBlockEntity b : found) g = Math.max(g, b.gainAt(ear));
        if (count[Atmos.C] == 0) out.add(plan(source, screen, ear, g, NEUTRAL, Atmos.C, 0));
        if (count[Atmos.FL] == 0) out.add(plan(source, screen.subtract(right.scale(half)), ear, g, NEUTRAL, Atmos.FL, -0.5));
        if (count[Atmos.FR] == 0) out.add(plan(source, screen.add(right.scale(half)), ear, g, NEUTRAL, Atmos.FR, 0.5));
        if (count[Atmos.LFE] == 0) out.add(plan(source, screen.subtract(0, 1, 0), ear, g * 0.6f, NEUTRAL, Atmos.LFE, 0));
    }

    private static AudioEngine.SpeakerPlan plan(BlockPos key, Vec3 at, Vec3 ear, float gain, SoundFx fx, int feed, double az) {
        Vec3 d = at.subtract(ear);
        double l = Math.max(0.5, d.length());
        d = d.scale(1 / l);
        // Une salle garde le même niveau partout, à peu près : on sent la distance sans perdre les voix au fond
        gain *= feed == Atmos.LFE ? 1 : (float) Math.max(0.55, Math.min(1.25, 1.35 - l / 28));
        return new AudioEngine.SpeakerPlan(key.immutable(), gain, 0, fx, new Atmos.Spot(feed, (float) d.x, (float) d.y, (float) d.z, (float) az));
    }

    private AtmosRoom() {}
}
