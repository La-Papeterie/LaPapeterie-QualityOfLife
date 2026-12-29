package com.minephone.client.pc;

import com.minephone.client.ClientEco;
import com.minephone.client.gui.SoftwareUpdate;
import com.minephone.network.Net;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** Écran de l'ordinateur : bureau, fenêtres et barre des tâches. Tout est dessiné par des {@link Planche}. */
public class ComputerScreen extends Screen {
    public final BlockPos pos;
    public CompoundTag set;
    public final boolean laptop, tower;
    public boolean online;
    public String ssid = "";
    /** Taille de l'écran en unités de la toile, et points de l'interface par unité. */
    float large = 1920, haut = 1080, point = 1;

    private final List<PlancheWin> wins = new ArrayList<>();
    private final Bureau bureau = new Bureau(this);
    private final Barre barre = new Barre(this);
    private final Cadre cadre = new Cadre(this);
    private final Vitre vBureau = new Vitre(bureau), vBarre = new Vitre(barre), vCadre = new Vitre(cadre), vDebut;
    private final long allume = System.currentTimeMillis();
    /** Fenêtre tenue par sa barre de titre, ou par son coin. */
    private PlancheWin tenue;
    private boolean coin;
    private float dx, dy;
    private long dernierClic;
    /** Vitre où le bouton de la souris a été enfoncé. */
    private Vitre prise;
    private SoftwareUpdate update = SoftwareUpdate.pending("pc", "Windows La Papeterie", 0xFF3D8BFF);

    /** Ordinateurs laissés allumés par ce joueur : on les retrouve comme on les a quittés, jusqu'à « Éteindre » ou la déconnexion. */
    private static final java.util.Map<String, ComputerScreen> ALLUMES = new java.util.LinkedHashMap<>();
    private static final int MAX_ALLUMES = 8;
    private String place = "";
    private boolean eteint;

    /** L'ordinateur posé ici : sa session en cours, ou un démarrage. */
    public static ComputerScreen allume(BlockPos pos, CompoundTag set, boolean laptop, boolean tower) {
        var w = Minecraft.getInstance().level;
        String place = (w == null ? "" : w.dimension().location()) + " " + pos.asLong();
        ComputerScreen pc = ALLUMES.remove(place);
        boolean meme = pc != null && pc.set.hasUUID("owner") == set.hasUUID("owner") && (!set.hasUUID("owner") || pc.set.getUUID("owner").equals(set.getUUID("owner")));
        if (!meme) pc = new ComputerScreen(pos, set, laptop, tower);
        else {
            PlancheWin notes = pc.trouve("notepad");
            if (notes != null && !pc.set.getString("notes").equals(set.getString("notes"))) pc.wins.remove(notes); // quelqu'un d'autre a écrit entre-temps
            pc.set = set;
            com.minephone.client.ClientWifi.pcPhotos = set.getLongArray("photos");
            pc.prise = null;
            pc.tenue = null;
            ClientEco.request();
        }
        pc.place = place;
        ALLUMES.put(place, pc);
        while (ALLUMES.size() > MAX_ALLUMES) ALLUMES.remove(ALLUMES.keySet().iterator().next());
        return pc;
    }

    public static void oublie() { ALLUMES.clear(); }

    void eteins() {
        eteint = true;
        onClose();
    }

    public ComputerScreen(BlockPos pos, CompoundTag set, boolean laptop, boolean tower) {
        super(Component.literal("Ordinateur"));
        this.pos = pos;
        this.set = set;
        this.laptop = laptop;
        this.tower = tower;
        vDebut = new Vitre(new Planche() {
            @Override
            protected void dessine() {
                t.rect(X, Y, W, H, 0xFF000000);
                for (int i = 0; i < 4; i++) t.rond(W / 2 - 46 + i % 2 * 48, H / 2 - 110 + i / 2 * 48, 44, 44, 5, 0xFF6CC0FF, 0xFF1F7FE8);
                for (int i = 0; i < 6; i++) {
                    double a = ui.temps * 5 - i * .42;
                    t.disque(W / 2 + (float) Math.cos(a) * 26, H / 2 + 80 + (float) Math.sin(a) * 26, 4.2f - i * .35f, Toile.voile(0xFFFFFFFF, 1 - i * .13f));
                }
            }
        });
        ClientEco.request();
    }

    // ---------------------------------------------------------------- réglages

    public boolean dark() { return !set.getBoolean("light"); }

    public int setting(String k, int def) { return set.contains(k) ? set.getInt(k) : def; }

    public void save() {
        CompoundTag t = new CompoundTag();
        t.putString("a", "pc_save");
        t.putLong("pos", pos.asLong());
        t.put("set", set.copy());
        Net.toServer(t);
    }

    /** Ajoute un site au bureau. */
    public void addShortcut(String url, String name, String icon) {
        bureau.ajoute(url, name, icon);
        ClientEco.lastMsg = "Raccourci ajouté au bureau";
        ClientEco.lastMsgAt = System.currentTimeMillis();
    }

    /** Installe ou retire une application, avec son raccourci. */
    public void installe(String id, boolean oui) {
        PcApps.installe(set, id, oui);
        if (oui) bureau.ajoute("app:" + id, PcApps.de(id).nom(), "");
        else bureau.retire("app:" + id);
        save();
    }

    // ---------------------------------------------------------------- fenêtres

    List<PlancheWin> fenetres() { return wins; }

    PlancheWin devant() {
        for (int i = wins.size() - 1; i >= 0; i--) if (!wins.get(i).minimized) return wins.get(i);
        return null;
    }

    PlancheWin trouve(String icone) {
        for (int i = wins.size() - 1; i >= 0; i--) if (wins.get(i).icon.equals(icone)) return wins.get(i);
        return null;
    }

    void montre(PlancheWin w) {
        w.minimized = false;
        PlancheWin avant = devant();
        if (avant != null && avant != w) avant.planche.foyer = null;
        wins.remove(w);
        wins.add(w);
    }

    /** Ouvre une fenêtre, ou repasse devant celle du même logiciel (le navigateur peut en avoir plusieurs). */
    public void open(PlancheWin w) {
        PlancheWin deja = w instanceof NavigateurWin ? null : trouve(w.icon);
        if (deja != null) {
            montre(deja);
            return;
        }
        w.attache(this);
        float libre = haut - Barre.HAUTEUR;
        w.w = Math.min(large - 40, Math.max(720, large * (w.part == 0 ? .8f : w.part)));
        w.h = Math.min(libre - 24, Math.max(460, libre * (w.partH == 0 ? .84f : w.partH)));
        w.x = Math.max(8, (large - w.w) / 2 + wins.size() % 6 * 34 - 40);
        w.y = Math.max(8, (libre - w.h) / 2 + wins.size() % 6 * 26 - 30);
        wins.add(w);
        montre(w);
    }

    public void openApp(String id) {
        switch (id) {
            case "browser" -> open(new NavigateurWin(""));
            case "bank" -> open(new NavigateurWin("creditcraft.fr"));
            case "chrome" -> open(new ChromeWin(this));
            case "settings" -> open(new PlancheWin("Paramètres", "settings", new Reglages(this), .64f, .8f));
            case "network" -> {
                openApp("settings");
                if (trouve("settings").planche instanceof Reglages r) r.page("network");
            }
            case "notepad" -> open(new PlancheWin("Bloc-notes", "notepad", new BlocNotes(this), .5f, .72f));
            case "photos" -> open(new PlancheWin("Photos", "photos", new Photos(this), .66f, .8f));
            case "gps" -> open(new GpsAdminWin());
            case "quetes" -> {
                open(new GpsAdminWin());
                if (trouve("gps") instanceof GpsAdminWin s) s.quetes(); // la fenêtre déjà ouverte est repassée devant
            }
            case "lumi" -> open(new PlancheWin("Lumi Studio", "lumi", new LumiStudio()));
            case "store" -> open(new StoreWin(this));
            case "tableau" -> open(new TableauWin());
            case "reseau" -> open(new com.electricity.client.ReseauWin());
            case "eau" -> open(new com.electricity.client.EauWin());
            default -> {}
        }
    }

    public void close(PlancheWin w) {
        w.closed();
        wins.remove(w);
    }

    public static void click() { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, .15f)); }

    // ---------------------------------------------------------------- dessin

    private float wx(PlancheWin w) { return w.maximized ? 0 : w.x; }
    private float wy(PlancheWin w) { return w.maximized ? 0 : w.y; }
    private float ww(PlancheWin w) { return w.maximized ? large : w.w; }
    private float wh(PlancheWin w) { return w.maximized ? haut - Barre.HAUTEUR : w.h; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (update != null && update.done()) update = null;
        try {
            var win = minecraft.getWindow();
            Toile t = Rendu.toile();
            t.debut(win.getWidth(), win.getHeight());
            large = t.w;
            haut = t.h;
            point = (float) (t.u / win.getGuiScale());
        } catch (java.io.IOException e) {
            return;
        }
        var win = minecraft.getWindow();
        double x = minecraft.mouseHandler.xpos() * width / win.getScreenWidth(), y = minecraft.mouseHandler.ypos() * height / win.getScreenHeight();
        Planche.theme(dark(), setting("accent", Planche.BLEU_DEPART));
        if (System.currentTimeMillis() - allume < 1600) {
            vDebut.rend(g, 0, 0, width, height, -1, -1);
            return;
        }
        Object cible = prise != null ? prise : sous(x / point, y / point);
        rend(g, vBureau, 0, 0, width, height, cible, x, y);
        for (PlancheWin w : List.copyOf(wins)) {
            if (w.minimized) continue;
            fond(g);
            cadre.f = w;
            cadre.devant = w == devant();
            boolean ici = cible == w || cible == w.vitre;
            vCadre.rend(g, 0, 0, width, height, ici ? x : -1, ici ? y : -1);
            float b = PlancheWin.BARRE;
            w.vitre.rend(g, wx(w) * point, (wy(w) + b) * point, ww(w) * point, (wh(w) - b) * point, ici ? x : -1, ici ? y : -1);
        }
        fond(g);
        rend(g, vBarre, 0, 0, width, height, cible, x, y);
        if (update != null) {
            fond(g);
            update.render(g, width, height, mx, my);
        }
    }

    private void rend(GuiGraphics g, Vitre v, float x, float y, float w, float h, Object cible, double mx, double my) { v.rend(g, x, y, w, h, cible == v ? mx : -1, cible == v ? my : -1); }

    /** Vide la profondeur : ce qui suit se dessine toujours au-dessus de ce qui précède. */
    private static void fond(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    // ---------------------------------------------------------------- souris

    /** Ce qui est sous la souris (unités) : la barre, une fenêtre ou le bureau. */
    private Object sous(double x, double y) {
        if (barre.sous((float) x, (float) y)) return vBarre;
        for (int i = wins.size() - 1; i >= 0; i--) {
            PlancheWin w = wins.get(i);
            if (!w.minimized && x >= wx(w) && y >= wy(w) && x < wx(w) + ww(w) + (w.maximized ? 0 : 8) && y < wy(w) + wh(w) + (w.maximized ? 0 : 8)) return w;
        }
        return vBureau;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (update != null) {
            update.click(mx, my, width, height);
            return true;
        }
        double x = mx / point, y = my / point;
        Object o = sous(x, y);
        if (o != vBarre) {
            barre.menu = false;
            barre.foyer = null;
        }
        if (!(o instanceof PlancheWin w)) {
            prise = (Vitre) o;
            prise.clic(mx, my, b);
            return true;
        }
        montre(w);
        if (!w.maximized && x > w.x + w.w - 12 && y > w.y + w.h - 12) {
            tenue = w;
            coin = true;
            dx = (float) (w.w - x);
            dy = (float) (w.h - y);
            return true;
        }
        if (y >= wy(w) + PlancheWin.BARRE) {
            prise = w.vitre;
            w.vitre.clic(mx, my, b);
            return true;
        }
        w.planche.foyer = null;
        if (x > wx(w) + ww(w) - 144) {
            cadre.f = w;
            vCadre.clic(mx, my, b);
            return true;
        }
        long n = System.currentTimeMillis();
        if (n - dernierClic < 350) w.maximized = !w.maximized;
        else if (!w.maximized) {
            tenue = w;
            coin = false;
            dx = (float) (w.x - x);
            dy = (float) (w.y - y);
        }
        dernierClic = n;
        return true;
    }

    private void glisse(double mx, double my) {
        if (tenue == null) {
            if (prise != null) prise.bouge(mx, my);
            else if (sous(mx / point, my / point) instanceof PlancheWin w) w.vitre.bouge(mx, my);
            return;
        }
        float x = (float) (mx / point) + dx, y = (float) (my / point) + dy;
        if (coin) {
            tenue.w = Math.max(640, Math.min(large - tenue.x, x));
            tenue.h = Math.max(380, Math.min(haut - Barre.HAUTEUR - tenue.y, y));
        } else {
            tenue.x = Math.max(120 - tenue.w, Math.min(large - 120, x));
            tenue.y = Math.max(0, Math.min(haut - Barre.HAUTEUR - PlancheWin.BARRE, y));
        }
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        glisse(mx, my);
        return true;
    }

    @Override public void mouseMoved(double mx, double my) { glisse(mx, my); }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        tenue = null;
        if (prise != null) prise.lache(mx, my, b);
        prise = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (update != null) update.scroll(d);
        else {
            Object o = sous(mx / point, my / point);
            (o instanceof PlancheWin w ? w.vitre : (Vitre) o).molette(mx, my, d);
        }
        return true;
    }

    // ---------------------------------------------------------------- clavier

    /** Planche qui reçoit le clavier. */
    private Planche clavier() { return barre.menu || devant() == null ? barre : devant().planche; }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        Planche p = clavier();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (barre.menu) barre.bascule();
            else if (p.foyer != null) p.foyer = null;
            else onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_LEFT_SUPER || key == GLFW.GLFW_KEY_RIGHT_SUPER) {
            barre.bascule();
            return true;
        }
        return p.foyer != null ? p.foyer.key(key) : p.frappe(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        Planche p = clavier();
        return p.foyer == null && p.remonte(key, scan, mods) || super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        Planche p = clavier();
        return p.foyer != null ? p.foyer.chr(c) : p.ecrit(c);
    }

    @Override public void tick() { for (PlancheWin w : List.copyOf(wins)) w.tick(); }

    @Override
    public void removed() {
        super.removed();
        ClientEco.send("pc_close", new CompoundTag());
        for (PlancheWin w : List.copyOf(wins)) w.closed(); // plus de son une fois l'écran quitté ; les fenêtres restent pour le retour
        if (eteint) ALLUMES.remove(place, this);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g) {}
}
