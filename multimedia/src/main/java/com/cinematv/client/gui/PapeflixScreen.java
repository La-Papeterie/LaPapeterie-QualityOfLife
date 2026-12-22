package com.cinematv.client.gui;

import com.cinematv.client.MediaCache;
import com.cinematv.media.MediaNames;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * « Papeflix » : faux Netflix qui liste les vidéos de la médiathèque du serveur
 * (dossier &lt;monde&gt;/cinematv_media/papeflix) : les films, et les séries rangées par dossier. Tous les joueurs voient le même catalogue.
 */
public class PapeflixScreen extends Screen {
    private static final int RED = 0xFFE50914;
    private final Screen parent;
    private final Consumer<String> onPick;
    private int scroll, ticks, lastCount = -1;
    /** Onglet Séries, et série ouverte ("" : liste des séries). */
    private boolean shows;
    private String open = "";

    public PapeflixScreen(Screen parent, Consumer<String> onPick) {
        super(Component.literal("Papeflix"));
        this.parent = parent;
        this.onPick = onPick;
    }

    private static List<MediaCache.Item> videos() {
        return MediaCache.get().list().stream()
                .filter(i -> MediaNames.video(i.name())).toList();
    }

    @Override
    protected void init() {
        if (lastCount < 0) MediaCache.get().refresh();
        // tuiles : {titre, vidéo à lancer} ou {série, null} pour ouvrir ses épisodes
        List<String[]> list = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (MediaCache.Item i : videos()) {
            String series = MediaNames.series(i.name()), season = MediaNames.season(i.name());
            if (series.isEmpty() == shows) continue;
            if (!shows) list.add(new String[]{MediaNames.title(i.name()), i.name()});
            else if (open.isEmpty()) {
                if (seen.add(series)) list.add(new String[]{series, null});
            } else if (open.equals(series)) list.add(new String[]{(season.isEmpty() ? "" : season + " · ") + MediaNames.title(i.name()), i.name()});
        }
        for (int t = 0; t < 2; t++) {
            boolean s = t == 1;
            var b = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal(s ? "Séries" : "Films"), x -> tab(s, ""))
                    .bounds(width - 172 + t * 78, 10, 74, 20).build());
            b.active = s != shows || !open.isEmpty();
        }
        lastCount = MediaCache.get().list().size();
        int tw = 110, th = 62, gap = 8;
        int cols = Math.max(1, (width - 40) / (tw + gap));
        int rows = Math.max(1, (height - 90) / (th + gap));
        int x0 = width / 2 - (cols * (tw + gap) - gap) / 2;
        scroll = Math.max(0, Math.min(scroll, (list.size() - 1) / cols - rows + 1));
        for (int i = scroll * cols; i < list.size() && i < (scroll + rows) * cols; i++) {
            String title = list.get(i)[0], file = list.get(i)[1];
            int k = i - scroll * cols;
            int hue = 0xFF000000 | (title.hashCode() & 0x3F3F3F) | 0x202020;
            addRenderableWidget(new AppTile(x0 + (k % cols) * (tw + gap), 50 + (k / cols) * (th + gap), tw, th, title, hue, () -> {
                if (file == null) tab(true, title);
                else onPick.accept("media:" + file);
            }));
        }
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("Actualiser"),
                b -> MediaCache.get().refresh()).bounds(width / 2 - 104, height - 28, 100, 20).build());
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("Retour"),
                b -> { if (open.isEmpty()) minecraft.setScreen(parent); else tab(true, ""); }).bounds(width / 2 + 4, height - 28, 100, 20).build());
    }

    private void tab(boolean series, String name) {
        shows = series;
        open = name;
        scroll = 0;
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (++ticks % 10 == 0 && MediaCache.get().list().size() != lastCount) rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) Math.signum(delta));
        rebuildWidgets();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0141414);
        g.pose().pushPose();
        g.pose().scale(2, 2, 1);
        g.drawString(font, "PAPEFLIX", 10, 6, RED);
        g.pose().popPose();
        g.drawString(font, open.isEmpty() ? "Films et séries du serveur" : open, 20, 34, 0xFFB3B3B3);
        if (videos().isEmpty())
            g.drawCenteredString(font, "Aucune vidéo : un admin dépose des .webm/.mp4 dans cinematv_media/papeflix (films ou series), dans le dossier du monde.",
                    width / 2, height / 2, 0xFF808080);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
