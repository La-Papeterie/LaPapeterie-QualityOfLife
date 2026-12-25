package com.cinematv.media;

import com.cinematv.CinemaTV;
import com.cinematv.network.MediaPacket;
import com.cinematv.network.ModNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import com.cinematv.forge.PacketDistributor;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Côté serveur : fichiers du monde, rangés dans {@code <monde>/cinematv_media/} et ses dossiers (voir {@link MediaNames}).
 * Le nom d'un média est son chemin depuis ce dossier, avec des « / ».
 * Seul le joueur qui joue un média (le contrôleur) le télécharge : les autres reçoivent image et son diffusés.
 */
public final class MediaStore {
    public static final long MAX_FILE = 400L * 1024 * 1024;
    public static final String[] EXTENSIONS = {"mp3", "ogg", "wav", "flac", "m4a", "aac", "opus", "webm", "mp4", "m4v", "mkv", "mov",
            "png", "jpg", "jpeg", "gif", "webp", "bmp"};
    private static final int CHUNKS_PER_TICK = 6;
    /** Octets envoyés et pas encore reçus par le joueur : au-delà, on attend (sa connexion ne suit pas). */
    private static final long WINDOW = 1024 * 1024;
    /** Arrière-plan : au plus 1,2 Mo/s par joueur et 4,8 Mo/s pour tout le serveur, sans remplir la connexion du joueur. */
    private static final int BACK_PER_PLAYER = 2, BACK_TOTAL = 8;
    private static final long BACK_WINDOW = 256 * 1024;

    private static MinecraftServer server;

    private static final class Download {
        final UUID player;
        final String name;
        final Path file;
        final long size;
        long offset, acked;
        /** Préparé d'avance : cède la place à ce que le joueur attend. */
        boolean background;

        Download(UUID player, String name, Path file, long size) {
            this.player = player;
            this.name = name;
            this.file = file;
            this.size = size;
        }
    }

    private static final List<Download> DOWNLOADS = new ArrayList<>();
    /** Imports en cours : joueur + nom -> octets reçus. */
    private static final Map<String, Long> UPLOADS = new HashMap<>();

    public static void setServer(MinecraftServer s) {
        server = s;
        DOWNLOADS.clear();
        UPLOADS.clear();
        try { // dossiers prêts à remplir
            Files.createDirectories(dir().resolve("papeflix/films"));
            Files.createDirectories(dir().resolve("papeflix/series"));
            Path help = dir().resolve("papeflix/LISEZ-MOI.txt");
            if (!Files.exists(help)) Files.writeString(help, """
                    Papeflix range les vidéos tout seul. Le nom du fichier est le titre affiché.

                    Films   : films/Le Titre.mp4
                    Séries  : series/GameOfThrone/episode1.mp4
              ou, par saison : series/GameOfThrone/Saison 1/episode1.mp4

                    Formats lus : mp4 (H.264 et AAC), m4v, webm, mkv, mov. Pas les avi.
                    Pas besoin de redémarrer le serveur.
                    """);
        } catch (IOException e) {
            CinemaTV.LOGGER.warn("Médiathèque : {}", e.toString());
        }
    }

    /** Fichiers de la médiathèque, dossiers compris. */
    private static Stream<Path> files() throws IOException {
        return Files.walk(dir(), 6).filter(Files::isRegularFile);
    }

    private static String relative(Path f) throws IOException {
        return clean(dir().relativize(f).toString());
    }

    private static Path dir() throws IOException {
        Path d = server.getWorldPath(LevelResource.ROOT).resolve("cinematv_media");
        Files.createDirectories(d);
        return d;
    }

    /** Fichier de ce nom sûr. Un fichier déposé à la main peut avoir un nom que {@link #clean} modifie (apostrophe, crochets…). */
    private static Path find(String name) throws IOException {
        Path exact = dir().resolve(name);
        if (Files.isRegularFile(exact)) return exact;
        Path root = dir();
        try (Stream<Path> files = files()) {
            return files.filter(f -> name.equals(clean(root.relativize(f).toString()))).findFirst().orElse(exact);
        }
    }

    /** Partie solo ou hébergée ici : le fichier est déjà sur ce disque, rien à télécharger. Sinon null. */
    public static Path local(String raw) throws IOException {
        String name = clean(raw);
        if (name == null || server == null || server.isDedicatedServer() || !server.isRunning()) return null;
        Path f = dir().resolve(name);
        return Files.isRegularFile(f) ? f : null;
    }

    /** Durées déjà lues : « nom, taille, date » vers millisecondes. */
    private static final Map<String, Long> DURATIONS = new java.util.concurrent.ConcurrentHashMap<>();

    private static long duration(Path f) throws IOException {
        String key = f + "|" + Files.size(f) + "|" + Files.getLastModifiedTime(f).toMillis();
        return DURATIONS.computeIfAbsent(key, k -> MediaInfo.durationMs(f));
    }

    /** Avertissement si Chrome lira ce film sans le son, ou "". */
    public static String silentWarning(String raw) {
        String name = clean(raw);
        if (name == null || server == null) return "";
        try {
            Path f = find(name);
            String k = Files.isRegularFile(f) ? MediaInfo.silentAudio(f) : null;
            return k == null ? "" : "« " + name + " » a un son " + k + " que le navigateur ne sait pas lire : le film sera muet. Convertis son audio en AAC ou en Opus (le 5.1 est gardé).";
        } catch (IOException e) {
            return "";
        }
    }

    /** Durée (ms) d'une vidéo de la médiathèque ; -1 si elle n'existe pas ou n'a pas de durée lisible. */
    public static long durationMs(String raw) {
        String name = clean(raw);
        if (name == null || server == null) return -1;
        try {
            Path f = find(name);
            return Files.isRegularFile(f) ? duration(f) : -1;
        } catch (IOException e) {
            return -1;
        }
    }

    /**
     * Nom de média sûr, ou null : dossiers séparés par « / », caractères simples, extension autorisée.
     * Un dossier ou un fichier qui commence par un point est refusé : impossible de sortir de la médiathèque.
     */
    public static String clean(String name) {
        if (name == null) return null;
        String[] parts = name.replace('\\', '/').split("/");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isBlank()) continue;
            StringBuilder sb = new StringBuilder();
            for (char c : parts[i].trim().toCharArray())
                sb.append(Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '_' || c == ' ' || c == '(' || c == ')' ? c : '_');
            String s = sb.toString();
            if (s.length() > 120) s = s.substring(s.length() - 120).trim();
            if (i < parts.length - 1) s = s.replaceAll("[. ]+$", ""); // Windows ne garde pas un dossier fini par un point
            if (s.isEmpty() || s.startsWith(".")) return null;
            if (out.length() > 0) out.append('/');
            out.append(s);
        }
        String s = out.toString();
        int dot = s.lastIndexOf('.');
        if (dot <= s.lastIndexOf('/') || s.length() > 240) return null;
        String ext = s.substring(dot + 1).toLowerCase(Locale.ROOT);
        for (String e : EXTENSIONS) if (e.equals(ext)) return s;
        return null;
    }

    public static void handle(ServerPlayer player, MediaPacket p) {
        if (server == null) server = player.server;
        try {
            switch (p.op()) {
                case MediaPacket.LIST_REQ -> sendList(player);
                case MediaPacket.UPLOAD -> upload(player, p);
                case MediaPacket.DOWNLOAD_REQ -> download(player, p);
                case MediaPacket.URGENT -> {
                    for (Download d : DOWNLOADS) if (d.player.equals(player.getUUID()) && d.name.equals(p.name())) d.background = false;
                }
                case MediaPacket.DELETE -> delete(player, p.name());
                case MediaPacket.ACK -> {
                    for (Download d : DOWNLOADS)
                        if (d.player.equals(player.getUUID()) && d.name.equals(p.name())) d.acked = Math.max(d.acked, p.offset());
                }
                default -> {}
            }
        } catch (IOException e) {
            CinemaTV.LOGGER.warn("Médiathèque : {}", e.toString());
            info(player, "Erreur : " + e.getMessage());
        }
    }

    private static void info(ServerPlayer player, String msg) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), MediaPacket.simple(MediaPacket.INFO, msg));
    }

    private static void sendList(ServerPlayer player) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (Stream<Path> files = files()) {
            files.sorted().forEach(f -> {
                try {
                    String name = relative(f);
                    if (name == null) return; // .part, texte…
                    sb.append(name).append('\t').append(Files.size(f)).append('\t').append(duration(f)).append('\n');
                } catch (IOException ignored) {
                }
            });
        }
        byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);
        if (data.length > MediaPacket.MAX_LIST) { // coupé à la fin d'une ligne
            int end = MediaPacket.MAX_LIST;
            while (end > 0 && data[end - 1] != '\n') end--;
            data = java.util.Arrays.copyOf(data, end);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MediaPacket(MediaPacket.LIST, "", 0, 0, data));
    }

    private static void upload(ServerPlayer player, MediaPacket p) throws IOException {
        String name = clean(p.name().substring(p.name().lastIndexOf('/') + 1));
        if (name == null || p.total() <= 0 || p.total() > MAX_FILE || p.data().length > MediaPacket.MAX_CHUNK + 1024) return;
        String key = player.getUUID() + "/" + name;
        long expected = UPLOADS.getOrDefault(key, 0L);
        if (p.offset() == 0) expected = 0;
        if (p.offset() != expected) return; // morceau hors séquence : ignoré
        Path part = dir().resolve(name + ".part");
        try (RandomAccessFile raf = new RandomAccessFile(part.toFile(), "rw")) {
            if (p.offset() == 0) raf.setLength(0);
            raf.seek(p.offset());
            raf.write(p.data());
        }
        long got = p.offset() + p.data().length;
        if (got >= p.total()) {
            UPLOADS.remove(key);
            Files.move(part, dir().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            player.displayClientMessage(Component.literal("Média importé : " + name), false);
            CinemaTV.LOGGER.info("Médiathèque : {} importé par {}", name, player.getName().getString());
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) sendList(sp);
        } else {
            UPLOADS.put(key, got);
        }
    }

    private static void download(ServerPlayer player, MediaPacket p) throws IOException {
        String name = clean(p.name());
        if (name == null) return;
        Path f = find(name);
        if (!Files.isRegularFile(f)) {
            info(player, "Média introuvable : " + name);
            sendList(player);
            return;
        }
        DOWNLOADS.removeIf(d -> d.player.equals(player.getUUID()) && d.name.equals(name));
        Download d = new Download(player.getUUID(), name, f, Files.size(f));
        // Reprise d'un téléchargement coupé, si le fichier n'a pas changé entre-temps
        if (p.total() == d.size && p.offset() > 0 && p.offset() < d.size) d.offset = d.acked = p.offset();
        d.background = p.data().length > 0;
        DOWNLOADS.add(d);
    }

    private static void delete(ServerPlayer player, String raw) throws IOException {
        String name = clean(raw);
        if (name == null) return;
        Files.deleteIfExists(find(name));
        info(player, "Média supprimé : " + name);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) sendList(sp);
    }

    /** Envoie quelques morceaux par tick à chaque joueur qui télécharge : d'abord ce qu'il attend, puis l'arrière-plan. */
    public static void tick() {
        if (server == null || DOWNLOADS.isEmpty()) return;
        DOWNLOADS.removeIf(d -> server.getPlayerList().getPlayer(d.player) == null);
        Map<UUID, Integer> sent = new HashMap<>();
        java.util.Set<UUID> waiting = new java.util.HashSet<>();
        for (Download d : DOWNLOADS) if (!d.background) waiting.add(d.player);
        for (Iterator<Download> it = DOWNLOADS.iterator(); it.hasNext(); ) {
            Download d = it.next();
            if (d.background) continue;
            int n = send(d, CHUNKS_PER_TICK - sent.getOrDefault(d.player, 0), WINDOW);
            if (n > 0) sent.merge(d.player, n, Integer::sum);
            if (n < 0 || d.offset >= d.size) it.remove();
        }
        int room = BACK_TOTAL;
        for (Iterator<Download> it = DOWNLOADS.iterator(); it.hasNext() && room > 0; ) {
            Download d = it.next();
            if (!d.background || waiting.contains(d.player)) continue;
            int n = send(d, Math.min(room, BACK_PER_PLAYER), BACK_WINDOW);
            if (n > 0) room -= n;
            if (n < 0 || d.offset >= d.size) it.remove();
        }
        if (DOWNLOADS.size() > 1) java.util.Collections.rotate(DOWNLOADS, 1); // chacun son tour en tête
    }

    /** Envoie au plus {@code max} morceaux ; renvoie leur nombre, ou -1 si le fichier ne se lit plus. */
    private static int send(Download d, int max, long window) {
        if (max <= 0 || d.offset - d.acked >= window) return 0;
        ServerPlayer p = server.getPlayerList().getPlayer(d.player);
        int n = 0;
        try (RandomAccessFile raf = new RandomAccessFile(d.file.toFile(), "r")) {
            while (n < max && d.offset < d.size && d.offset - d.acked < window) {
                byte[] b = new byte[(int) Math.min(MediaPacket.MAX_CHUNK, d.size - d.offset)];
                raf.seek(d.offset);
                raf.readFully(b);
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new MediaPacket(MediaPacket.CHUNK, d.name, d.offset, d.size, b));
                d.offset += b.length;
                n++;
            }
            return n;
        } catch (IOException e) {
            return -1;
        }
    }

    private MediaStore() {}
}
