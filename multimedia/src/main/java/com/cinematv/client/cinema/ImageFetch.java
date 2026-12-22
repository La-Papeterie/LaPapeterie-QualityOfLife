package com.cinematv.client.cinema;

import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Télécharge une image du web, ou l'image principale d'une page (fiche de film). Sans classe de Minecraft : testé à part. */
final class ImageFetch {
    private static final int MAX_BYTES = 12_000_000, MAX_SIDE = 1536;
    private static final long MAX_PIXELS = 60_000_000;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    /** Image d'une page : balises prévues pour les aperçus de liens, dans les deux ordres d'attributs. */
    private static final Pattern META = Pattern.compile("<meta[^>]+(?:property|name)\\s*=\\s*[\"'](?:og:image(?::secure_url|:url)?|twitter:image(?::src)?)[\"'][^>]*>", Pattern.CASE_INSENSITIVE),
            CONTENT = Pattern.compile("content\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    private ImageFetch() {}

    /** Message clair pour le joueur. */
    static final class Refused extends IOException {
        Refused(String why) {
            super(why);
        }
    }

    static BufferedImage load(String url) throws IOException, InterruptedException {
        Response r = get(URI.create(url.replace(" ", "%20")));
        String image = r.type.contains("html") ? preview(new String(r.data, StandardCharsets.UTF_8)) : null;
        if (r.type.contains("html")) {
            if (image == null) throw new Refused("Cette page n'a pas d'image d'aperçu");
            r = get(r.uri.resolve(image.replace(" ", "%20")));
        }
        return fit(decode(r.data));
    }

    static String preview(String html) {
        Matcher m = META.matcher(html);
        while (m.find()) {
            Matcher c = CONTENT.matcher(m.group());
            if (c.find()) return c.group(1).replace("&amp;", "&").replace("&#x2F;", "/").replace("&#47;", "/");
        }
        return null;
    }

    private record Response(URI uri, String type, byte[] data) {}

    private static Response get(URI u) throws IOException, InterruptedException {
        for (int hop = 0; hop < 6; hop++) {
            check(u);
            HttpRequest q = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(20)).header("User-Agent", "Mozilla/5.0")
                    .header("Accept", "image/jpeg,image/png,text/html;q=0.8,image/webp;q=0.5,*/*;q=0.3").build();
            HttpResponse<InputStream> r = HTTP.send(q, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = r.body()) {
                int s = r.statusCode();
                if (s >= 300 && s < 400) {
                    String to = r.headers().firstValue("Location").orElse("");
                    if (to.isEmpty()) break;
                    u = u.resolve(to.replace(" ", "%20"));
                    continue;
                }
                if (s == 401 || s == 403 || s == 202) throw new Refused("Ce site refuse de donner l'image");
                if (s != 200) throw new Refused(s == 404 ? "Image introuvable" : "Le site répond : erreur " + s);
                String type = r.headers().firstValue("Content-Type").orElse("").toLowerCase(java.util.Locale.ROOT);
                byte[] data = in.readNBytes(type.contains("html") ? 1_000_000 : MAX_BYTES + 1);
                if (data.length > MAX_BYTES) throw new Refused("Image trop lourde (12 Mo au plus)");
                return new Response(u, type, data);
            }
        }
        throw new Refused("Trop de redirections");
    }

    /** L'adresse vient d'un autre joueur : jamais vers le PC ou le réseau local de celui qui regarde. */
    static void check(URI u) throws IOException {
        String s = u.getScheme();
        if (u.getHost() == null || !"http".equalsIgnoreCase(s) && !"https".equalsIgnoreCase(s)) throw new Refused("Adresse non valable");
        InetAddress[] all;
        try {
            all = InetAddress.getAllByName(u.getHost());
        } catch (java.net.UnknownHostException e) {
            throw new Refused("Site introuvable");
        }
        for (InetAddress a : all) {
            byte[] b = a.getAddress();
            boolean unique = b.length == 16 && (b[0] & 0xFE) == 0xFC, shared = b.length == 4 && (b[0] & 255) == 100 && (b[1] & 0xC0) == 64;
            if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress() || unique || shared)
                throw new Refused("Adresse d'un réseau privé refusée");
        }
    }

    static BufferedImage decode(byte[] d) throws IOException {
        boolean webp = d.length > 16 && d[0] == 'R' && d[1] == 'I' && d[8] == 'W' && d[9] == 'E';
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(d))) {
            var it = ImageIO.getImageReaders(in);
            if (!webp && !it.hasNext()) throw new Refused("Ce lien n'est pas une image (JPG, PNG, WebP ou GIF)");
            // Java ne connaît pas le WebP, et ne voit pas les lecteurs ajoutés par un mod : on prend le nôtre directement
            ImageReader rd = webp ? new WebPImageReaderSpi().createReaderInstance(null) : it.next();
            try {
                rd.setInput(in, true, true);
                int w = rd.getWidth(0), h = rd.getHeight(0);
                if ((long) w * h > MAX_PIXELS) throw new Refused("Image trop grande");
                ImageReadParam p = rd.getDefaultReadParam();
                int k = Math.max(1, Math.max(w, h) / (2 * MAX_SIDE));
                p.setSourceSubsampling(k, k, 0, 0);
                return rd.read(0, p);
            } finally {
                rd.dispose();
            }
        } catch (Refused e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new Refused("Image illisible");
        }
    }

    /** Ramène l'image à {@link #MAX_SIDE}, par moitiés pour rester nette. */
    static BufferedImage fit(BufferedImage s) {
        while (true) {
            int m = Math.max(s.getWidth(), s.getHeight());
            if (m <= MAX_SIDE && s.getType() == BufferedImage.TYPE_INT_ARGB) return s;
            float k = m <= MAX_SIDE ? 1 : Math.max(0.5f, MAX_SIDE / (float) m);
            int w = Math.max(1, Math.round(s.getWidth() * k)), h = Math.max(1, Math.round(s.getHeight() * k));
            BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = o.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(s, 0, 0, w, h, null);
            g.dispose();
            s = o;
        }
    }
}
