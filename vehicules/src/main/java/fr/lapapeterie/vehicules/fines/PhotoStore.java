package fr.lapapeterie.vehicules.fines;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.network.FinePackets;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Photos des radars, stockées en JPEG dans {@code <monde>/lapapeterie_photos/<n° avis>.jpg}.
 * Seul le client à qui le serveur a demandé la photo peut l'envoyer.
 */
public final class PhotoStore {
    public static final int MAX_SIZE = 2 * 1024 * 1024;
    private static final long UPLOAD_TIMEOUT_MS = 60_000;
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8};

    private record Upload(UUID player, long expiresAt, ByteArrayOutputStream data) {}

    private static final Map<Long, Upload> PENDING = new HashMap<>();

    private PhotoStore() {}

    private static Path dir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("lapapeterie_photos");
    }

    /** Autorise ce joueur à envoyer la photo de l'avis. */
    public static void expect(long fineId, UUID photographer) {
        long now = System.currentTimeMillis();
        PENDING.values().removeIf(u -> u.expiresAt() < now);
        PENDING.put(fineId, new Upload(photographer, now + UPLOAD_TIMEOUT_MS, new ByteArrayOutputStream()));
    }

    public static void receive(ServerPlayer player, FinePackets.PhotoChunk chunk) {
        Upload upload = PENDING.get(chunk.fineId());
        if (upload == null || !upload.player().equals(player.getUUID()) || upload.expiresAt() < System.currentTimeMillis()
                || chunk.total() <= 0 || chunk.total() > MAX_SIZE / FinePackets.PhotoChunk.CHUNK_SIZE + 1) {
            return;
        }
        upload.data().writeBytes(chunk.data());
        if (upload.data().size() > MAX_SIZE) {
            PENDING.remove(chunk.fineId());
            return;
        }
        if (chunk.index() + 1 < chunk.total()) {
            return;
        }
        PENDING.remove(chunk.fineId());
        byte[] jpeg = upload.data().toByteArray();
        if (jpeg.length < 2 || jpeg[0] != JPEG_MAGIC[0] || jpeg[1] != JPEG_MAGIC[1]) {
            return;
        }
        Fine fine = FineData.get(player.server).get(chunk.fineId());
        if (fine == null) {
            return;
        }
        try {
            Path dir = dir(player.server);
            Files.createDirectories(dir);
            Files.write(dir.resolve(fine.id + ".jpg"), jpeg);
            fine.hasPhoto = true;
            FineData.get(player.server).setDirty();
        } catch (IOException e) {
            LaPapeterieVehicules.LOGGER.warn("Impossible d'enregistrer la photo de l'avis n° {}", fine.id, e);
        }
    }

    @Nullable
    public static byte[] read(MinecraftServer server, long fineId) {
        try {
            Path file = dir(server).resolve(fineId + ".jpg");
            return Files.exists(file) ? Files.readAllBytes(file) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void clear() {
        PENDING.clear();
    }
}
