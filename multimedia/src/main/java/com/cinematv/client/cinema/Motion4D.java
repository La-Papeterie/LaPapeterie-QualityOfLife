package com.cinematv.client.cinema;

import com.cinematv.ClientConfig;
import com.cinematv.block.DecorBlock;
import com.cinematv.client.audio.AudioEngine;
import com.cinematv.entity.SeatEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

/** Siège 4D : la vue tremble avec les basses du film et se penche un peu sur les plus fortes. Rien hors d'un siège 4D. */
public final class Motion4D {
    /** Force réglée pour la salle la plus proche, 0 à 1. */
    public static float strength;
    private static float level, lean;

    /** À chaque image, juste après Camera.setup ; renvoie le roulis (degrés). */
    public static float roll(Camera cam) {
        var p = Minecraft.getInstance().player;
        float want = 0;
        if (p != null && strength > 0 && ClientConfig.MOTION.get() && p.getVehicle() instanceof SeatEntity s
                && p.level().getBlockState(s.blockPosition()).getBlock() instanceof DecorBlock d && d.kind == DecorBlock.Kind.CINEMA_SEAT_4D)
            want = AudioEngine.rumble * strength;
        level += (want - level) * 0.25f;
        lean += (want - lean) * 0.03f;
        if (level < 0.004f) return 0;
        double t = System.nanoTime() / 1e9;
        float yaw = (float) (Math.sin(t * 83) * 0.16 + Math.sin(t * 57 + 1) * 0.1) * level;
        float pitch = (float) (Math.sin(t * 97 + 2) * 0.24 + Math.sin(t * 61) * 0.12) * level - lean * 0.7f;
        cam.setRotation(cam.getYRot() + yaw, cam.getXRot() + pitch);
        return (float) (Math.sin(t * 71 + 3) * 0.22 * level + Math.sin(t * 1.7) * 0.5 * lean);
    }

    private Motion4D() {}
}
