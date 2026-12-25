package com.cinematv.client;

import com.cinematv.CinemaTV;
import com.cinematv.network.MediaPacket;
import com.cinematv.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Côté client : liste de la médiathèque du serveur, cache local des fichiers téléchargés
 * ({@code .minecraft/cinematv_cache/}) et import de fichiers depuis l'ordinateur du joueur.
 */
public final class MediaCache {
    private static final MediaCache INSTANCE = new MediaCache();

    public static MediaCache get() {
        return INSTANCE;
    }

    /** {@code dur} : durée d'une vidéo en ms, -1 si inconnue. */
    public record Item(String name, long size, long dur) {}

    private volatile List<Item> list = List.of();
    public volatile String lastInfo = "";
    private final Set<String> downloading = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> progress = new ConcurrentHashMap<>();

    /** Place à laisser libre sur le disque du joueur (octets). */
    private static final long DISK_SPARE = 5L << 30;
    /** Vidéo en cours de préparation en arrière-plan, ou null. */
    private String background;
    private int ticks;

    // Import en cours
    private Path uploadFile;
    private String uploadName;
    private long uploadSize, uploadOffset;
    private final Deque<Path> uploadQueue = new ArrayDeque<>();

    /** Écriture des fichiers reçus, hors du fil d'affichage : rouvrir un gros fichier à chaque morceau faisait tomber le jeu à 4 images/s. */
    private static final java.util.concurrent.ExecutorService DISK = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "CinemaTV-Cache");
        t.setDaemon(true);
        return t;
    });
    /** Fichier en cours d'écriture, gardé ouvert (fil DISK seulement). */
    private static RandomAccessFile open;
    private static Path openPath;

    private MediaCache() {}

    public List<Item> list() {
        return list;
    }

    /** Vrai si la liste du serveur est arrivée (sans elle, un vieux fichier du cache serait pris pour bon). */
    public boolean listed() {
        return !list.isEmpty();
    }

    /** Lance le téléchargement s'il n'est ni fini ni en cours. Un seul fichier attendu à la fois : renvoie faux s'il faut patienter. */
    public boolean prefetch(String name) {
        if (cachedUri(name) != null) return true;
        if (name.equals(background) || downloading.isEmpty() || downloading.size() == 1 && background != null) request(name, false);
        return false;
    }

    private static String part(String name, long size) {
        return name + "." + size + ".part"; // la taille évite de reprendre un fichier remplacé depuis
    }

    /** Demande un fichier au serveur, à partir de ce qu'on en a déjà. Déjà en cours en arrière-plan : il passe devant. */
    private void request(String name, boolean back) {
        if (!downloading.add(name)) {
            if (!back && name.equals(background)) {
                background = null;
                ModNetwork.CHANNEL.sendToServer(MediaPacket.simple(MediaPacket.URGENT, name));
            }
            return;
        }
        long size = sizeOf(name), have = 0;
        try {
            Path f = dir().resolve(part(name, size));
            have = Files.isRegularFile(f) ? Files.size(f) : 0;
            if (have >= size) have = 0;
        } catch (IOException ignored) {
            // illisible : on repart du début
        }
        if (back) background = name;
        ModNetwork.CHANNEL.sendToServer(new MediaPacket(MediaPacket.DOWNLOAD_REQ, name, have, size, new byte[back ? 1 : 0]));
    }

    /** Dès la connexion : prépare une par une les vidéos du serveur, les plus légères d'abord. */
    private void preload() {
        if (ticks++ % 6000 == 20) refresh(); // à l'arrivée, puis toutes les 5 minutes : des vidéos ont pu être ajoutées
        if (ticks % 40 != 0 || !downloading.isEmpty() || !listed() || !com.cinematv.ClientConfig.PRELOAD.get()) return;
        try {
            long room = Files.getFileStore(dir()).getUsableSpace() - DISK_SPARE;
            list.stream().filter(i -> com.cinematv.media.MediaNames.video(i.name))
                    .filter(i -> i.size <= room && cachedUri(i.name) == null)
                    .min(java.util.Comparator.comparingLong(Item::size)).ifPresent(i -> request(i.name, true));
        } catch (IOException e) {
            CinemaTV.LOGGER.warn("Cache média : {}", e.toString());
        }
    }

    public void refresh() {
        ModNetwork.CHANNEL.sendToServer(MediaPacket.simple(MediaPacket.LIST_REQ, ""));
    }

    private static Path dir() throws IOException {
        Path d = Minecraft.getInstance().gameDirectory.toPath().resolve("cinematv_cache");
        Files.createDirectories(d);
        return d;
    }

    private long sizeOf(String name) {
        for (Item i : list) if (i.name.equals(name)) return i.size;
        return -1;
    }

    /** Adresse locale d'un média (file://…), ou page d'attente pendant le téléchargement. */
    /** Fichier déjà en cache (sans lancer de téléchargement), ou null. */
    public String cachedUri(String name) {
        try {
            Path here = com.cinematv.media.MediaStore.local(name);
            if (here != null) return here.toUri().toString();
            Path f = dir().resolve(name);
            long expected = sizeOf(name);
            return Files.isRegularFile(f) && (expected < 0 || Files.size(f) == expected) ? f.toUri().toString() : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Dossier du cache local (aussi utilisé pour la page de l'OS télé). */
    public static Path cacheDir() throws IOException {
        return dir();
    }

    public String localUrl(String name) {
        String have = cachedUri(name);
        if (have != null) return have;
        request(name, false);
        return "data:text/html;charset=utf-8," + URLEncoder.encode(
                "<body style='margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#000;"
                        + "color:#9ad;font:28px sans-serif'>Téléchargement de « " + name + " »…</body>", StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    /** Avancement du téléchargement (0..1) ou -1. */
    public float downloadProgress(String name) {
        Long p = progress.get(name);
        long s = sizeOf(name);
        return p == null || s <= 0 ? -1 : p / (float) s;
    }

    public void handle(MediaPacket p) {
        switch (p.op()) {
            case MediaPacket.LIST -> {
                List<Item> out = new ArrayList<>();
                for (String line : new String(p.data(), StandardCharsets.UTF_8).split("\n")) {
                    String[] c = line.split("\t");
                    if (c.length < 3 || !c[0].equals(com.cinematv.media.MediaStore.clean(c[0]))) continue; // jamais hors du cache
                    try {
                        out.add(new Item(c[0], Long.parseLong(c[1]), Long.parseLong(c[2].trim())));
                    } catch (NumberFormatException ignored) {
                    }
                }
                out.sort(java.util.Comparator.comparing(Item::name, com.cinematv.media.MediaNames.ORDER));
                list = List.copyOf(out);
                downloading.removeIf(n -> sizeOf(n) < 0); // supprimée du serveur entre-temps
                if (background != null && !downloading.contains(background)) background = null;
            }
            case MediaPacket.INFO -> {
                lastInfo = p.name();
                var pl = Minecraft.getInstance().player;
                if (pl != null) pl.displayClientMessage(Component.literal(p.name()), true);
            }
            case MediaPacket.CHUNK -> chunk(p);
            default -> {}
        }
    }

    private void chunk(MediaPacket p) {
        if (!p.name().equals(com.cinematv.media.MediaStore.clean(p.name()))) return;
        DISK.execute(() -> {
            try {
                write(p);
            } catch (IOException e) {
                shut();
                CinemaTV.LOGGER.warn("Cache média : {}", e.toString());
                Minecraft.getInstance().execute(() -> ended(p.name()));
            }
        });
    }

    /** Fil DISK. */
    private void write(MediaPacket p) throws IOException {
        Path part = dir().resolve(part(p.name(), p.total()));
        if (!part.equals(openPath)) {
            shut();
            Files.createDirectories(part.getParent());
            open = new RandomAccessFile(part.toFile(), "rw");
            openPath = part;
        }
        if (p.offset() == 0) open.setLength(0);
        if (p.offset() > open.length()) return; // reste d'un envoi abandonné : il laisserait un trou
        open.seek(p.offset());
        open.write(p.data());
        long got = p.offset() + p.data().length;
        boolean done = got >= p.total();
        if (done) {
            shut();
            Files.move(part, dir().resolve(p.name()), StandardCopyOption.REPLACE_EXISTING);
        }
        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().getConnection() == null) return;
            progress.put(p.name(), got);
            ModNetwork.CHANNEL.sendToServer(new MediaPacket(MediaPacket.ACK, p.name(), got, p.total(), new byte[0]));
            if (!done) return;
            ended(p.name());
            BrowserManager.get().reloadMedia(p.name());
        });
    }

    private void ended(String name) {
        downloading.remove(name);
        progress.remove(name);
        if (name.equals(background)) background = null;
    }

    /** Fil DISK. */
    private static void shut() {
        try {
            if (open != null) open.close();
        } catch (IOException ignored) {
            // rien à sauver : la reprise repart de la taille du fichier
        }
        open = null;
        openPath = null;
    }

    // ------------------------------------------------------------------ import

    /** Ouvre le sélecteur de fichiers de Windows (dans un fil à part pour ne pas figer le jeu). */
    public void pickAndUpload() {
        Thread t = new Thread(() -> {
            try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                var filters = stack.mallocPointer(com.cinematv.media.MediaStore.EXTENSIONS.length);
                for (String e : com.cinematv.media.MediaStore.EXTENSIONS) filters.put(stack.UTF8("*." + e));
                filters.flip();
                String res = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Importer un média",
                        "", filters, "Musiques, vidéos, images", true);
                if (res == null) return;
                for (String s : res.split("\\|")) {
                    Path f = Path.of(s);
                    Minecraft.getInstance().execute(() -> uploadQueue.add(f));
                }
            } catch (Throwable e) {
                CinemaTV.LOGGER.warn("Sélecteur de fichiers : {}", e.toString());
            }
        }, "CinemaTV-FilePicker");
        t.setDaemon(true);
        t.start();
    }

    public String uploadStatus() {
        if (uploadFile == null) return uploadQueue.isEmpty() ? "" : "En attente : " + uploadQueue.size();
        return "Import de " + uploadName + " : " + (uploadSize == 0 ? 0 : uploadOffset * 100 / uploadSize) + " %"
                + (uploadQueue.isEmpty() ? "" : " (+" + uploadQueue.size() + ")");
    }

    /** Envoie quelques morceaux par tick (appelé à chaque tick client). */
    public void tick() {
        if (Minecraft.getInstance().getConnection() == null) {
            uploadFile = null;
            uploadQueue.clear();
            DISK.execute(MediaCache::shut);
            downloading.clear(); // un téléchargement coupé par une déconnexion doit pouvoir repartir
            progress.clear();
            background = null;
            list = List.of(); // celle d'un autre serveur
            ticks = 0;
            return;
        }
        if (Minecraft.getInstance().player != null) preload();
        if (uploadFile == null) {
            Path next = uploadQueue.poll();
            if (next == null) return;
            String name = com.cinematv.media.MediaStore.clean(next.getFileName().toString());
            try {
                long size = Files.size(next);
                if (name == null || size <= 0 || size > com.cinematv.media.MediaStore.MAX_FILE) {
                    say("Fichier refusé (type non pris en charge ou plus de 400 Mo) : " + next.getFileName());
                    return;
                }
                uploadFile = next;
                uploadName = name;
                uploadSize = size;
                uploadOffset = 0;
            } catch (IOException e) {
                say("Lecture impossible : " + e.getMessage());
                return;
            }
        }
        try (RandomAccessFile raf = new RandomAccessFile(uploadFile.toFile(), "r")) {
            for (int i = 0; i < 6 && uploadOffset < uploadSize; i++) {
                int len = (int) Math.min(MediaPacket.MAX_CHUNK, uploadSize - uploadOffset);
                byte[] b = new byte[len];
                raf.seek(uploadOffset);
                raf.readFully(b);
                ModNetwork.CHANNEL.sendToServer(new MediaPacket(MediaPacket.UPLOAD, uploadName, uploadOffset, uploadSize, b));
                uploadOffset += len;
            }
        } catch (IOException e) {
            say("Import interrompu : " + e.getMessage());
            uploadFile = null;
            return;
        }
        if (uploadOffset >= uploadSize) uploadFile = null;
    }

    private static void say(String s) {
        var pl = Minecraft.getInstance().player;
        if (pl != null) pl.displayClientMessage(Component.literal(s), false);
    }

    public void delete(String name) {
        ModNetwork.CHANNEL.sendToServer(MediaPacket.simple(MediaPacket.DELETE, name));
    }
}
