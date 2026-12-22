package com.minephone.client.web;

import com.minephone.MinePhone;
import org.lwjgl.system.MemoryUtil;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Images brutes des vidéos, envoyées par la page au jeu par des WebSockets locaux (plusieurs en parallèle), sans compression :
 * la capture JPEG de Chrome perd une image sur deux et abîme les couleurs. Chaque onglet a son jeton : aucune autre page ne peut s'y connecter.
 */
final class VideoFeed {
    /** En-tête : largeur, hauteur, format (0 = NV12, 1 = I420), pas Y, pas U, début U, début V, options (1 = HD, 2 = plage complète), heure de l'image (double, ms), place dans la page (4 fractions). */
    static final int HEADER = 56;
    private static final int MAX = 3840 * 2176 * 3 / 2 + 65536;

    /** Une image en mémoire native ; à rendre avec {@link #free} une fois envoyée à la carte graphique. */
    static final class Frame {
        final ByteBuffer data;
        int width, height, format, strideY, strideUv, offU, offV, flags;
        double time;
        float rx, ry, rw, rh;

        Frame(ByteBuffer data) {
            this.data = data;
        }
    }

    private static final Map<String, Consumer<Frame>> SINKS = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<ByteBuffer> POOL = new ConcurrentLinkedQueue<>();
    private static volatile int port;

    /** Port d'écoute (0 si impossible : la page garde la capture normale). */
    static synchronized int start() {
        if (port != 0) return port;
        try {
            ServerSocketChannel s = ServerSocketChannel.open();
            s.setOption(StandardSocketOptions.SO_RCVBUF, 4 << 20);
            s.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            port = ((InetSocketAddress) s.getLocalAddress()).getPort();
            Thread t = new Thread(() -> {
                while (true) {
                    try {
                        SocketChannel c = s.accept();
                        Thread r = new Thread(() -> serve(c), "MinePhone-Video");
                        r.setDaemon(true);
                        r.start();
                    } catch (IOException e) {
                        return;
                    }
                }
            }, "MinePhone-Video-Ecoute");
            t.setDaemon(true);
            t.start();
        } catch (IOException e) {
            MinePhone.LOGGER.warn("MinePhone : images brutes indisponibles", e);
        }
        return port;
    }

    static void listen(String token, Consumer<Frame> sink) {
        SINKS.put(token, sink);
    }

    static void forget(String token) {
        SINKS.remove(token);
        CASTS.remove(token);
        INBOX.remove(token);
    }

    /** Vidéo encodée d'une page, à envoyer aux autres joueurs ; et celle reçue d'eux, à donner à la page qui la décode. */
    private static final Map<String, Consumer<byte[]>> CASTS = new ConcurrentHashMap<>();
    private static final Map<String, java.util.concurrent.ArrayBlockingQueue<byte[]>> INBOX = new ConcurrentHashMap<>();
    /** En-tête d'un morceau encodé : clé (1) ou non, codec, heure (double, ms), place dans l'écran (4 fractions). */
    static final int CODED = 32;

    static void onCast(String token, Consumer<byte[]> sink) {
        CASTS.put(token, sink);
    }

    /** Faux : la page ne suit pas, il faut attendre la prochaine image complète. */
    static boolean give(String token, byte[] coded) {
        var q = INBOX.computeIfAbsent(token, k -> new java.util.concurrent.ArrayBlockingQueue<>(90));
        if (q.offer(coded)) return true;
        q.clear();
        return false;
    }

    /** Envoie à la page ce que {@link #give} a reçu, jusqu'à la fermeture de l'onglet. */
    private static void pour(SocketChannel c, String token) throws IOException, InterruptedException {
        var q = INBOX.computeIfAbsent(token, k -> new java.util.concurrent.ArrayBlockingQueue<>(90));
        while (INBOX.get(token) == q) {
            byte[] m = q.poll(1, java.util.concurrent.TimeUnit.SECONDS);
            if (m == null) continue;
            ByteBuffer b = ByteBuffer.allocate(10 + m.length).put((byte) 0x82); // Chrome refuse une longueur écrite sur plus d'octets que nécessaire
            if (m.length < 126) b.put((byte) m.length);
            else if (m.length < 65536) b.put((byte) 126).putShort((short) m.length);
            else b.put((byte) 127).putLong(m.length);
            b.put(m).flip();
            while (b.hasRemaining()) c.write(b);
        }
    }

    static void free(Frame f) {
        if (POOL.size() < 12) POOL.add(f.data);
        else MemoryUtil.memFree(f.data);
    }

    private static ByteBuffer buffer(int need) {
        for (ByteBuffer b; (b = POOL.poll()) != null; ) {
            if (b.capacity() >= need) return b;
            MemoryUtil.memFree(b);
        }
        return MemoryUtil.memAlloc(need);
    }

    private static void fill(SocketChannel c, ByteBuffer b) throws IOException {
        while (b.hasRemaining()) if (c.read(b) < 0) throw new EOFException();
    }

    private static void serve(SocketChannel c) {
        try (c) {
            c.setOption(StandardSocketOptions.TCP_NODELAY, true);
            // Poignée de main WebSocket
            ByteBuffer one = ByteBuffer.allocate(1);
            StringBuilder req = new StringBuilder();
            while (!req.toString().endsWith("\r\n\r\n")) {
                if (req.length() > 8192) return;
                one.clear();
                fill(c, one);
                req.append((char) one.get(0));
            }
            String h = req.toString(), path = h.substring(5, Math.max(5, h.indexOf(' ', 5))), token = path.replaceFirst("-[cr]$", "");
            var key = java.util.regex.Pattern.compile("(?i)Sec-WebSocket-Key: *(\\S+)").matcher(h);
            if (!key.find() || !SINKS.containsKey(token)) return;
            String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1")
                    .digest((key.group(1) + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
            c.write(ByteBuffer.wrap(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "
                    + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII)));
            if (path.endsWith("-r")) {
                pour(c, token);
                return;
            }
            boolean coded = path.endsWith("-c");
            ByteBuffer head = ByteBuffer.allocateDirect(14);
            ByteBuffer ack = ByteBuffer.wrap(new byte[]{(byte) 0x82, 1, 0});
            ByteBuffer data = null;
            while (true) {
                head.clear().limit(2);
                fill(c, head);
                int b0 = head.get(0) & 0xFF, l = head.get(1) & 0x7F, ext = l == 126 ? 2 : l == 127 ? 8 : 0;
                head.limit(2 + ext + 4);
                fill(c, head);
                long len = ext == 0 ? l : ext == 2 ? head.getShort(2) & 0xFFFF : head.getLong(2);
                int mask = head.order(ByteOrder.LITTLE_ENDIAN).getInt(2 + ext);
                head.order(ByteOrder.BIG_ENDIAN);
                int op = b0 & 15;
                if (op == 8 || len > MAX) return;
                if (data == null) data = buffer((int) Math.max(len, 1 << 20)).clear();
                int from = data.position();
                if (data.capacity() - from < len) { // message en plusieurs morceaux
                    ByteBuffer more = buffer(from + (int) len);
                    more.clear();
                    data.flip();
                    more.put(data);
                    MemoryUtil.memFree(data);
                    data = more;
                }
                data.limit(from + (int) len);
                fill(c, data);
                unmask(MemoryUtil.memAddress0(data) + from, (int) len, mask);
                if ((b0 & 128) == 0) continue;
                Consumer<Frame> sink = SINKS.get(token);
                if (sink == null) return;
                if (coded) {
                    byte[] m = new byte[data.position()];
                    data.flip().get(m);
                    data.clear();
                    Consumer<byte[]> to = CASTS.get(token);
                    if (to != null && m.length > CODED) to.accept(m);
                    continue;
                }
                if (data.position() > HEADER) {
                    sink.accept(frame(data));
                    data = null;
                } else data.clear();
                ack.rewind();
                c.write(ack); // la page attend ce signe avant d'envoyer l'image suivante sur ce canal
            }
        } catch (IOException | InterruptedException | java.security.NoSuchAlgorithmException ignored) {
            // onglet fermé
        }
    }

    private static void unmask(long at, int len, int mask) {
        long m = (mask & 0xFFFFFFFFL) << 32 | mask & 0xFFFFFFFFL;
        int i = 0;
        for (; i + 8 <= len; i += 8) MemoryUtil.memPutLong(at + i, MemoryUtil.memGetLong(at + i) ^ m);
        for (; i < len; i++) MemoryUtil.memPutByte(at + i, (byte) (MemoryUtil.memGetByte(at + i) ^ mask >> (i & 3) * 8));
    }

    private static Frame frame(ByteBuffer b) {
        b.flip().order(ByteOrder.LITTLE_ENDIAN);
        Frame f = new Frame(b);
        f.width = b.getInt(0);
        f.height = b.getInt(4);
        f.format = b.getInt(8);
        f.strideY = b.getInt(12);
        f.strideUv = b.getInt(16);
        f.offU = b.getInt(20);
        f.offV = b.getInt(24);
        f.flags = b.getInt(28);
        f.time = b.getDouble(32);
        f.rx = b.getFloat(40);
        f.ry = b.getFloat(44);
        f.rw = b.getFloat(48);
        f.rh = b.getFloat(52);
        return f;
    }

    /** Une image dont les tailles annoncées sortent du message n'est pas lue. */
    static boolean valid(Frame f) {
        int w = f.width, h = f.height, cw = (w + 1) / 2, ch = (h + 1) / 2;
        long end = f.data.limit() - HEADER;
        if (!(f.rw > 0.1f && f.rw < 8 && f.rh > 0.1f && f.rh < 8 && Math.abs(f.rx) < 8 && Math.abs(f.ry) < 8)) return false;
        if (w < 2 || h < 2 || w > 4096 || h > 2304 || f.format < 0 || f.format > 1 || f.strideY < w || f.strideUv < (f.format == 0 ? 2 * cw : cw) || f.offU < 0 || f.offV < 0) return false;
        return (long) f.strideY * h <= end && f.offU + (long) f.strideUv * (ch - 1) + (f.format == 0 ? 2L * cw : cw) <= end
                && (f.format == 0 || f.offV + (long) f.strideUv * (ch - 1) + cw <= end);
    }

    private VideoFeed() {}
}
