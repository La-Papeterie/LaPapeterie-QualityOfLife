package com.cinematv.client.audio;

/**
 * Son 3D d'une salle : prend la stéréo ou les vraies voies 5.1 d'un film, en tire dix voies (avant, côtés, arrière, plafond, caisson),
 * puis place chaque enceinte autour de la tête. Chaque oreille reçoit le son avec son propre retard, l'ombre de la tête
 * et le timbre que donne le pavillon selon la hauteur : au casque, on entend d'où vient chaque enceinte.
 * Sans classe de Minecraft (fil du son).
 */
public final class Atmos {
    /** Voies : avant gauche, avant droite, centre, côtés, arrière, plafond gauche et droit, caisson. */
    public static final int FL = 0, FR = 1, C = 2, SL = 3, SR = 4, BL = 5, BR = 6, HL = 7, HR = 8, LFE = 9, FEEDS = 10;
    private static final int RATE = AudioEngine.RATE;

    /** Enceinte vue par le mixeur : sa voie, sa direction depuis l'auditeur (axes du monde) et son angle dans la salle (rad). */
    public record Spot(int feed, float x, float y, float z, float az) {}

    /** Réglages de la salle, 0..1 : entourage, plafond, caisson, et mouvement 8D (l'ambiance tourne autour de l'auditeur, jamais les voix). */
    public record Mix(float around, float top, float sub, float spin) {
        public static final Mix NONE = new Mix(1, 1, 1, 0);
    }

    // ------------------------------------------------------------------ voies

    /** Retard court, pour que l'ambiance ne soit pas la copie de l'avant. */
    private static final class Delay {
        final float[] line;
        int at;

        Delay(double ms) {
            line = new float[Math.max(1, (int) (ms * RATE / 1000))];
        }

        float next(float x) {
            float y = line[at];
            line[at] = x;
            if (++at == line.length) at = 0;
            return y;
        }
    }

    /** Passe-tout : change la phase sans changer le timbre, pour séparer gauche, droite, avant et arrière. */
    private static final class AllPass {
        final Delay d;

        AllPass(double ms) {
            d = new Delay(ms);
        }

        float next(float x) {
            float o = d.line[d.at], v = x + o * 0.5f;
            d.next(v);
            return o - v * 0.5f;
        }
    }

    private final Biquad low = new Biquad(), low2 = new Biquad(), airL = new Biquad(), airR = new Biquad();
    private final Delay sideL = new Delay(11), sideR = new Delay(13), backL = new Delay(19), backR = new Delay(23), topL = new Delay(7), topR = new Delay(9);
    private final AllPass pSL = new AllPass(3.1), pSR = new AllPass(4.3), pBL = new AllPass(5.3), pBR = new AllPass(6.7), pHL = new AllPass(2.3), pHR = new AllPass(3.7);
    private float ll = 1e-6f, rr = 1e-6f, lr, centre;
    public final float[][] feed;

    public Atmos(int block) {
        feed = new float[FEEDS][block];
        low.set(Biquad.Type.LOWPASS, 95, 0.6, 0, RATE);
        low2.set(Biquad.Type.LOWPASS, 110, 0.7, 0, RATE);
        airL.set(Biquad.Type.HIGHPASS, 450, 0.7, 0, RATE);
        airR.set(Biquad.Type.HIGHPASS, 450, 0.7, 0, RATE);
    }

    /**
     * Remplit {@link #feed}. {@code in} : stéréo entrelacée. {@code six} : 5.1 entrelacé (G, D, C, caisson, AG, AD), ou null.
     * {@code g0..g1} : gain de la source au début et à la fin du bloc.
     */
    public void split(float[] in, float[] six, float g0, float g1, int n) {
        for (int i = 0; i < n; i++) {
            float g = g0 + (g1 - g0) * i / n, l, r, c, a, b, bass;
            if (six != null) {
                l = six[i * 6] * g;
                r = six[i * 6 + 1] * g;
                c = six[i * 6 + 2] * g;
                bass = six[i * 6 + 3] * g + 0.35f * (l + r);
                a = six[i * 6 + 4] * g;
                b = six[i * 6 + 5] * g;
            } else {
                float x = in[i * 2] * g, y = in[i * 2 + 1] * g, k = 0.0006f; // moyenne sur 35 ms
                ll += (x * x - ll) * k;
                rr += (y * y - rr) * k;
                lr += (x * y - lr) * k;
                float p = (float) Math.sqrt(Math.max(1e-12, (double) ll * rr)), same = Math.max(0, Math.min(1, lr / p)), even = 2 * p / Math.max(1e-6f, ll + rr);
                // Ce qui est pareil des deux côtés (les voix) va au centre ; ce qui diffère est l'ambiance
                centre += (same * same * even - centre) * 0.002f;
                c = (x + y) * 0.5f * centre * 0.95f;
                l = x - c * 0.92f;
                r = y - c * 0.92f;
                float s = (x - y) * 0.5f, out = 1 - centre;
                a = s * 0.8f + x * 0.3f * out;
                b = -s * 0.8f + y * 0.3f * out;
                bass = (x + y) * 0.5f;
            }
            feed[FL][i] = l;
            feed[FR][i] = r;
            feed[C][i] = c;
            float da = six != null ? a : sideL.next(pSL.next(a)), db = six != null ? b : sideR.next(pSR.next(b));
            feed[SL][i] = da;
            feed[SR][i] = db;
            feed[BL][i] = 0.8f * backL.next(pBL.next(a));
            feed[BR][i] = 0.8f * backR.next(pBR.next(b));
            feed[HL][i] = 0.75f * (float) airL.processMono(topL.next(pHL.next(a + 0.12f * l)));
            feed[HR][i] = 0.75f * (float) airR.processMono(topR.next(pHR.next(b + 0.12f * r)));
            feed[LFE][i] = (float) low2.processMono(low.processMono(bass));
        }
    }

    // ------------------------------------------------------------------ une enceinte autour de la tête

    /** Tête : axes avant, droite et haut dans le monde, lissés par le fil du son. */
    public static final class Head {
        private float fx, fy, fz = 1;
        private boolean set;

        /** Suit {@code yaw} et {@code pitch} (degrés de Minecraft) sans saut. */
        void follow(float yaw, float pitch) {
            double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
            float x = (float) (-Math.sin(y) * Math.cos(p)), v = (float) -Math.sin(p), z = (float) (Math.cos(y) * Math.cos(p));
            float k = set ? 0.35f : 1;
            set = true;
            fx += (x - fx) * k;
            fy += (v - fy) * k;
            fz += (z - fz) * k;
            float l = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
            if (l > 1e-4f) {
                fx /= l;
                fy /= l;
                fz /= l;
            }
        }

        /** Direction vue de la tête : {droite, haut, avant}. */
        float[] local(Spot s) {
            float h = Math.max(1e-4f, (float) Math.sqrt(fx * fx + fz * fz)), rx = -fz / h, rz = fx / h; // droite, à plat
            float ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy; // haut = droite x avant
            return new float[]{s.x * rx + s.z * rz, s.x * ux + s.y * uy + s.z * uz, s.x * fx + s.y * fy + s.z * fz};
        }
    }

    /** Filtres et retards d'une enceinte, gardés d'un bloc à l'autre. */
    public static final class Ears {
        private static final int LEN = 256;
        private final float[] line = new float[LEN];
        private int at;
        private float dl = 40, dr = 40, al = 1, ar = 1, gain;
        private float xl, xr, yl, yr;
        private final Biquad notch = new Biquad(), air = new Biquad(), behind = new Biquad();
        private float el = 9, bk = 9;

        /** Ajoute l'enceinte à {@code out} (stéréo entrelacée). {@code dir} : {droite, haut, avant}. */
        void add(float[] in, float[] out, float[] tmp, float[] dir, float target, int n) {
            float r = Math.max(-1, Math.min(1, dir[0]));
            // Retard entre les oreilles (Woodworth, tête de 8,75 cm)
            float th = (float) Math.asin(r), itd = 0.0875f / 343 * (th + r) * RATE;
            float tl = 40 + itd / 2, tr = 40 - itd / 2;
            // Ombre de la tête (Brown et Duda) : l'oreille cachée perd les aigus
            float wl = shade((float) Math.acos(-r)), wr = shade((float) Math.acos(r)), g0 = gain;
            gain = target;
            if (g0 < 1e-5f && target < 1e-5f) return;
            float w0 = 343 / 0.0875f, K = 2 * RATE, a0 = 2 * w0 + K, a1 = (2 * w0 - K) / a0;
            for (int i = 0; i < n; i++) {
                float t = (i + 1f) / n, g = g0 + (target - g0) * t;
                line[at] = in[i] * g;
                float L = tap(dl + (tl - dl) * t), R = tap(dr + (tr - dr) * t);
                float pl = al + (wl - al) * t, pr = ar + (wr - ar) * t;
                float ol = ((2 * w0 + pl * K) * L + (2 * w0 - pl * K) * xl) / a0 - a1 * yl;
                float or = ((2 * w0 + pr * K) * R + (2 * w0 - pr * K) * xr) / a0 - a1 * yr;
                xl = L;
                xr = R;
                yl = Math.abs(ol) < 1e-20f ? 0 : ol;
                yr = Math.abs(or) < 1e-20f ? 0 : or;
                tmp[i * 2] = ol;
                tmp[i * 2 + 1] = or;
                at = (at + 1) & (LEN - 1);
            }
            dl = tl;
            dr = tr;
            al = wl;
            ar = wr;
            // Pavillon : un creux qui monte avec la hauteur, plus d'air au-dessus, aigus adoucis derrière. Par petits pas, sans claquement
            float e = Math.round(dir[1] * 16) / 16f, b = Math.round(Math.max(0, -dir[2]) * 16) / 16f;
            if (e != el) {
                el = e;
                notch.set(Biquad.Type.PEAK, 7600 + 2600 * e, 2.4, -7 + 5 * Math.max(0, e), RATE);
                air.set(Biquad.Type.HIGHSHELF, 8500, 0.8, 4.5 * Math.max(0, e) - 2 * Math.max(0, -e), RATE);
            }
            if (b != bk) {
                bk = b;
                behind.set(Biquad.Type.HIGHSHELF, 4200, 0.7, -5.5 * b, RATE);
            }
            notch.process(tmp, n);
            air.process(tmp, n);
            behind.process(tmp, n);
            for (int i = 0; i < n * 2; i++) out[i] += tmp[i];
        }

        private static float shade(float angle) {
            return (float) (1.05 + 0.95 * Math.cos(angle * 180 / 150));
        }

        private float tap(float d) {
            int k = (int) d;
            float f = d - k, a = line[(at - k + LEN) & (LEN - 1)], b = line[(at - k - 1 + LEN) & (LEN - 1)];
            return a + (b - a) * f;
        }
    }

    /** Part d'une enceinte dans le mouvement 8D : l'ambiance passe de l'une à l'autre en faisant le tour en 9 s. */
    static float orbit(Spot s, float spin, double seconds) {
        if (spin <= 0 || s.feed < SL || s.feed == LFE) return 1;
        double c = Math.max(0, Math.cos(s.az - seconds * 2 * Math.PI / 9));
        return (float) (1 - spin + spin * 2.2 * c * c);
    }
}
