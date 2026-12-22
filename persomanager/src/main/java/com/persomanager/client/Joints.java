package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Coudes et genoux. Un membre reste une seule pièce du modèle, mais son maillage se plie en arrondi au milieu :
 * bras et avant-bras, cuisse et mollet. Tout ce qui le recouvre (vêtement, armure, relief, objet tenu) suit le même pli.
 */
public final class Joints {
    private Joints() {}

    /** Demi-hauteur de la partie qui s'arrondit, en pixels. */
    private static final float SOFT = 1.9f;
    private static final int STEPS = 8;
    /** Longueur de cuisse (pixels) sur laquelle la peau se raccorde au bassin. */
    private static final float HIP = 4, ANKLE = 9;
    private static float[] buffer = new float[0];

    /** Plie un bras ou une jambe. Angle en radians, dans le sens de xRot : négatif = avant-bras vers l'avant, positif = talon vers l'arrière. */
    public static void bend(ModelPart part, float angle) { ((MorphPart) (Object) part).persomanager$bend(angle); }

    public static float bend(ModelPart part) { return ((MorphPart) (Object) part).persomanager$bend(); }

    private static boolean arm(int zone) { return zone == BodyShape.RIGHT_ARM || zone == BodyShape.LEFT_ARM; }

    /** Hauteur de l'articulation dans le repère du membre (l'épaule est 2 pixels sous le haut du bras). */
    private static float joint(int zone) { return arm(zone) ? 4 : 6; }

    /** Axe du membre plié à la hauteur y : {position y, position z, angle}. */
    static void axis(float y, float joint, float angle, float[] out) {
        float from = joint - SOFT;
        if (y <= from) { out[0] = y; out[1] = 0; out[2] = 0; return; }
        float end = Math.min(y, joint + SOFT), step = (end - from) / STEPS, cy = from, cz = 0, t = 0;
        for (int i = 0; i < STEPS; i++) {
            t = angle * smooth((i + 0.5f) * step / (2 * SOFT));
            cy += step * (float) Math.cos(t);
            cz += step * (float) Math.sin(t);
        }
        t = angle * smooth((end - from) / (2 * SOFT));
        float rest = y - end;
        out[0] = cy + rest * (float) Math.cos(t);
        out[1] = cz + rest * (float) Math.sin(t);
        out[2] = t;
    }

    private static float smooth(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    private static float bump(float v, float c, float w) {
        float t = Math.abs(v - c) / w;
        return t >= 1 ? 0 : 0.5f + 0.5f * (float) Math.cos(Math.PI * t);
    }

    /**
     * Position et normale pliées de chaque sommet (6 nombres), ou null si le membre est droit. Tableau réutilisé d'un appel à l'autre.
     * Le muscle se contracte avec le pli : le biceps gonfle, et davantage chez un joueur musclé.
     * @param hip angle du bassin par rapport à la cuisse : le haut de la jambe reste à plat contre le tronc et la peau se tend
     *            entre les deux, au lieu de laisser un trou quand la cuisse se lève
     * @param sole angle qui remet la semelle à plat
     */
    static float[] fold(BodyMesh m, int zone, float angle, float hip, float sole, BodyShape shape) {
        if (Math.abs(angle) < 0.01f && Math.abs(hip) < 0.01f && Math.abs(sole) < 0.01f || zone <= BodyShape.BODY) return null;
        if (buffer.length < m.vertices * 6) buffer = new float[m.vertices * 6];
        float[] out = buffer, a = new float[3];
        float joint = joint(zone), hard = Math.min(1, Math.abs(angle) / 2f), last = Float.NaN, cos = 1, sin = 0;
        boolean arm = arm(zone);
        float muscle = arm ? hard * (0.25f + 1.15f * shape.arms) * (shape.female ? 0.6f : 1) : hard * 0.35f * shape.legs;
        for (int i = 0; i < m.vertices; i++) {
            int o = i * 8, p = i * 6;
            float x = m.v[o], y = m.v[o + 1], z = m.v[o + 2], ny = m.v[o + 6], nz = m.v[o + 7];
            boolean inner = angle < 0 == z < 0;
            if (inner) z *= 1 - 0.3f * hard * bump(y, joint, 2.4f);                 // creux du coude ou du genou
            if (arm && z < 0) z -= muscle * bump(y, joint - 2.1f, 2.4f) * Math.min(1, -z / 1.5f);
            else if (!arm && z > 0) z += muscle * bump(y, joint + 2.3f, 2.4f) * Math.min(1, z / 1.5f);
            if (y != last) {
                axis(last = y, joint, angle, a);
                float t = a[2] + (y > ANKLE ? sole * smooth((y - ANKLE) / (11.5f - ANKLE)) : 0); // cheville
                cos = (float) Math.cos(t);
                sin = (float) Math.sin(t);
            }
            if (hip != 0 && y < HIP) { // au-dessus du genou l'axe est encore droit
                float t = hip * (1 - smooth(Math.max(0, y) / HIP));
                float hc = (float) Math.cos(t), hs = (float) Math.sin(t);
                out[p] = x;
                out[p + 1] = y - z * hs;
                out[p + 2] = z * hc;
                out[p + 3] = m.v[o + 5];
                out[p + 4] = ny * hc - nz * hs;
                out[p + 5] = ny * hs + nz * hc;
                continue;
            }
            out[p] = x;
            out[p + 1] = a[0] - z * sin;
            out[p + 2] = a[1] + z * cos;
            out[p + 3] = m.v[o + 5];
            out[p + 4] = ny * cos - nz * sin;
            out[p + 5] = ny * sin + nz * cos;
        }
        return out;
    }

    /** Trajet du pied pendant un pas : {avant (-) / arrière (+), hauteur}, en pixels. Au sol il recule, en l'air il revient devant. */
    public static void foot(float phase, float stride, float lift, float[] out) {
        float u = phase / Mth.PI;
        u -= 2 * (float) Math.floor(u / 2);
        if (u < 1) {
            out[0] = stride * Mth.cos(Mth.PI * u);
            out[1] = lift * Mth.sin(Mth.PI * (float) Math.pow(u, 0.75f)); // le talon monte tôt, le pied se repose doucement
        } else {
            out[0] = stride * (2 * (u - 1) - 1);
            out[1] = 0;
        }
    }

    /** Oriente la jambe pour poser le pied en (dy, dz) sous la hanche : le genou fait le reste. {hanche, genou} */
    public static void reach(float dy, float dz, float[] out) {
        float d = Mth.clamp(Mth.sqrt(dy * dy + dz * dz), 4f, 11.99f);
        float half = (float) Math.acos(d / 12);
        out[0] = (float) Math.atan2(dz, dy) - half;
        out[1] = 2 * half;
    }

    /** Après la pose du bras : amène l'objet tenu au bout de l'avant-bras plié. */
    public static void hand(ModelPart arm, PoseStack ps) {
        float angle = bend(arm);
        if (Math.abs(angle) < 0.01f) return;
        float[] a = new float[3];
        axis(10, 4, angle, a);
        ps.translate(0, a[0] / 16f, a[1] / 16f);
        ps.mulPose(Axis.XP.rotation(a[2]));
        ps.translate(0, -10 / 16f, 0);
    }
}
