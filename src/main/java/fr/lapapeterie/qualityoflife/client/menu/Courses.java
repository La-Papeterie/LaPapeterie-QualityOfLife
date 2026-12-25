package fr.lapapeterie.qualityoflife.client.menu;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;

/** Liste de courses : ce que le joueur veut fabriquer, ce qu'il faut pour ça et ce qu'il a déjà, à droite de l'écran. Gardée par monde ou serveur, sur son ordinateur. */
final class Courses {
    private Courses() {}

    private static final int MAX = 13;
    private static final long RESTE = 6000;

    static final class Tache {
        final ItemStack objet;
        final String recette;
        int combien, ai;
        /** Heure où le compte y était ; la tâche s'efface peu après. */
        long finie;
        List<Besoin> besoins = List.of();

        Tache(ItemStack objet, int combien, String recette) {
            this.objet = objet;
            this.combien = combien;
            this.recette = recette;
        }
    }

    /** {@code vu} : l'objet à montrer, celui qu'on a déjà s'il y a le choix. */
    record Besoin(ItemStack vu, int faut, int ai) {}

    private record Ecrit(String objet, int combien, String recette) {}

    static final List<Tache> LISTE = new ArrayList<>();
    private static final Map<String, Recettes.Fiche> FICHES = new HashMap<>();
    private static final Path FICHIER = FabricLoader.getInstance().getConfigDir().resolve("lapapeterie_courses.json");
    private static String lieu;
    private static int tic;
    private static boolean casse;

    static void init() {
        ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> mc.execute(Courses::lis));
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
            LISTE.clear();
            FICHES.clear();
            lieu = null;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && !LISTE.isEmpty() && ++tic % 5 == 0) compte();
        });
        HudRenderCallback.EVENT.register((g, pt) -> hud(g));
    }

    // ------------------------------------------------------------------ liste

    static void ajoute(ItemStack s, int n, String recette) {
        for (Tache t : LISTE) if (ItemStack.isSameItemSameTags(t.objet, s) && t.recette.equals(recette)) {
            t.combien = Math.min(9999, t.combien + n);
            t.finie = 0;
            compte();
            ecris();
            return;
        }
        LISTE.add(new Tache(s.copyWithCount(1), n, recette));
        compte();
        ecris();
    }

    static void change(Tache t, int de) {
        t.combien = Math.min(9999, t.combien + de);
        t.finie = 0;
        if (t.combien <= 0) LISTE.remove(t);
        compte();
        ecris();
    }

    /** Partage ce que le joueur a entre les tâches, dans l'ordre de la liste. */
    static void compte() {
        var inv = Minecraft.getInstance().player.getInventory();
        List<ItemStack> ai = new ArrayList<>();
        for (List<ItemStack> l : List.of(inv.items, inv.offhand)) for (ItemStack s : l) if (!s.isEmpty()) ai.add(s.copy());
        var menu = Minecraft.getInstance().player.containerMenu;
        if (menu instanceof net.minecraft.world.inventory.RecipeBookMenu<?> r) for (int i = 1; i <= r.getGridWidth() * r.getGridHeight(); i++) if (menu.getSlot(i).hasItem()) ai.add(menu.getSlot(i).getItem().copy());
        boolean change = false;
        for (Tache t : LISTE) { // d'abord ce qui est déjà fabriqué : ce ne sont pas des ingrédients
            t.ai = prend(ai, new ItemStack[]{t.objet}, t.combien, true);
            if (t.ai >= t.combien && t.finie == 0) t.finie = System.currentTimeMillis();
        }
        for (var i = LISTE.iterator(); i.hasNext(); ) {
            Tache t = i.next();
            if (t.finie > 0) {
                t.besoins = List.of();
                if (System.currentTimeMillis() - t.finie > RESTE) {
                    i.remove();
                    change = true;
                }
                continue;
            }
            Recettes.Fiche f = t.recette.isEmpty() ? null : FICHES.computeIfAbsent(t.recette, k -> Recettes.par(k, t.objet));
            if (f == null) continue;
            int fois = (t.combien - t.ai + Math.max(1, f.resultat().getCount()) - 1) / Math.max(1, f.resultat().getCount());
            Map<List<net.minecraft.world.item.Item>, Integer> faut = new java.util.LinkedHashMap<>();
            Map<List<net.minecraft.world.item.Item>, ItemStack[]> choix = new HashMap<>();
            for (ItemStack[] c : f.cases()) if (c.length > 0) {
                var k = java.util.Arrays.stream(c).map(ItemStack::getItem).toList();
                faut.merge(k, c[0].getCount() * fois, Integer::sum);
                choix.putIfAbsent(k, c);
            }
            List<Besoin> b = new ArrayList<>();
            faut.forEach((k, n) -> {
                ItemStack[] c = choix.get(k);
                ItemStack vu = c[0];
                for (ItemStack a : ai) for (ItemStack x : c) if (a.is(x.getItem()) && !a.isEmpty() && vu == c[0]) vu = x;
                b.add(new Besoin(vu.copyWithCount(1), n, prend(ai, c, n, false)));
            });
            t.besoins = b;
        }
        if (change) ecris();
    }

    private static int prend(List<ItemStack> ai, ItemStack[] choix, int n, boolean exact) {
        int pris = 0;
        for (ItemStack a : ai) for (ItemStack c : choix) if (pris < n && (exact ? c.isDamageableItem() ? a.is(c.getItem()) : ItemStack.isSameItemSameTags(a, c) : a.is(c.getItem()) && !a.isEmpty())) {
            int k = Math.min(n - pris, a.getCount());
            a.shrink(k);
            pris += k;
            break;
        }
        return pris;
    }

    // ------------------------------------------------------------------ fichier

    private static String lieu() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer() != null ? "monde:" + mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
                : mc.getCurrentServer() != null ? "serveur:" + mc.getCurrentServer().ip : "autre";
    }

    private static Map<String, List<Ecrit>> tout() {
        try {
            Map<String, List<Ecrit>> m = Files.exists(FICHIER) ? new Gson().fromJson(Files.readString(FICHIER), new TypeToken<Map<String, List<Ecrit>>>() {}.getType()) : null;
            return m == null ? new HashMap<>() : m;
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Liste de courses illisible", e);
            return new HashMap<>();
        }
    }

    private static void lis() {
        LISTE.clear();
        FICHES.clear();
        lieu = lieu();
        for (Ecrit e : tout().getOrDefault(lieu, List.of())) try {
            ItemStack s = ItemStack.of(TagParser.parseTag(e.objet));
            if (!s.isEmpty()) LISTE.add(new Tache(s, e.combien, e.recette));
        } catch (CommandSyntaxException x) {
            LogUtils.getLogger().warn("Tâche illisible : {}", e.objet);
        }
    }

    private static void ecris() {
        if (lieu == null) return;
        Map<String, List<Ecrit>> m = tout();
        if (LISTE.isEmpty()) m.remove(lieu);
        else m.put(lieu, LISTE.stream().map(t -> new Ecrit(t.objet.save(new CompoundTag()).toString(), t.combien, t.recette)).toList());
        try {
            Files.writeString(FICHIER, new Gson().toJson(m));
        } catch (IOException e) {
            LogUtils.getLogger().warn("Liste de courses non enregistrée", e);
        }
    }

    // ------------------------------------------------------------------ dessin

    /** Un objet à dessiner par-dessus la toile. */
    interface Icone { void met(ItemStack s, float x, float y, float taille); }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (casse || LISTE.isEmpty() || mc.player == null || mc.options.hideGui || mc.options.renderDebug || mc.screen != null && !(mc.screen instanceof ChatScreen)) return;
        try {
            Toile t = Rendu.toile();
            t.debut(mc.getWindow().getWidth(), mc.getWindow().getHeight());
            List<Object[]> objets = new ArrayList<>();
            dessine(t, null, t.w - 316, t.h * .2f + com.minephone.quetes.client.ClientQuetes.place(t), 300, (s, x, y, k) -> objets.add(new Object[]{s, x, y, k}), null);
            Rendu.envoie(g, t);
            for (Object[] o : objets) objet(g, t, (ItemStack) o[0], (float) o[1], (float) o[2], (float) o[3]);
            g.flush();
        } catch (IOException | RuntimeException | LinkageError e) {
            casse = true;
            LogUtils.getLogger().error("Liste de courses", e);
        }
    }

    static void objet(GuiGraphics g, Toile t, ItemStack s, float x, float y, float taille) {
        float k = t.u / (float) Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(x * k, y * k, 0);
        g.pose().scale(taille * k / 16, taille * k / 16, 1);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    private static void bouton(Toile t, Ui ui, String id, String icone, float cx, float cy, Runnable clic) {
        float a = ui.anim(id, ui.zone(id, cx - 14, cy - 13, 28, 26, clic));
        t.disque(cx, cy, 12, Toile.voile(0xFFFFFFFF, .12f + .2f * a));
        t.icone(icone, cx, cy, 16, 2.4f, 0xFFFFFFFF);
    }

    // inventaire d'origine : la même carte, à la même place, mais elle se clique

    private static Ui souris;
    private static long image;
    private static float bas;

    static void surInventaire(net.minecraft.client.gui.screens.Screen e) {
        if (casse) return;
        souris = null;
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(e).register((x, g, mx, my, pt) -> {
            if (casse || LISTE.isEmpty()) {
                souris = null;
                return;
            }
            try {
                Toile t = Rendu.toile();
                if (souris == null) souris = new Ui(t);
                var f = Minecraft.getInstance().getWindow();
                long n = System.nanoTime();
                souris.debut(f.getWidth(), f.getHeight(), (float) (mx * f.getGuiScale()), (float) (my * f.getGuiScale()), Math.min(.05f, (n - image) / 1e9f));
                image = n;
                List<Object[]> objets = new ArrayList<>();
                bas = dessine(t, souris, t.w - 316, t.h * .2f, 300, (s, px, py, k) -> objets.add(new Object[]{s, px, py, k}), a -> EcranMagasin.surArticle(a.objet));
                g.pose().pushPose();
                g.pose().translate(0, 0, 300); // devant les cases
                Rendu.envoie(g, t);
                for (Object[] o : objets) objet(g, t, (ItemStack) o[0], (float) o[1], (float) o[2], (float) o[3]);
                g.flush();
                g.pose().popPose();
            } catch (IOException | RuntimeException | LinkageError x2) {
                casse = true;
                LogUtils.getLogger().error("Liste de courses", x2);
            }
        });
        // un clic sur la carte ne jette pas l'objet tenu
        net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(e).register((x, mx, my, b) -> {
            if (!dessus(mx, my)) return true;
            double k = Minecraft.getInstance().getWindow().getGuiScale();
            if (b == 0) souris.clic((float) (mx * k), (float) (my * k));
            return false;
        });
        net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseRelease(e).register((x, mx, my, b) -> !dessus(mx, my));
    }

    private static boolean dessus(double mx, double my) {
        if (casse || souris == null || LISTE.isEmpty()) return false;
        double k = Minecraft.getInstance().getWindow().getGuiScale() / souris.t.u, x = mx * k, y = my * k;
        return x >= souris.t.w - 316 && x < souris.t.w - 16 && y >= souris.t.h * .2f && y < bas;
    }

    /** La carte « À fabriquer ». {@code ui} : elle se clique ; {@code clic} : tâche choisie. Rend le bas de la carte. */
    static float dessine(Toile t, Ui ui, float x, float y, float w, Icone icone, Consumer<Tache> clic) {
        int lignes = 0, montrees = 0;
        for (Tache a : LISTE) {
            if (montrees > 0 && lignes + 1 + a.besoins.size() > MAX) break;
            lignes += 1 + a.besoins.size();
            montrees++;
        }
        float h = 46;
        for (int i = 0; i < montrees; i++) h += 42 + LISTE.get(i).besoins.size() * 27 + 8;
        if (montrees < LISTE.size()) h += 22;
        t.rond(x, y, w, h, 16, 0xC812161F);
        t.texte("À fabriquer", x + 16, y + 24, 18, 600, Ui.OR);
        float cy = y + 46;
        for (int i = 0; i < montrees; i++) {
            Tache a = LISTE.get(i);
            boolean fait = a.finie > 0;
            if (clic != null) {
                float s = ui.anim("course" + i, ui.zone("course" + i, x + 6, cy - 2, w - 12, 40 + a.besoins.size() * 27, () -> clic.accept(a)));
                t.rond(x + 6, cy - 2, w - 12, 42 + a.besoins.size() * 27, 10, Toile.voile(0xFFFFFFFF, .1f * s));
            }
            icone.met(a.objet, x + 14, cy, 32);
            String c = Math.min(a.ai, a.combien) + " / " + a.combien;
            float barre = w - 70, cote = fait ? 24 : t.largeur(c, 15, 600);
            if (ui != null) { // écran ouvert : quantité à changer, ou tâche à annuler
                barre -= t.largeur(c, 13, 600) + 10;
                cote = 88;
                int de = net.minecraft.client.gui.screens.Screen.hasShiftDown() ? 10 : 1;
                bouton(t, ui, "c-" + i, "moins", x + w - 86, cy + 9, () -> change(a, -Math.min(de, Math.max(1, a.combien - 1))));
                bouton(t, ui, "c+" + i, "plus", x + w - 56, cy + 9, () -> change(a, de));
                bouton(t, ui, "cx" + i, "croix", x + w - 24, cy + 9, () -> change(a, -a.combien));
                t.droite(c, x + w - 16, cy + 29, 13, 600, fait ? Ui.VERT : Ui.OR);
            } else if (fait) t.icone("coche", x + w - 26, cy + 11, 22, 2.6f, Ui.VERT);
            else t.droite(c, x + w - 16, cy + 11, 15, 600, Ui.OR);
            t.texte(t.coupe(a.objet.getHoverName().getString(), 16.5f, 600, w - 78 - cote), x + 54, cy + 9, 16.5f, 600, fait ? Ui.VERT : Ui.BLANC);
            t.rond(x + 54, cy + 26, barre, 5, 2.5f, 0x30FFFFFF);
            float k = fait ? 1 : Math.min(1, a.ai / (float) a.combien);
            if (k > 0) t.rond(x + 54, cy + 26, Math.max(5, barre * k), 5, 2.5f, fait ? Ui.VERT : Ui.OR);
            cy += 42;
            for (Besoin b : a.besoins) {
                boolean ok = b.ai >= b.faut;
                icone.met(b.vu, x + 26, cy, 22);
                String n = b.ai + " / " + b.faut;
                t.texte(t.coupe(b.vu.getHoverName().getString(), 14.5f, 400, w - 82 - t.largeur(n, 14.5f, 600)), x + 56, cy + 11, 14.5f, 400, ok ? Ui.GRIS : Ui.BLANC);
                t.droite(n, x + w - 16, cy + 11, 14.5f, 600, ok ? Ui.VERT : 0xFFFFFFFF);
                cy += 27;
            }
            cy += 8;
        }
        if (montrees < LISTE.size()) t.texte("et " + (LISTE.size() - montrees) + (LISTE.size() - montrees > 1 ? " autres…" : " autre…"), x + 16, cy + 6, 14, 400, Ui.GRIS);
        return y + h;
    }
}
