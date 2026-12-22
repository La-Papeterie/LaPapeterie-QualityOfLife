package com.cinematv.client.audio;

/**
 * Forme d'onde d'un morceau en 3 bandes (basses, médiums, aigus), rangée selon la position dans le morceau.
 * Elle se remplit pendant la lecture : la suite d'un morceau jamais entendu n'est pas connue, et n'est donc pas dessinée.
 * Calcule aussi le tempo et la place des temps. Écrite par le fil du son, lue par l'écran.
 */
public final class Wave {
    /** Tranches par seconde de morceau. */
    public static final int RATE = 75;
    private static final int MAX = RATE * 3 * 3600, HOP = 512, HIST = 1125; // 12 s d'attaques
    /** Le son arrive au jeu un peu après sa lecture par la page (s). */
    private static final double LATE = 0.04;

    /** 3 octets par tranche. Remplacé quand il devient trop petit. */
    public volatile byte[] data = new byte[RATE * 300 * 3];
    /** Dernière tranche écrite + 1. */
    public volatile int end;

    private final Biquad low = new Biquad(), high = new Biquad();
    private double pos = -1;
    private int last = -1, n;
    private float pl, pm, ph, prevLow;
    private final float[] onset = new float[HIST];
    private int onsets;

    public Wave() {
        low.set(Biquad.Type.LOWPASS, 150, 0.7, 0, AudioEngine.RATE);
        high.set(Biquad.Type.HIGHPASS, 3500, 0.7, 0, AudioEngine.RATE);
    }

    /** Autre morceau. */
    public synchronized void clear() {
        data = new byte[RATE * 300 * 3];
        end = 0;
        pos = last = -1;
        onsets = 0;
    }

    /** @param at position de lecture en ce moment (s) ; @param rate vitesse de lecture */
    public synchronized void feed(float[] pcm, int frames, double at, double rate) {
        at -= LATE * rate;
        double jump = at - pos;
        if (pos < 0 || Math.abs(jump) > 0.15) { // autre endroit du morceau
            if (pos < 0 || Math.abs(jump) > 0.5) onsets = 0;
            pos = at;
            last = -1;
        } else pos += jump * 0.02; // rattrape doucement : les paquets n'arrivent pas à intervalles réguliers
        for (int i = 0; i < frames; i++) {
            double m = (pcm[i * 2] + pcm[i * 2 + 1]) * 0.5, l = low.processMono(m), h = high.processMono(m);
            pl = Math.max(pl, (float) Math.abs(l));
            ph = Math.max(ph, (float) Math.abs(h));
            pm = Math.max(pm, (float) Math.abs(m - l - h));
            if (++n < HOP) continue;
            pos += HOP * rate / AudioEngine.RATE;
            put((int) (pos * RATE));
            onset[onsets++ % HIST] = Math.max(0, pl - prevLow);
            prevLow = pl;
            pl = pm = ph = 0;
            n = 0;
        }
    }

    private void put(int k) {
        if (k < 0 || k >= MAX) return;
        byte[] d = data;
        if (k * 3 + 3 > d.length) data = d = java.util.Arrays.copyOf(d, Math.min(MAX * 3, Math.max(d.length * 2, k * 3 + 3)));
        byte l = level(pl), m = level(pm), h = level(ph);
        for (int i = last >= 0 && k > last && k - last < 4 ? last + 1 : k; i <= k; i++) {
            boolean same = i == last;
            d[i * 3] = same ? max(d[i * 3], l) : l;
            d[i * 3 + 1] = same ? max(d[i * 3 + 1], m) : m;
            d[i * 3 + 2] = same ? max(d[i * 3 + 2], h) : h;
        }
        last = k;
        end = Math.max(end, k + 1);
    }

    /** Le son capté est au quart de son niveau d'origine. 1 au moins : « déjà entendu ». */
    private static byte level(float v) { return (byte) Math.max(1, Math.min(255, Math.round(v * 4 * 255))); }

    private static byte max(byte a, byte b) { return (a & 255) > (b & 255) ? a : b; }

    /** Tempo entendu (80 à 160), ou 0 si rien de net. */
    public double bpm() {
        int c;
        float[] o;
        synchronized (this) {
            c = Math.min(onsets, HIST);
            if (c < HIST * 2 / 3) return 0;
            o = new float[c];
            for (int i = 0; i < c; i++) o[i] = onset[(onsets - c + i) % HIST];
        }
        double mean = 0;
        for (float v : o) mean += v / c;
        if (mean < 1e-5) return 0;
        double hop = HOP / (double) AudioEngine.RATE;
        int lags = Math.min(c / 2, (int) (8 * 60 / 80.0 / hop) + 2);
        double[] ac = new double[lags];
        for (int k = 0; k < lags; k++) {
            double s = 0;
            for (int i = k; i < c; i++) s += (o[i] - mean) * (o[i - k] - mean);
            ac[k] = s / (c - k);
        }
        if (ac[0] <= 0) return 0;
        double best = 0, score = 0;
        for (double b = 80; b < 160; b += 0.05) {
            double lag = 60 / b / hop, s = 0;
            int k = 1;
            for (; k <= 8 && lag * k + 1 < lags; k++) {
                int i = (int) (lag * k);
                double f = lag * k - i;
                s += ac[i] * (1 - f) + ac[i + 1] * f;
            }
            s /= k - 1;
            if (s > score) { score = s; best = b; }
        }
        return score > ac[0] * 0.12 ? best : 0;
    }

    /** Position d'un temps (s, entre 0 et la durée d'un temps) d'après les 12 dernières secondes avant {@code t}, ou -1. */
    public double beat(double t, double bpm) {
        if (bpm <= 0) return -1;
        byte[] d = data;
        double p = 60 / bpm, from = Math.max(0, t - 12), all = 0;
        int steps = 64, best = 0;
        double[] sum = new double[steps], soft = new double[steps];
        for (int s = 0; s < steps; s++) {
            double phase = p * s / steps;
            for (double x = Math.ceil((from - phase) / p) * p + phase; x < t; x += p) {
                int i = (int) (x * RATE);
                if (i < 1 || i * 3 + 3 > d.length) continue;
                int a = d[i * 3 - 3] & 255, b = d[i * 3] & 255;
                if (a > 0 && b > a) sum[s] += b - a;
            }
            all += sum[s];
        }
        for (int s = 0; s < steps; s++) {
            for (int k = -4; k <= 4; k++) soft[s] += sum[(s + k + steps) % steps] * (5 - Math.abs(k));
            if (soft[s] > soft[best]) best = s;
        }
        if (soft[best] / 25 < all / steps * 1.6) return -1;
        double m = 0, w = 0; // centre de l'attaque
        for (int k = -5; k <= 5; k++) {
            double v = sum[(best + k + steps) % steps];
            m += v * k;
            w += v;
        }
        double r = (best + (w > 0 ? m / w : 0)) * p / steps - 0.03; // le filtre des basses retarde l'attaque
        return (r % p + p) % p;
    }
}
