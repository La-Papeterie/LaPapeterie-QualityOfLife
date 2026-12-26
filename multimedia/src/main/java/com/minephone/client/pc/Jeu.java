package com.minephone.client.pc;

import com.minephone.client.Faces;
import com.minephone.client.Hd;
import com.minephone.client.PhotoCache;
import com.minephone.client.VideoCache;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Tout ce que les logiciels et les sites demandent au jeu. tools/apercu_pc en a une version sans le jeu. */
public final class Jeu {
    /** Image et taille en pixels. */
    public record Image(Object tex, int w, int h) {}

    /** Dessin du jeu en cours : posé par {@link Vitre}. */
    static GuiGraphics g;
    private static final Set<ResourceLocation> LISSES = new HashSet<>();

    private Jeu() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    // ---------------------------------------------------------------- joueur et heure

    public static UUID moi() { return mc().player == null ? new UUID(0, 0) : mc().player.getUUID(); }
    public static String pseudo() { return mc().getUser().getName(); }
    public static String heure() { return mc().level == null ? "--:--" : fr.lapapeterie.temps.Horloge.text(mc().level); }
    public static String jour() { return mc().level == null ? "" : fr.lapapeterie.temps.WorldCalendar.today(mc().level).numeric(); }
    public static String jourEntier() { return mc().level == null ? "" : fr.lapapeterie.temps.WorldCalendar.today(mc().level).full(); }
    public static String heure(long ts) { return com.minephone.client.gui.Ui.time(ts); }
    public static String date(long ts) { return com.minephone.client.gui.Ui.dateNum(ts); }
    public static String dateHeure(long ts) { return com.minephone.client.gui.Ui.dateTime(ts); }
    public static void copie(String s) { mc().keyboardHandler.setClipboard(s); }

    // ---------------------------------------------------------------- images

    public static Image fond(int i) {
        ResourceLocation r = Hd.wall("pc" + Math.max(0, Math.min(4, i)));
        if (LISSES.add(r)) mc().getTextureManager().getTexture(r).setFilter(true, false);
        return new Image(r, 1920, 1080);
    }

    /** Photo ou image d'une vidéo, ou null tant qu'elle n'est pas arrivée. */
    public static Image photo(long pid) {
        if (pid <= 0) return null;
        PhotoCache.Photo p = VideoCache.isVideo(pid) ? VideoCache.frame(pid) : PhotoCache.get(pid);
        return p == null ? null : new Image(p.tex(), p.w(), p.h());
    }

    public static void joue(long pid) { if (VideoCache.isVideo(pid)) VideoCache.play(pid); }

    /** Visage d'un joueur : son personnage, sinon son skin. */
    public static void visage(Toile t, UUID id, float x, float y, float s) {
        ResourceLocation perso = Faces.head(id);
        if (perso != null) {
            float d = s * .72f * Faces.SCALE;
            t.entre(x, y, s, s);
            t.image(perso, false, x + s / 2 - d / 2, y + s * .56f - d / 2, d, d, 0, 1, 1, 0, 0xFFFFFFFF);
            t.sort();
            return;
        }
        ResourceLocation skin = Faces.vanilla(id);
        t.image(skin, false, x, y, s, s, .125f, .125f, .25f, .25f, 0xFFFFFFFF);
        t.image(skin, false, x, y, s, s, .625f, .125f, .75f, .25f, 0xFFFFFFFF);
    }

    // ---------------------------------------------------------------- dessins du jeu, posés après tout le reste

    private interface Trace { void a(GuiGraphics g, float x, float y, float s); }

    private static void apres(Toile t, float x, float y, float s, Trace d) {
        int[] c = t.cadre().clone();
        float px = Math.round(x * t.u), py = Math.round(y * t.u), ps = s * t.u;
        if (px + ps < c[0] || py + ps < c[1] || px > c[2] || py > c[3] || c[2] <= c[0] || c[3] <= c[1]) return;
        t.apres.add(() -> {
            float k = (float) (1 / mc().getWindow().getGuiScale());
            var m = g.pose().last().pose();
            float ox = m.m30(), oy = m.m31();
            g.enableScissor(Math.round(ox + c[0] * k), Math.round(oy + c[1] * k), Math.round(ox + c[2] * k), Math.round(oy + c[3] * k));
            d.a(g, px * k, py * k, ps * k);
            g.flush();
            g.disableScissor();
        });
    }

    /** Icône d'une application du téléphone. */
    public static void appli(Toile t, String id, float x, float y, float s) {
        apres(t, x, y, s, (g, gx, gy, gs) -> {
            g.pose().pushPose();
            g.pose().translate(gx, gy, 0);
            g.pose().scale(gs / 32, gs / 32, 1);
            com.minephone.client.gui.Apps.drawIcon(g, id, 0, 0, 32);
            g.pose().popPose();
        });
    }

    /** Objet du jeu. */
    public static void objet(Toile t, String id, float x, float y, float s) {
        ResourceLocation r = ResourceLocation.tryParse(id);
        if (r == null) return;
        ItemStack i = new ItemStack(BuiltInRegistries.ITEM.get(r));
        apres(t, x, y, s, (g, gx, gy, gs) -> {
            g.pose().pushPose();
            g.pose().translate(gx, gy, 0);
            g.pose().scale(gs / 16, gs / 16, 1);
            g.renderItem(i, 0, 0);
            g.pose().popPose();
        });
    }

    // ---------------------------------------------------------------- commandes (Lumi Studio)

    public static List<String> commandes() {
        List<String> l = new ArrayList<>();
        var c = mc().getConnection();
        if (c != null) for (var n : c.getCommands().getRoot().getChildren()) l.add(n.getName());
        l.sort(String::compareTo);
        return l;
    }

    public static List<String> usages(String commande) {
        var c = mc().getConnection();
        var n = c == null ? null : c.getCommands().getRoot().getChild(commande);
        return n == null ? List.of() : List.copyOf(c.getCommands().getSmartUsage(n, null).values());
    }
}
