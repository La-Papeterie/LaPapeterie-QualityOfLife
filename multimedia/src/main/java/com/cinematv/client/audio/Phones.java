package com.cinematv.client.audio;

import com.cinematv.block.ClubDeviceBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Casque du DJ : il entend une platine avant le curseur de volume et le crossfader, pour préparer sa transition.
 * Tout se passe dans le son de ce joueur : rien n'est envoyé, les enceintes des autres ne changent pas.
 */
public final class Phones {
    /**
     * @param one une seule oreille : la platine à gauche, la salle à droite
     * @param level volume du casque, 0 à 1
     * @param blend 0 = la platine seule, 1 = la salle seule
     */
    public record State(BlockPos booth, boolean a, boolean b, boolean one, float level, float blend) {
        boolean hears(BlockPos pos, int slot) { return (slot == 1 && a || slot == 2 && b) && booth.equals(pos); }
    }

    private static final double RANGE = 8;
    /** Null : casque coupé. */
    public static volatile State state;

    /** Le casque reste branché à la table : il se coupe si le joueur s'éloigne ou si un autre prend la main. */
    static void tick() {
        State s = state;
        if (s == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getBlockEntity(s.booth) instanceof ClubDeviceBlockEntity b)
                || !mc.player.getUUID().equals(b.djController) || s.booth.distToCenterSqr(mc.player.position()) > RANGE * RANGE) state = null;
    }

    /** Remplace le son de la salle par celui du casque ; {@code k0} à {@code k1} : fondu, sans claquement. */
    static void mix(float[] room, float[] cue, State s, float k0, float k1) {
        int n = room.length / 2;
        for (int f = 0; f < n; f++) {
            float k = k0 + (k1 - k0) * f / n, rl = room[f * 2], rr = room[f * 2 + 1], cl = cue[f * 2] * s.level, cr = cue[f * 2 + 1] * s.level, l, r;
            if (s.one) {
                float all = (rl + rr) / 2;
                l = (cl + cr) / 2 * (1 - s.blend) + all * s.blend;
                r = all;
            } else {
                l = cl * (1 - s.blend) + rl * s.blend;
                r = cr * (1 - s.blend) + rr * s.blend;
            }
            room[f * 2] = rl + (l - rl) * k;
            room[f * 2 + 1] = rr + (r - rr) * k;
        }
    }

    private Phones() {}
}
