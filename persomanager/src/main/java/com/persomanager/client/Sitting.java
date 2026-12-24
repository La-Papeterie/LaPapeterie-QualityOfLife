package com.persomanager.client;

import com.cinematv.entity.SeatEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Positions assises : en tailleur, jambes allongées, genoux repliés, au bord du vide, aux toilettes. Fondues l'une dans l'autre. */
final class Sitting {
    private Sitting() {}

    /** Buste (x, y, z), tête (x, z), puis 4 valeurs par membre : bras droit, bras gauche, jambe droite, jambe gauche. */
    static final int N = 21;

    static void pose(PlayerModel<?> m, PlayerAnim.Input in, PlayerAnim.State s, float t, float dt) {
        boolean on = in.seat > 0 && in.ride;
        if (on) {
            float[] to = target(in.seat, t, in.push);
            float k = s.seat < 0.02f ? 1 : 1 - (float) Math.exp(-dt * 11);
            for (int i = 0; i < N; i++) s.sit[i] += (to[i] - s.sit[i]) * k;
        }
        s.seat += ((on ? 1 : 0) - s.seat) * (1 - (float) Math.exp(-dt * 10));
        if (s.seat < 0.01f) return;
        float w = s.seat * s.own;
        float[] p = s.sit;
        // les hanches ne bougent pas : c'est le haut du buste qui se déplace
        float sin = Mth.sin(p[0]), cos = Mth.cos(p[0]), y = 12 - 12 * cos, z = -12 * sin;
        set(m.body, p[0], p[1], p[2], w);
        m.body.y = Mth.lerp(w, m.body.y, y);
        m.body.z = Mth.lerp(w, m.body.z, z);
        m.head.y = Mth.lerp(w, m.head.y, y);
        m.head.z = Mth.lerp(w, m.head.z, z);
        m.head.xRot += p[3] * w;
        m.head.zRot += p[4] * w;
        if (in.seat >= SeatEntity.BACK && in.seat <= SeatEntity.BELLY || in.seat == SeatEntity.INCONSCIENT) { // la tête repose : elle ne suit qu'un peu le regard
            m.head.xRot = Mth.lerp(w, m.head.xRot, p[3]);
            m.head.yRot = Mth.lerp(w, m.head.yRot, in.seat == SeatEntity.BELLY ? 1.15f : m.head.yRot * 0.4f); // sur le ventre, la joue sur les bras
        }
        for (int i = 0; i < 4; i++) {
            ModelPart q = i == 0 ? m.rightArm : i == 1 ? m.leftArm : i == 2 ? m.rightLeg : m.leftLeg;
            int o = 5 + i * 4, side = i % 2 == 0 ? -1 : 1;
            set(q, p[o], p[o + 1], p[o + 2], w);
            Joints.bend(q, Mth.lerp(w, Joints.bend(q), p[o + 3]));
            q.x = Mth.lerp(w, q.x, i < 2 ? side * 5 : side * 2);
            q.y = Mth.lerp(w, q.y, i < 2 ? y + 2 * cos + side * 5 * Mth.sin(p[2]) : 12);
            q.z = Mth.lerp(w, q.z, i < 2 ? z + 2 * sin : 0);
        }
    }

    private static void set(ModelPart q, float x, float y, float z, float w) {
        q.xRot = Mth.rotLerp(w, q.xRot * Mth.RAD_TO_DEG, x * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        q.yRot = Mth.rotLerp(w, q.yRot * Mth.RAD_TO_DEG, y * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        q.zRot = Mth.rotLerp(w, q.zRot * Mth.RAD_TO_DEG, z * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }

    private static float[] target(int style, float t, float push) {
        float[] p = new float[N];
        float breath = Mth.sin(t * 0.085f), slow = Mth.sin(t * 0.031f);
        switch (style) {
            case SeatEntity.TAILOR -> {
                p[0] = 0.07f + 0.015f * breath;
                p[2] = 0.015f * slow;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1; // droite : x négatif
                    arm(p, i, -0.32f + 0.02f * breath, side * -0.05f, side * -0.18f, -0.35f);
                    // cuisse ouverte sur le côté, mollet ramené devant ; la jambe gauche passe au-dessus de l'autre
                    leg(p, i, side * 0.76f, i == 0 ? 0.02f : -0.1f, -0.65f, -side * 0.65f, i == 0 ? 0 : 0.1f, -0.76f, 2.0f);
                }
            }
            case SeatEntity.STRETCHED -> {
                p[0] = -0.5f + 0.012f * breath;
                p[3] = 0.1f;
                p[2] = 0.02f * slow;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, 0.62f - 0.01f * breath, side * -0.1f, side * -0.2f, -0.06f);
                    leg(p, i, side * -0.13f, i == 0 ? 0.03f : -0.12f, -1, 0, 1, 0, i == 0 ? 0.06f : 0.16f);
                }
                p[5 + 3 * 4 + 1] += 0.05f * Mth.sin(t * 0.11f); // le pied du dessus bat doucement la mesure
            }
            case SeatEntity.KNEES -> {
                p[0] = 0.2f + 0.015f * breath;
                p[3] = -0.08f;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, -0.5f + 0.02f * breath, side * 0.42f, 0, -0.5f);
                    leg(p, i, side * 0.04f, -0.64f, -0.77f, 0, 0.77f, -0.64f, 1.92f);
                }
            }
            case SeatEntity.TOILET -> {
                float strain = push <= 0 ? 0 : Mth.sin(Mth.PI * Math.min(1, push * 1.15f)), shake = strain * Mth.sin(t * 2.6f);
                p[0] = 0.36f + 0.012f * breath + 0.1f * strain;
                p[2] = 0.2f * strain + 0.025f * shake; // une fesse levée
                p[3] = -0.12f + 0.22f * strain;
                p[4] = -0.12f * strain + 0.03f * shake;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, -0.3f - 0.06f * strain, side * 0.3f, side * -0.04f, -0.38f - 0.15f * strain);
                    leg(p, i, side * 0.2f, i == 0 ? -0.14f * strain : 0.03f, -1, 0, 1, 0, 1.42f - 0.1f * strain);
                }
            }
            case SeatEntity.BACK -> { // sur le dos : une main sous la nuque, l'autre sur le ventre, un genou relevé
                p[0] = 0.01f * breath;
                p[3] = 0.3f + 0.02f * breath;
                p[4] = 0.05f * slow;
                arm(p, 0, -2.72f, -0.35f, 0.42f, -2.2f);
                arm(p, 1, -0.5f + 0.03f * breath, 1.25f, 0.05f, -1.45f);
                leg(p, 0, -0.06f, 1, -0.02f, 0, 0, 1, 0.05f);
                leg(p, 1, 0.12f, 0.62f + 0.02f * slow, -0.78f, 0, 0.78f, 0.62f, 1.75f);
            }
            case SeatEntity.INCONSCIENT -> { // tout le corps relâché, la tête tombée sur le côté
                p[0] = 0.008f * breath;
                p[3] = -0.12f;
                p[4] = 0.42f;
                arm(p, 0, 0.05f, 0, 0.62f, -0.3f);
                arm(p, 1, -0.1f, 0, -0.28f, -0.55f);
                leg(p, 0, -0.16f, 1, 0, 0, 0, 1, 0.06f);
                leg(p, 1, 0.24f, 0.95f, -0.1f, 0.4f, 0.1f, 0.9f, 0.45f);
            }
            case SeatEntity.SIDE -> { // sur le côté, genoux ramenés
                p[0] = 0.16f + 0.012f * breath;
                p[3] = 0.15f;
                p[4] = -0.12f;
                arm(p, 0, -1.5f, 0.1f, 0.1f, -1.5f);
                arm(p, 1, -0.75f + 0.02f * breath, -0.2f, 0, -0.9f);
                leg(p, 0, -0.02f, 0.72f, -0.7f, 0, 0.5f, 0.86f, 1.25f);
                leg(p, 1, 0.02f, 0.9f, -0.44f, 0, 0.35f, 0.94f, 0.9f);
            }
            case SeatEntity.BELLY -> { // sur le ventre, bras croisés sous la tête, un pied qui balance
                p[0] = -0.04f - 0.01f * breath;
                p[3] = -0.25f;
                p[4] = 0.1f;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, -2.5f, side * -0.5f, side * 0.35f, -1.5f);
                    leg(p, i, side * 0.08f, 1, 0.02f, 0, 0, 1, i == 0 ? 0.05f : 0.75f + 0.45f * Mth.sin(t * 0.09f));
                }
            }
            case SeatEntity.BATH -> { // dos contre la pente de la baignoire, nuque sur le rebord, bras posés sur les bords
                p[0] = -0.92f + 0.012f * breath;
                p[3] = 0.42f;
                p[4] = 0.04f * slow;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, -0.35f + 0.015f * breath, side * 0.12f, side * -0.3f, -0.75f);
                    leg(p, i, side * 0.05f, i == 0 ? 0.02f : -0.3f, -1, 0, 1, 0, i == 0 ? 0.08f : 0.75f + 0.03f * slow);
                }
            }
            default -> { // au bord : jambes dans le vide, qui se balancent
                p[0] = -0.06f + 0.012f * breath;
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    arm(p, i, 0.12f, side * -0.05f, side * -0.22f, -0.08f);
                    leg(p, i, side * 0.08f, 0.04f, -1, 0, 1, 0, 1.38f + 0.2f * Mth.sin(t * 0.1f + i * 1.9f));
                }
            }
        }
        return p;
    }

    private static void arm(float[] p, int i, float x, float y, float z, float elbow) {
        int o = 5 + i * 4;
        p[o] = x;
        p[o + 1] = y;
        p[o + 2] = z;
        p[o + 3] = elbow;
    }

    /** Cuisse dans la direction (dx, dy, dz) ; le genou plie vers (kx, ky, kz). Minecraft tourne dans l'ordre x, y, z. */
    private static void leg(float[] p, int i, float dx, float dy, float dz, float kx, float ky, float kz, float knee) {
        Vector3f d = new Vector3f(dx, dy, dz).normalize(), k = new Vector3f(kx, ky, kz);
        k.sub(new Vector3f(d).mul(k.dot(d))).normalize();
        Vector3f h = new Vector3f(d).cross(k); // colonnes de la rotation : h, d, k
        int o = 13 + i * 4;
        p[o] = (float) Mth.atan2(d.z, k.z);
        p[o + 1] = (float) Math.asin(Mth.clamp(-h.z, -1, 1));
        p[o + 2] = (float) Mth.atan2(h.y, h.x);
        p[o + 3] = knee;
    }
}
