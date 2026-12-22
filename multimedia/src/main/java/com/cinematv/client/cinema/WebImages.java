package com.cinematv.client.cinema;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Images du web affichées dans le monde : téléchargées en arrière-plan, partagées, et libérées quand plus personne ne les regarde. */
public final class WebImages {
    private static final long KEEP = 120_000, RETRY = 60_000;
    static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Multimedia-Affiches");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** {@code error} : null tant que tout va bien. {@code texture()} : null pendant le chargement. */
    public static final class Entry {
        private volatile NativeImage[] ready;
        private volatile String error;
        private ImageTexture tex;
        private long used, at = System.currentTimeMillis();
        private boolean dropped;

        public String error() {
            return error;
        }

        public ResourceLocation texture() {
            return tex == null ? null : tex.id;
        }

        public int width() {
            return tex == null ? 0 : tex.w;
        }

        public int height() {
            return tex == null ? 0 : tex.h;
        }
    }

    private static final Map<String, Entry> ALL = new HashMap<>();
    private static int ticks;

    private WebImages() {}

    /** À appeler à chaque image, sur le fil de rendu. */
    public static Entry get(String url) {
        long now = System.currentTimeMillis();
        Entry e = ALL.get(url);
        if (e == null || e.error != null && now - e.at > RETRY) {
            ALL.put(url, e = new Entry());
            load(url, e);
        }
        e.used = now;
        NativeImage[] l = e.ready;
        if (l != null) {
            e.ready = null;
            e.tex = new ImageTexture(l);
        }
        return e;
    }

    private static void load(String url, Entry e) {
        WORK.execute(() -> {
            try {
                NativeImage[] l = ImageTexture.levels(ImageFetch.load(url));
                synchronized (e) {
                    if (e.dropped) for (NativeImage i : l) i.close();
                    else e.ready = l;
                }
            } catch (ImageFetch.Refused x) {
                e.error = x.getMessage();
            } catch (Throwable x) {
                e.error = "Le site ne répond pas";
            }
        });
    }

    public static void tick() {
        if (++ticks % 100 != 0) return;
        long now = System.currentTimeMillis();
        for (Iterator<Entry> it = ALL.values().iterator(); it.hasNext(); ) {
            Entry e = it.next();
            if (now - e.used < KEEP) continue;
            drop(e);
            it.remove();
        }
    }

    public static void clear() {
        ALL.values().forEach(WebImages::drop);
        ALL.clear();
    }

    private static void drop(Entry e) {
        synchronized (e) {
            e.dropped = true;
            if (e.ready != null) for (NativeImage i : e.ready) i.close();
            e.ready = null;
        }
        if (e.tex != null) e.tex.close();
        e.tex = null;
    }
}
