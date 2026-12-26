package com.minephone.lumi;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Voix de Lumi. Piper reste ouvert : une phrase commence en 0,2 s au lieu de 2 s. Le texte est demandé au dernier moment, quand la voix est libre :
 * une annonce du GPS dépassée n'est jamais dite.
 */
public final class Voix {
    private record Parole(Supplier<String> texte, String canal, Runnable apres) {}

    private static final int FREQ = 22050;
    private final Supplier<Path> dossier;
    private final DoubleSupplier volume;
    private final java.util.function.Consumer<String> secours;
    private final LinkedBlockingDeque<Parole> file = new LinkedBlockingDeque<>();
    private volatile Parole enCours;
    private volatile boolean coupe;
    public volatile String texte = "";

    private Process piper;
    private Writer entree;
    private final BlockingQueue<String> faits = new LinkedBlockingQueue<>();
    private int numero;
    /** Phrases courtes déjà dites (« Oui ? », « Recalcul… ») : prêtes tout de suite. */
    private final Map<String, byte[]> cache = new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, byte[]> e) { return size() > 40; }
    };

    /** @param dossier où est Piper, ou null s'il n'y en a pas ; {@code secours} : voix du système, qui rend la main une fois la phrase dite. */
    public Voix(Supplier<Path> dossier, DoubleSupplier volume, java.util.function.Consumer<String> secours) {
        this.dossier = dossier;
        this.volume = volume;
        this.secours = secours;
        Thread t = new Thread(this::boucle, "MinePhone-Lumi-voix");
        t.setDaemon(true);
        t.start();
    }

    public boolean parle() { return enCours != null; }

    public void dis(String s, Runnable apres) { file.add(new Parole(() -> s, "", apres)); }

    /** Annonce d'un canal (le GPS) : remplace celle qui attendait. {@code vite} : coupe aussi celle en cours. Texte null : plus rien à dire. */
    public void annonce(String canal, Supplier<String> s, boolean vite) {
        tais(canal, vite);
        file.add(new Parole(s, canal, null));
    }

    public void tais(String canal, boolean aussiEnCours) {
        file.removeIf(p -> p.canal.equals(canal));
        Parole p = enCours;
        if (aussiEnCours && p != null && p.canal.equals(canal)) coupe = true;
    }

    /** Coupe la phrase en cours. */
    public void stop() { coupe = true; }

    /** Ouvre Piper à l'avance. */
    public void prepare() { file.add(new Parole(() -> null, "", null)); }

    private void boucle() {
        while (true) {
            Parole p;
            try {
                p = file.take();
            } catch (InterruptedException e) {
                return;
            }
            coupe = false;
            try {
                String s = p.texte.get();
                if (s == null) lance();
                else {
                    enCours = p;
                    texte = s;
                    if (!prononce(s)) secours.accept(s);
                }
            } catch (Throwable ignored) { // une phrase perdue ne doit pas la rendre muette
            } finally {
                enCours = null;
                texte = "";
                if (p.apres != null) p.apres.run();
            }
        }
    }

    /** Phrases d'un texte : la première part tout de suite, les suivantes se préparent pendant qu'elle parle. */
    static List<String> phrases(String s) {
        List<String> l = new ArrayList<>();
        for (String p : s.replace('\n', ' ').replaceAll("[«»\"]", "").split("(?<=[.!?…])\\s+")) {
            p = p.strip();
            if (p.isEmpty()) continue;
            if (!l.isEmpty() && l.get(l.size() - 1).length() < 12) l.set(l.size() - 1, l.get(l.size() - 1) + " " + p);
            else l.add(p);
        }
        return l;
    }

    private boolean lance() {
        if (piper != null && piper.isAlive()) return true;
        Path d = dossier.get();
        if (d == null || !Files.exists(d.resolve("piper.exe"))) return false;
        try {
            Files.createDirectories(d.resolve("dit"));
            try (var f = Files.list(d.resolve("dit"))) {
                for (Path p : f.toList()) Files.deleteIfExists(p);
            }
            // Chemins relatifs : un nom de compte Windows accentué ne passerait pas.
            piper = new ProcessBuilder(d.resolve("piper.exe").toString(), "--model", "voice.onnx", "--json-input", "--length_scale", "0.95", "--sentence_silence", "0.12", "-q")
                    .directory(d.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            entree = piper.outputWriter(StandardCharsets.UTF_8);
            faits.clear();
            BufferedReader r = new BufferedReader(new InputStreamReader(piper.getInputStream(), StandardCharsets.UTF_8));
            Thread t = new Thread(() -> {
                try {
                    for (String l; (l = r.readLine()) != null; ) faits.add(new File(l.strip()).getName());
                } catch (IOException ignored) {}
                faits.add("");
            }, "MinePhone-Lumi-piper");
            t.setDaemon(true);
            t.start();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private boolean prononce(String s) throws Exception {
        if (!lance()) return false;
        Path dit = dossier.get().resolve("dit");
        List<String> l = phrases(s), noms = new ArrayList<>();
        for (String p : l) {
            if (cache.containsKey(p)) {
                noms.add("");
                continue;
            }
            String n = ++numero + ".wav";
            noms.add(n);
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("text", p);
            o.addProperty("output_file", "dit/" + n);
            entree.write(o + "\n");
        }
        entree.flush();
        try (SourceDataLine out = AudioSystem.getSourceDataLine(new AudioFormat(FREQ, 16, 1, true, false))) {
            out.open(new AudioFormat(FREQ, 16, 1, true, false), FREQ / 3);
            out.start();
            for (int i = 0; i < l.size() && !coupe; i++) {
                byte[] son = cache.get(l.get(i));
                if (son == null) {
                    if (!attend(noms.get(i))) return i > 0 || coupe; // coupée : surtout ne pas la faire dire par la voix de secours
                    son = echantillons(Files.readAllBytes(dit.resolve(noms.get(i))));
                    if (l.get(i).length() < 45) cache.put(l.get(i), son);
                }
                joue(out, son);
            }
            if (coupe) out.flush();
            else out.drain();
        } finally {
            for (String n : noms) if (!n.isEmpty()) try {
                Files.deleteIfExists(dit.resolve(n));
            } catch (IOException ignored) {} // encore en cours d'écriture : effacé au prochain lancement
        }
        return true;
    }

    private boolean attend(String nom) throws InterruptedException {
        long fin = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < fin) {
            String f = faits.poll(500, TimeUnit.MILLISECONDS);
            if (f == null) {
                if (coupe) return false;
                continue;
            }
            if (f.equals(nom)) return true;
            if (f.isEmpty()) break; // Piper s'est arrêté
        }
        if (piper != null) piper.destroy();
        piper = null;
        return false;
    }

    /** Données d'un fichier WAV, sans son en-tête. */
    static byte[] echantillons(byte[] wav) {
        for (int i = 12; i + 8 <= wav.length; ) {
            int n = wav[i + 4] & 255 | (wav[i + 5] & 255) << 8 | (wav[i + 6] & 255) << 16 | (wav[i + 7] & 255) << 24;
            if (wav[i] == 'd' && wav[i + 1] == 'a' && wav[i + 2] == 't' && wav[i + 3] == 'a') return java.util.Arrays.copyOfRange(wav, i + 8, Math.min(wav.length, n < 0 ? wav.length : i + 8 + n));
            i += 8 + Math.max(0, n) + (n & 1);
        }
        return new byte[0];
    }

    private void joue(SourceDataLine out, byte[] son) {
        byte[] b = new byte[2048];
        for (int o = 0; o < son.length && !coupe; o += b.length) {
            int n = Math.min(b.length, son.length - o) & ~1;
            double vol = volume.getAsDouble(); // relu en continu : boutons de volume pendant qu'elle parle
            for (int i = 0; i < n; i += 2) {
                int s = Math.max(-32768, Math.min(32767, (int) ((short) (son[o + i] & 255 | son[o + i + 1] << 8) * vol)));
                b[i] = (byte) s;
                b[i + 1] = (byte) (s >> 8);
            }
            out.write(b, 0, n);
        }
    }
}
