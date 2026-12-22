package com.cinematv.media;

import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.Locale;

/** Durée d'une vidéo lue dans son en-tête (MP4/MOV et WebM/MKV), sans rien décoder. */
public final class MediaInfo {
    /** Durée en millisecondes, ou -1 si le fichier n'en donne pas. */
    public static long durationMs(Path file) {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            long ms = n.endsWith(".mp4") || n.endsWith(".m4v") || n.endsWith(".mov") ? mp4(f, 0, f.length())
                    : n.endsWith(".webm") || n.endsWith(".mkv") ? matroska(f) : -1;
            return ms > 0 && ms < 24 * 3600_000L ? ms : -1;
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }

    /** Boîtes MP4 : moov (au début ou à la fin du fichier) puis mvhd (échelle et durée). */
    private static long mp4(RandomAccessFile f, long from, long to) throws IOException {
        long unit = 0;
        for (long p = from; p + 8 <= to; ) {
            f.seek(p);
            long size = f.readInt() & 0xFFFFFFFFL;
            int type = f.readInt();
            int head = 8;
            if (size == 1) {
                size = f.readLong();
                head = 16;
            } else if (size == 0) size = to - p;
            if (size < head) return -1;
            if (type == 0x6D6F6F76) return mp4(f, p + head, Math.min(to, p + size)); // moov
            if (type == 0x6D766864) { // mvhd
                int version = f.readByte();
                f.skipBytes(3 + (version == 1 ? 16 : 8));
                long scale = f.readInt() & 0xFFFFFFFFL, dur = version == 1 ? f.readLong() : f.readInt() & 0xFFFFFFFFL;
                if (scale > 0 && dur > 0 && dur != 0xFFFFFFFFL) return (long) (dur * 1000.0 / scale);
                unit = scale; // MP4 découpé en fragments : la durée est plus loin, dans mvex/mehd
            }
            if (type == 0x6D766578 && unit > 0) { // mvex
                f.seek(p + head + 4);
                if (f.readInt() == 0x6D656864) { // mehd
                    int version = f.readByte();
                    f.skipBytes(3);
                    return (long) ((version == 1 ? f.readLong() : f.readInt() & 0xFFFFFFFFL) * 1000.0 / unit);
                }
            }
            p += size;
        }
        return -1;
    }

    /** Éléments EBML : Segment (0x18538067) > Info (0x1549A966) > TimecodeScale et Duration ; sinon l'heure du dernier bloc. */
    private static long matroska(RandomAccessFile f) throws IOException {
        long end = f.length(), scale = 1_000_000;
        double dur = -1;
        long last = -1;
        for (long p = 0; p < end; ) {
            f.seek(p);
            int id = (int) vint(f, true);
            long size = vint(f, false), data = f.getFilePointer();
            if (id == 0x18538067) { // on entre dedans
                p = data;
                continue;
            }
            if (id == 0x1549A966) {
                long stop = data + size;
                for (long q = data; q < stop; ) {
                    f.seek(q);
                    int k = (int) vint(f, true);
                    int s = (int) vint(f, false);
                    long d = f.getFilePointer();
                    if (k == 0x2AD7B1) {
                        scale = 0;
                        for (int i = 0; i < s; i++) scale = scale << 8 | f.readUnsignedByte();
                    } else if (k == 0x4489) dur = s == 4 ? f.readFloat() : f.readDouble();
                    q = d + s;
                }
                if (dur > 0) return (long) (dur * scale / 1_000_000);
            }
            if (id == 0x1F43B675 && (int) vint(f, true) == 0xE7) { // Cluster : son heure est écrite en premier
                last = 0;
                for (int i = (int) vint(f, false); i > 0; i--) last = last << 8 | f.readUnsignedByte();
            }
            if (size < 0) break; // taille inconnue (flux en direct)
            p = data + size;
        }
        return last <= 0 ? -1 : last * scale / 1_000_000 + 1000;
    }

    /** Entier EBML de longueur variable ; {@code keep} garde le bit de longueur (identifiants). -1 = taille inconnue. */
    private static long vint(RandomAccessFile f, boolean keep) throws IOException {
        int b = f.read();
        if (b < 0) throw new EOFException();
        int len = Integer.numberOfLeadingZeros(b) - 24 + 1;
        if (len > 8) throw new IOException("EBML");
        long v = keep ? b : b & (0xFF >> len);
        boolean ones = !keep && v == (0xFF >> len);
        for (int i = 1; i < len; i++) {
            int x = f.readUnsignedByte();
            ones &= x == 0xFF;
            v = v << 8 | x;
        }
        return ones ? -1 : v;
    }

    /** Son d'un film que Chrome ne sait pas décoder (la vidéo passe, mais muette) : son nom, ou null. */
    public static String silentAudio(Path file) {
        String[][] known = {{"A_EAC3", "Dolby Digital Plus"}, {"A_AC3", "Dolby Digital"}, {"A_TRUEHD", "Dolby TrueHD"}, {"A_DTS", "DTS"},
                {"ec-3", "Dolby Digital Plus"}, {"ac-3", "Dolby Digital"}, {"dtsc", "DTS"}, {"dtsh", "DTS"}};
        String[] fine = {"A_AAC", "A_OPUS", "A_VORBIS", "A_FLAC", "A_MPEG", "mp4a", "Opus", "fLaC"};
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            long len = f.length();
            // Les pistes sont décrites au début (MKV) ou dans moov, au début ou à la fin (MP4)
            for (long at : new long[]{0, Math.max(0, len - (4 << 20))}) {
                byte[] b = new byte[(int) Math.min(4 << 20, len)];
                f.seek(at);
                f.readFully(b);
                String s = new String(b, java.nio.charset.StandardCharsets.ISO_8859_1);
                int moov = s.indexOf("moov"), from = file.toString().toLowerCase(Locale.ROOT).endsWith(".mkv") || moov < 0 ? 0 : moov;
                if (moov < 0 && at > 0) break;
                for (String ok : fine) if (s.indexOf(ok, from) >= 0) return null;
                for (String[] k : known) if (s.indexOf(k[0], from) >= 0) return k[1];
            }
        } catch (IOException | RuntimeException ignored) {}
        return null;
    }

    private MediaInfo() {}
}
