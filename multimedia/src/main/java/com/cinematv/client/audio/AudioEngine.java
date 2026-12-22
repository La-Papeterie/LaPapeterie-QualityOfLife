package com.cinematv.client.audio;

import com.cinematv.CinemaTV;
import com.cinematv.block.SoundFx;
import com.cinematv.client.BrowserManager;
import net.minecraft.core.BlockPos;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Mixeur audio du mod (côté client). Reçoit le son brut des sources (écran, platines) — capturé localement
 * chez le diffuseur ou reçu par le réseau chez les autres — et le joue à travers les enceintes :
 * effets par source (platine), effets par enceinte, zones de diffusion, panoramique, puis une seule sortie.
 */
public final class AudioEngine {
    public static final int RATE = 48000;
    /**
     * Copie du son entendu (48 kHz mono 16 bits), pour les autres mods (ex. vidéos de MinePhone).
     * Affecté par réflexion ; null = aucune copie.
     */
    public static volatile java.util.function.Consumer<short[]> TAP;
    private static final int BLOCK = 480; // 10 ms
    private static final AudioEngine INSTANCE = new AudioEngine();

    public static AudioEngine get() { return INSTANCE; }

    // ================================================================= flux entrants

    /** Tampon circulaire stéréo (un producteur, un consommateur). */
    static final class Stream {
        final float[] ring = new float[RATE * 2 * 2]; // 2 s
        volatile long written, read;
        boolean primed;
        final int primeFrames;
        /** Voies 5.1 (entrelacées) du même son, aux mêmes places, ou null en stéréo. */
        volatile float[] ring6;
        volatile long lastData;
        final Analyzer analyzer = new Analyzer(RATE);

        Stream(boolean local) {
            primeFrames = local ? RATE / 20 : RATE / 8; // 50 ms en local (paquets de 20 ms, l'image est retardée d'autant), 125 ms par le réseau
        }

        int frames() {
            return ring.length / 2;
        }

        void write(float[] src, int frames, float[] six) {
            long w = written;
            int n = frames();
            if (six == null) ring6 = null;
            else {
                float[] r6 = ring6 == null ? new float[n * 6] : ring6;
                for (int i = 0; i < frames; i++) for (int c = 0; c < 6; c++) r6[(int) ((w + i) % n) * 6 + c] = six[c * frames + i];
                ring6 = r6;
            }
            for (int i = 0; i < frames; i++) {
                int p = (int) ((w + i) % n) * 2;
                ring[p] = src[i * 2];
                ring[p + 1] = src[i * 2 + 1];
            }
            written = w + frames;
            lastData = System.currentTimeMillis();
            analyzer.feed(src, frames);
        }

        /** Lit un bloc dans {@code out} ; renvoie false (silence) si pas assez de données. */
        boolean readInto(float[] out, float[] six, int frames) {
            long avail = written - read;
            if (!primed) {
                if (avail < primeFrames) return false;
                primed = true;
            }
            if (avail < frames) {
                primed = false; // famine : on attend de nouveau un peu de marge
                return false;
            }
            if (avail > RATE / 2) read = written - primeFrames; // trop de retard accumulé : on rattrape
            int n = frames();
            long r = read;
            for (int i = 0; i < frames; i++) {
                int p = (int) ((r + i) % n) * 2;
                out[i * 2] = ring[p];
                out[i * 2 + 1] = ring[p + 1];
            }
            float[] r6 = ring6;
            if (r6 != null) for (int i = 0; i < frames; i++) System.arraycopy(r6, (int) ((r + i) % n) * 6, six, i * 6, 6);
            read = r + frames;
            return true;
        }
    }

    private final Map<BrowserManager.Key, Stream> streams = new ConcurrentHashMap<>();

    /** Ajoute du son brut (stéréo entrelacé, 48 kHz) à une source. */
    public void push(BrowserManager.Key key, float[] pcm, int frames, boolean local) {
        push(key, pcm, frames, local, null);
    }

    /** {@code six} : le même son en 5.1 (planaire), ou null. */
    public void push(BrowserManager.Key key, float[] pcm, int frames, boolean local, float[] six) {
        streams.computeIfAbsent(key, k -> new Stream(local)).write(pcm, frames, six);
        ensureStarted();
    }

    /** Analyse d'une source pour les lumières (null si rien reçu). */
    public BrowserManager.Entry analysis(BrowserManager.Key key) {
        Stream s = streams.get(key);
        return s == null ? null : s.analyzer.state;
    }

    /** Clés des sources qui ont reçu du son récemment. */
    public List<BrowserManager.Key> activeKeys() {
        long now = System.currentTimeMillis();
        List<BrowserManager.Key> out = new ArrayList<>();
        streams.forEach((k, s) -> {
            if (now - s.lastData < 2000) out.add(k);
        });
        return out;
    }

    // ================================================================= plan de mixage (construit sur le fil principal)

    /** Une enceinte qui joue une source, avec son gain et son panoramique pour l'auditeur local. */
    public record SpeakerPlan(BlockPos pos, float gain, float pan, SoundFx fx, Atmos.Spot spot) {
        SpeakerPlan(BlockPos pos, float gain, float pan, SoundFx fx) {
            this(pos, gain, pan, fx, null);
        }
    }

    /** Une source (écran ou table DJ) : ses voies, leurs gains/effets, et les enceintes qui la jouent. */
    public record SourcePlan(BlockPos pos, int[] slots, float[] slotGain, SoundFx[] slotFx, List<SpeakerPlan> speakers,
                             float master, Atmos.Mix atmos) {}

    /** Orientation de la vue (degrés), à chaque image du jeu. */
    public static volatile float headYaw, headPitch;
    /** Force des basses de la salle de cinéma entendue, 0 à 1 : fait vibrer les sièges 4D. */
    public static volatile float rumble;

    private volatile List<SourcePlan> plan = List.of();

    public void setPlan(List<SourcePlan> p) {
        plan = p;
    }

    // ================================================================= sons ponctuels (klaxon, sirène…)

    private static final class Voice {
        final BlockPos source;
        final float[] pcm;
        int pos;

        Voice(BlockPos source, float[] pcm) {
            this.source = source;
            this.pcm = pcm;
        }
    }

    private final List<Voice> voices = new CopyOnWriteArrayList<>();

    /** Joue un son (stéréo entrelacé 48 kHz) sur le bus d'une source : il sort par ses enceintes. */
    public void playOnSource(BlockPos source, float[] pcm) {
        voices.add(new Voice(source.immutable(), pcm));
        ensureStarted();
    }

    // ================================================================= sortie

    private Thread thread;
    private volatile boolean running;
    private final Map<BrowserManager.Key, FxChain> slotChains = new HashMap<>();
    private final Map<BlockPos, FxChain> speakerChains = new HashMap<>();
    private final Map<BlockPos, float[]> speakerGains = new HashMap<>(); // gain, pan lissés
    private final Map<BlockPos, Atmos> atmos = new HashMap<>();
    private final Map<Object, Atmos.Ears> ears = new HashMap<>();
    private final Atmos.Head head = new Atmos.Head();
    private final Map<BlockPos, Float> atmosGain = new HashMap<>();
    private final Biquad deep = new Biquad();

    private synchronized void ensureStarted() {
        if (running) return;
        running = true;
        thread = new Thread(this::run, "CinemaTV-Audio");
        thread.setDaemon(true);
        thread.setPriority(Thread.MAX_PRIORITY - 1);
        thread.start();
    }

    public void stopAll() {
        streams.clear();
        voices.clear();
        plan = List.of();
    }

    private void run() {
        SourceDataLine line;
        try {
            AudioFormat fmt = new AudioFormat(RATE, 16, 2, true, false);
            line = AudioSystem.getSourceDataLine(fmt);
            line.open(fmt, BLOCK * 4 * 8);
            line.start();
        } catch (Throwable t) {
            CinemaTV.LOGGER.error("Sortie audio indisponible : {}", t.toString());
            running = false;
            return;
        }
        float[] master = new float[BLOCK * 2], bus = new float[BLOCK * 2], tmp = new float[BLOCK * 2], spk = new float[BLOCK * 2], cue = new float[BLOCK * 2];
        Phones.State phones = null;
        float worn = 0;
        byte[] bytes = new byte[BLOCK * 4];
        float[] tmp6 = new float[BLOCK * 6], ear = new float[BLOCK * 2];
        deep.set(Biquad.Type.LOWPASS, 90, 0.7, 0, RATE);
        long blocks = 0;
        while (running) {
            try {
                if (line.available() < bytes.length) {
                    Thread.sleep(2);
                    continue;
                }
                java.util.Arrays.fill(master, 0);
                Phones.State ph = Phones.state;
                if (ph != null) phones = ph; // gardé pendant le fondu de sortie
                java.util.Arrays.fill(cue, 0);
                head.follow(headYaw, headPitch);
                blocks++;
                float shake = 0;
                for (SourcePlan sp : plan) {
                    java.util.Arrays.fill(bus, 0);
                    boolean any = false;
                    float[] six = null;
                    float sixGain = 1;
                    for (int i = 0; i < sp.slots.length; i++) {
                        BrowserManager.Key key = new BrowserManager.Key(sp.pos, sp.slots[i]);
                        Stream s = streams.get(key);
                        if (s == null || !s.readInto(tmp, tmp6, BLOCK)) continue;
                        FxChain fx = slotChains.computeIfAbsent(key, k -> new FxChain(RATE));
                        fx.configure(sp.slotFx[i]);
                        fx.process(tmp, BLOCK);
                        if (ph != null && ph.hears(sp.pos, sp.slots[i])) for (int k = 0; k < tmp.length; k++) cue[k] += tmp[k] * sp.master;
                        float g = sp.slotGain[i];
                        for (int k = 0; k < tmp.length; k++) bus[k] += tmp[k] * g;
                        // Les vraies voies 5.1 ne passent pas par les effets de la salle : seulement quand ils sont neutres
                        if (s.ring6 != null && sp.slotFx[i].isNeutral()) {
                            six = tmp6;
                            sixGain = g;
                        }
                        any = true;
                    }
                    any |= mixVoices(sp.pos, bus);
                    if (!any) continue;
                    if (sp.atmos != null) shake = Math.max(shake, atmos(sp, bus, six, sixGain, master, ear, blocks));
                    for (SpeakerPlan p : sp.speakers) {
                        if (p.spot != null) continue;
                        float[] gp = speakerGains.computeIfAbsent(p.pos, k -> new float[2]);
                        float g0 = gp[0], g1 = p.gain * sp.master, pan = p.pan;
                        gp[0] = g1;
                        gp[1] = pan;
                        if (g0 < 1e-4f && g1 < 1e-4f) continue;
                        System.arraycopy(bus, 0, spk, 0, bus.length);
                        if (!p.fx.isNeutral()) {
                            FxChain fx = speakerChains.computeIfAbsent(p.pos, k -> new FxChain(RATE));
                            fx.configure(p.fx);
                            fx.process(spk, BLOCK);
                        }
                        float lg = Math.min(1, 1 - pan), rg = Math.min(1, 1 + pan);
                        for (int f = 0; f < BLOCK; f++) {
                            float g = g0 + (g1 - g0) * f / BLOCK; // rampe : pas de craquement
                            master[f * 2] += spk[f * 2] * g * lg;
                            master[f * 2 + 1] += spk[f * 2 + 1] * g * rg;
                        }
                    }
                }
                rumble = Math.max(shake, rumble * 0.93f);
                float want = ph != null ? 1 : 0;
                if (phones != null && (want > 0 || worn > 0)) Phones.mix(master, cue, phones, worn, want);
                worn = want;
                drainOrphanStreams();
                for (int i = 0; i < master.length; i++) {
                    float v = master[i];
                    v = v > 1 || v < -1 ? (float) Math.tanh(v) : v; // limiteur doux
                    int s = (int) (v * 32767);
                    bytes[i * 2] = (byte) s;
                    bytes[i * 2 + 1] = (byte) (s >> 8);
                }
                line.write(bytes, 0, bytes.length);
                var tap = TAP;
                if (tap != null) {
                    short[] mono = new short[BLOCK];
                    for (int f = 0; f < BLOCK; f++) {
                        float v = (master[f * 2] + master[f * 2 + 1]) * 0.5f;
                        v = v > 1 || v < -1 ? (float) Math.tanh(v) : v;
                        mono[f] = (short) (v * 32767);
                    }
                    try {
                        tap.accept(mono);
                    } catch (Throwable ignored) {}
                }
            } catch (InterruptedException ignored) {
            } catch (Throwable t) {
                CinemaTV.LOGGER.warn("Mixeur audio : {}", t.toString());
            }
        }
        line.close();
    }

    /** Enceintes Atmos d'une source : sépare les voies et place chacune autour de la tête. Renvoie la force des basses (0..1). */
    private float atmos(SourcePlan sp, float[] bus, float[] six, float sixGain, float[] out, float[] tmp, long blocks) {
        boolean used = false;
        for (SpeakerPlan p : sp.speakers) used |= p.spot != null;
        double e = 0;
        if (!used) {
            for (int i = 0; i < BLOCK; i++) {
                double v = deep.processMono((bus[i * 2] + bus[i * 2 + 1]) * 0.5);
                e += v * v;
            }
            return level(e);
        }
        Atmos a = atmos.computeIfAbsent(sp.pos, k -> new Atmos(BLOCK));
        float g0 = atmosGain.getOrDefault(sp.pos, sixGain);
        atmosGain.put(sp.pos, sixGain);
        a.split(bus, six, six == null ? 1 : g0, six == null ? 1 : sixGain, BLOCK);
        for (float v : a.feed[Atmos.LFE]) e += v * v;
        for (SpeakerPlan p : sp.speakers) {
            if (p.spot == null) continue;
            int f = p.spot.feed();
            float g = p.gain * sp.master * Atmos.orbit(p.spot, sp.atmos.spin(), blocks * BLOCK / (double) RATE)
                    * (f == Atmos.LFE ? sp.atmos.sub() * 1.6f : f >= Atmos.HL ? sp.atmos.top() : f >= Atmos.SL ? sp.atmos.around() : 1);
            float[] in = a.feed[f];
            if (!p.fx.isNeutral()) { // réglages propres à l'enceinte
                float[] st = new float[BLOCK * 2];
                for (int i = 0; i < BLOCK; i++) st[i * 2] = st[i * 2 + 1] = in[i];
                FxChain fx = speakerChains.computeIfAbsent(p.pos, k -> new FxChain(RATE));
                fx.configure(p.fx);
                fx.process(st, BLOCK);
                in = new float[BLOCK];
                for (int i = 0; i < BLOCK; i++) in[i] = (st[i * 2] + st[i * 2 + 1]) * 0.5f;
            }
            ears.computeIfAbsent(java.util.Map.entry(p.pos, f), k -> new Atmos.Ears()).add(in, out, tmp, head.local(p.spot), g, BLOCK);
        }
        return level(e);
    }

    private static float level(double energy) {
        return (float) Math.min(1, Math.max(0, Math.sqrt(energy / BLOCK) * 7 - 0.06));
    }

    /** Ajoute au bus les sons ponctuels de cette source ; renvoie vrai s'il y en avait. */
    private boolean mixVoices(BlockPos source, float[] bus) {
        boolean any = false;
        for (Voice v : voices) {
            if (!v.source.equals(source)) continue;
            int n = Math.min(bus.length, v.pcm.length - v.pos);
            for (int i = 0; i < n; i++) bus[i] += v.pcm[v.pos + i];
            v.pos += n;
            if (v.pos >= v.pcm.length) voices.remove(v);
            any = true;
        }
        return any;
    }

    /** Les flux qu'aucune enceinte ne joue doivent quand même avancer (sinon ils prennent du retard). */
    private void drainOrphanStreams() {
        long now = System.currentTimeMillis();
        streams.forEach((k, s) -> {
            boolean played = false;
            for (SourcePlan sp : plan) {
                if (!sp.pos.equals(k.pos())) continue;
                for (int slot : sp.slots) if (slot == k.slot()) played = true;
            }
            if (!played && s.written - s.read > BLOCK) s.read = s.written - BLOCK;
            if (now - s.lastData > 30000) streams.remove(k);
        });
    }
}
