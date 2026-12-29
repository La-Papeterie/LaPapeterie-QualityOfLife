package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.client.gui.Apps;
import com.minephone.client.gui.FitGraphics;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.client.gui.apps.GpsApp;
import com.minephone.client.gui.apps.MessagesApp;
import com.minephone.client.gui.apps.PhoneApp;
import com.minephone.network.Net;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CarPlay : l'écran de la voiture où est le joueur. Dessiné une seule fois, hors écran, puis posé sur le tableau de bord
 * (module Véhicules) et dans le panneau de {@link CarPlayScreen}. Il ne connaît la voiture que par {@link Voiture}.
 */
public final class CarPlay {
    /** La voiture où est assis le joueur, décrite par le module Véhicules. */
    public interface Voiture {
        /** Identifiant Bluetooth, comme dans la liste des appareils. */
        String id();
        String nom();
        double kmh();
        /** Carburant ou charge, de 0 à 1 ; négatif : inconnu. */
        double plein();
        /** Largeur sur hauteur de l'écran. */
        float forme();
        /** Ordinateur de bord, en lignes « libellé, valeur, unité » ; vide s'il n'y en a pas. */
        List<List<String>> trajet();
        /** Ce joueur est au volant. */
        boolean conduit();
        /** Remet le trajet à zéro (le serveur vérifie que c'est le conducteur). */
        void trajetZero();
    }

    public static final ResourceLocation TEX = new ResourceLocation(MinePhone.MODID, "dynamic/carplay");
    /** Hauteur du dessin, et pixels par unité. */
    public static final int H = 150, S = 4;
    private static final int BARRE = 25, ENVOI_MS = 1000, IMAGE_MS = 5000;

    private record Zone(int x, int y, int w, int h, Runnable r) {}
    private record Image(ResourceLocation tex, DynamicTexture dyn, long at) {}

    private static Voiture voiture;
    private static TextureTarget cible;
    private static int w = 240;
    private static long dessine, vu, envoye;
    private static final List<Zone> ZONES = new ArrayList<>();
    private static final Map<String, Image> AUTRES = new HashMap<>();

    private static String page = "accueil", conv = "", onglet = "recents", numero = "";
    private static final List<String> RECENTS = new ArrayList<>(List.of("gps", "radio", "phone"));
    private static int defile, defileMax;
    private static float zoom = 1.6f;
    private static final TextField LIEU = new TextField("Rechercher un lieu"), TITRE = new TextField("Titre, artiste…"), TEXTE = new TextField("Message");
    private static TextField saisie;
    private static boolean curseur;
    private static long volumeVu;
    private static int[] rail;
    private static String attente = "";
    private static long attenteAt;

    static {
        LIEU.maxLen = TITRE.maxLen = 40;
        TITRE.onEnter = v -> joue(v.trim());
        TEXTE.onEnter = v -> repond(v.trim());
    }

    private CarPlay() {}

    // ------------------------------------------------------------ état

    /** Voiture où est le joueur, ou null. Une voiture déjà jumelée se reconnecte toute seule. */
    public static void monte(Voiture v) {
        if (v != null && (voiture == null || !voiture.id().equals(v.id()))) {
            page = "accueil";
            defile = 0;
            if (jumelee(v.id()) && !relie(v)) connecte(v);
        }
        if (v == null) ferme();
        voiture = v;
    }

    public static Voiture voiture() {
        return voiture;
    }

    public static boolean relie() {
        return voiture != null && relie(voiture);
    }

    private static boolean relie(Voiture v) {
        return ClientBt.connected != null && ClientBt.connectedId.equals(v.id());
    }

    /** Le joueur écrit : ses touches ne doivent pas conduire. */
    public static boolean ecrit() {
        return saisie != null;
    }

    static void ferme() {
        saisie = null;
    }

    private static boolean telephone() {
        var p = Minecraft.getInstance().player;
        if (p == null) return false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).getItem() instanceof com.minephone.item.PhoneItem) return true;
        return false;
    }

    private static boolean jumelee(String id) {
        for (Tag t : ClientPhone.settings().getList("voitures", Tag.TAG_STRING)) if (t.getAsString().equals(id)) return true;
        return false;
    }

    /** Appelé à chaque connexion Bluetooth : la voiture est retenue par le téléphone (les 20 dernières). */
    static void jumelle(String id) {
        if (!id.startsWith("mts:") || jumelee(id)) return;
        ListTag l = ClientPhone.settings().getList("voitures", Tag.TAG_STRING);
        l.add(StringTag.valueOf(id));
        while (l.size() > 20) l.remove(0);
        ClientPhone.settings().put("voitures", l);
        ClientPhone.saveSettings();
    }

    public static void connecte() {
        if (voiture != null) connecte(voiture);
    }

    private static void connecte(Voiture v) {
        if (!telephone()) return;
        CompoundTag t = new CompoundTag();
        t.putString("id", v.id());
        ClientBt.connect(t);
        attente = v.id();
        attenteAt = System.currentTimeMillis();
    }

    /** Descendu et éloigné : le son revient sur le téléphone, comme dans une vraie voiture. */
    public static void quitte(String id) {
        if (ClientBt.connected != null && ClientBt.connectedId.equals(id)) ClientBt.disconnect();
    }

    // ------------------------------------------------------------ image

    /** L'écran de la voiture est à l'image : tant que c'est le cas, il est tenu à jour. */
    public static void visible() {
        vu = System.currentTimeMillis();
    }

    public static float forme() {
        return (float) w / H;
    }

    /** Autres dessins hors écran à faire au même moment. */
    public static Runnable finImage = () -> {};

    /** En fin d'image, comme l'écran du téléphone tenu en main. */
    public static void refresh() {
        finImage.run();
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        boolean ouvert = mc.screen instanceof CarPlayScreen;
        if (voiture == null || mc.level == null || !ouvert && now - vu > 300) return;
        boolean carte = relie() && (page.equals("gps") || page.equals("tableau"));
        if (now - dessine < (ouvert ? carte ? 33 : 60 : carte ? 80 : 250)) return;
        dessine = now;
        int large = Math.round(H * Math.max(1.3f, Math.min(2.5f, voiture.forme())));
        if (cible == null || large != w) {
            w = large;
            if (cible == null) {
                cible = new TextureTarget(w * S, H * S, true, Minecraft.ON_OSX);
                mc.getTextureManager().register(TEX, new AbstractTexture() {
                    @Override public void load(ResourceManager rm) {}
                    @Override public int getId() { return cible.getColorTextureId(); }
                    @Override public void releaseId() {}
                    // le rendu des entités remettrait un filtrage au plus proche : illisible de loin
                    @Override public void setFilter(boolean blur, boolean mip) {}
                });
            } else cible.resize(w * S, H * S, Minecraft.ON_OSX);
        }
        dessine(mc);
        envoie(mc, now);
    }

    /** Dessin hors écran : les découpes de Minecraft visent la fenêtre, il faut les refaire pour notre image. */
    private static final class Toile extends FitGraphics {
        private final Deque<int[]> coupes = new ArrayDeque<>();

        Toile(Minecraft mc) {
            super(mc, new GuiGraphics(mc, mc.renderBuffers().bufferSource()));
        }

        @Override
        public void enableScissor(int x0, int y0, int x1, int y1) {
            flush();
            int[] p = coupes.peek();
            int[] c = p == null ? new int[]{x0, y0, x1, y1} : new int[]{Math.max(x0, p[0]), Math.max(y0, p[1]), Math.min(x1, p[2]), Math.min(y1, p[3])};
            coupes.push(c);
            coupe(c);
        }

        @Override
        public void disableScissor() {
            flush();
            coupes.pop();
            if (coupes.isEmpty()) RenderSystem.disableScissor();
            else coupe(coupes.peek());
        }

        private static void coupe(int[] c) {
            RenderSystem.enableScissor(c[0] * S, (H - c[3]) * S, Math.max(0, c[2] - c[0]) * S, Math.max(0, c[3] - c[1]) * S);
        }
    }

    private static void dessine(Minecraft mc) {
        cible.setClearColor(0, 0, 0, 1);
        cible.clear(Minecraft.ON_OSX);
        cible.bindWrite(true);
        // Mêmes unités que l'interface : les tracés de Ui se calent sur les pixels réels.
        float gs = (float) mc.getWindow().getGuiScale(), k = S / gs;
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        VertexSorting tri = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, w * k, H * k, 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        mv.translate(0, 0, -2000);
        RenderSystem.applyModelViewMatrix();
        Toile g = new Toile(mc);
        g.pose().scale(k, k, 1);
        ZONES.clear();
        Hd.force = true;
        try {
            rail = null;
            if (relie()) carplay(g);
            else accueilVoiture(g);
            // bord noir et coins arrondis : l'image se fond dans le cadre de l'écran d'origine
            Ui.cornerMask(g, 1, 1, w - 2, H - 2, 7, 0xFF050506);
            g.fill(0, 0, w, 1, 0xFF050506);
            g.fill(0, H - 1, w, H, 0xFF050506);
            g.fill(0, 0, 1, H, 0xFF050506);
            g.fill(w - 1, 0, w, H, 0xFF050506);
            g.flush();
        } catch (RuntimeException e) {
            if (!panne) MinePhone.LOGGER.warn("CarPlay : dessin impossible", e);
            panne = true;
        } finally {
            Hd.force = false;
            RenderSystem.disableScissor();
            // image opaque : posée dans le monde, une transparence laisserait voir l'ancien écran
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.colorMask(true, true, true, true);
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, tri);
            RenderSystem.bindTexture(cible.getColorTextureId());
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 5);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL14.GL_TEXTURE_LOD_BIAS, -.7f);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static boolean panne;

    // ------------------------------------------------------------ passagers

    /** Une petite image par seconde pour les autres joueurs à bord, seulement s'il y en a. */
    private static void envoie(Minecraft mc, long now) {
        if (!relie() || now - envoye < ENVOI_MS || mc.getConnection() == null) return;
        envoye = now;
        if (mc.level.players().stream().noneMatch(p -> p != mc.player && p.distanceToSqr(mc.player) < 64)) return;
        try (NativeImage ni = new NativeImage(cible.width, cible.height, false)) {
            RenderSystem.bindTexture(cible.getColorTextureId());
            ni.downloadTexture(0, false);
            CompoundTag t = ClientPhone.action("car_screen");
            t.putString("car", voiture.id());
            t.putByteArray("img", PhotoCache.encode(ni, 360));
            Net.toServer(t);
        } catch (Exception ignored) {}
    }

    /** Écran d'une voiture reliée au téléphone d'un autre joueur. */
    static void recoit(String id, byte[] jpeg) {
        try {
            NativeImage ni = PhotoCache.decode(jpeg);
            if (ni == null) return;
            Image i = AUTRES.get(id);
            if (i != null && i.dyn.getPixels() != null && i.dyn.getPixels().getWidth() == ni.getWidth() && i.dyn.getPixels().getHeight() == ni.getHeight()) {
                i.dyn.setPixels(ni);
                i.dyn.upload();
                AUTRES.put(id, new Image(i.tex, i.dyn, System.currentTimeMillis()));
                return;
            }
            DynamicTexture d = new DynamicTexture(ni);
            ResourceLocation rl = new ResourceLocation(MinePhone.MODID, "dynamic/carplay/" + id.replace(':', '_'));
            Minecraft.getInstance().getTextureManager().register(rl, d);
            AUTRES.put(id, new Image(rl, d, System.currentTimeMillis()));
        } catch (Exception ignored) {}
    }

    /** Image reçue pour cette voiture, ou null. */
    public static ResourceLocation autre(String id) {
        Image i = AUTRES.get(id);
        return i == null || System.currentTimeMillis() - i.at > IMAGE_MS ? null : i.tex;
    }

    static void oublie() {
        for (Image i : AUTRES.values()) Minecraft.getInstance().getTextureManager().release(i.tex);
        AUTRES.clear();
        voiture = null;
        saisie = null;
    }

    // ------------------------------------------------------------ souris et clavier (coordonnées du dessin)

    static void clic(double x, double y) {
        saisie = null;
        if (surRail(x, y)) {
            curseur = true;
            glisse(x);
            return;
        }
        for (int i = ZONES.size() - 1; i >= 0; i--) {
            Zone z = ZONES.get(i);
            if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h) {
                z.r.run();
                dessine = 0;
                return;
            }
        }
    }

    private static boolean surRail(double x, double y) {
        return rail != null && x >= rail[0] - 6 && x <= rail[0] + rail[2] + 6 && Math.abs(y - rail[1]) < 9;
    }

    /** Curseur de volume tenu à la souris. */
    static void glisse(double x) {
        if (!curseur || rail == null) return;
        regle((int) Math.round((x - rail[0]) * 100 / rail[2]), false);
    }

    static void lache() {
        if (curseur) ClientPhone.saveSettings();
        curseur = false;
    }

    static void molette(double x, double d) {
        if (x < BARRE || System.currentTimeMillis() - volumeVu < 1500) {
            volumeVu = System.currentTimeMillis();
            volume(d > 0 ? 5 : -5);
        } else if (page.equals("gps") && onglet.equals("carte")) zoom = (float) Math.max(.4, Math.min(5, zoom * (d > 0 ? 1.25 : .8)));
        else defile = Math.max(0, Math.min(defileMax, defile - (int) (d * 16)));
    }

    /** Vrai si la touche a servi. Échap n'arrive jamais ici : il rend toujours la route au conducteur. */
    static boolean touche(int k, int mods) {
        return saisie != null && saisie.key(k, mods);
    }

    static boolean lettre(char c) {
        return saisie != null && saisie.chr(c);
    }

    private static void zone(int x, int y, int w, int h, Runnable r) {
        ZONES.add(new Zone(x, y, w, h, r));
    }

    private static void va(String p) {
        page = p;
        defile = 0;
        saisie = null;
        if (p.equals("gps")) onglet = Gps.active ? "carte" : "lieux";
        if (p.equals("phone")) onglet = ClientPhone.calls.isEmpty() ? "contacts" : "recents";
        if (!p.equals("accueil") && !p.equals("tableau")) {
            RECENTS.remove(p);
            RECENTS.add(0, p);
            while (RECENTS.size() > 3) RECENTS.remove(3);
        }
    }

    // ------------------------------------------------------------ dessin

    private static final int BLANC = 0xFFFFFFFF, GRIS = 0xFF9A9AA2, CARTE = 0xFF1E1F26, BLEU = Ui.BLUE;

    /** Écran de la voiture sans téléphone. */
    private static void accueilVoiture(GuiGraphics g) {
        g.fillGradient(0, 0, w, H, 0xFF20242E, 0xFF07080B);
        Ui.scaled(g, Ui.gameTime(), w / 2f, 22, 3.4f, BLANC, true);
        Ui.fit(g, voiture.nom(), w / 2f, 54, w - 24, 1.1f, 0xFFC9CBD4, true);
        boolean tel = telephone(), essai = attente.equals(voiture.id()) && System.currentTimeMillis() - attenteAt < 3000;
        if (!tel) {
            Icons.draw(g, "bluetooth", w / 2f, 84, 18, GRIS);
            Ui.fit(g, "Aucun iPhone à bord", w / 2f, 102, w - 24, 1f, GRIS, true);
            return;
        }
        int bw = Math.min(150, w - 30), bx = (w - bw) / 2;
        Ui.roundRect(g, bx, 82, bw, 26, 13, essai ? 0xFF33363F : BLEU);
        Icons.draw(g, "bluetooth", bx + 15, 95, 13, BLANC);
        Ui.fit(g, essai ? "Connexion…" : "Connecter mon iPhone", bx + 25 + (bw - 30) / 2f, 91, bw - 34, 1f, BLANC, true);
        zone(bx, 82, bw, 26, CarPlay::connecte);
        Ui.fit(g, "CarPlay s'ouvrira tout seul la prochaine fois", w / 2f, 118, w - 20, .75f, GRIS, true);
    }

    private static void carplay(GuiGraphics g) {
        g.fillGradient(0, 0, w, H, 0xFF26304A, 0xFF0B0D14);
        int x = BARRE, lw = w - BARRE;
        switch (page) {
            case "tableau" -> tableau(g, x, lw);
            case "phone" -> telephone(g, x, lw);
            case "ytmusic" -> musique(g, x, lw);
            case "radio" -> radio(g, x, lw);
            case "gps" -> plans(g, x, lw);
            case "messages" -> messages(g, x, lw);
            case "meteo" -> meteo(g, x, lw);
            case "voiture" -> infos(g, x, lw);
            default -> accueil(g, x, lw);
        }
        barre(g);
        if (System.currentTimeMillis() - volumeVu < 3500) bandeVolume(g);
        if (!ClientPhone.callState.isEmpty()) appel(g);
        else if (page.equals("accueil") || page.equals("ytmusic") || page.equals("radio") || page.equals("meteo")) manoeuvre(g, x, lw);
        if (ClientPhone.callState.isEmpty()) reserve(g, x, lw);
    }

    /** En réserve : la station la plus proche, ses prix et l'itinéraire. */
    private static void reserve(GuiGraphics g, int x, int lw) {
        var s = com.minephone.services.client.ClientServices.reserve();
        if (s == null) return;
        int y = H - 44;
        Ui.roundRect(g, x + 5, y, lw - 10, 39, 9, 0xF82A2B33);
        zone(x + 5, y, lw - 10, 39, () -> {});
        Icons.draw(g, "fuel", x + 17, y + 12, 15, Ui.ORANGE);
        Ui.fit(g, "En réserve : station à proximité", x + 29, y + 5, lw - 44, .85f, GRIS, false);
        Ui.fit(g, com.minephone.services.client.ClientServices.stationProche(s), x + 29, y + 13, lw - 42, .9f, BLANC, false);
        int bw = (lw - 22) / 2;
        Ui.pill(g, "Itinéraire", x + 9, y + 23, bw, 13, BLEU, BLANC);
        zone(x + 9, y + 23, bw, 13, () -> {
            com.minephone.services.client.ClientServices.vaStation(s);
            va("gps");
        });
        Ui.pill(g, "Plus tard", x + 13 + bw, y + 23, bw, 13, 0xFF45474F, BLANC);
        zone(x + 13 + bw, y + 23, bw, 13, com.minephone.services.client.ClientServices::reserveFermee);
    }

    /** Colonne de gauche : heure, réseau, dernières applis, accueil. */
    private static void barre(GuiGraphics g) {
        g.fill(0, 0, BARRE, H, 0xE00A0B10);
        Ui.fit(g, Ui.gameTime(), BARRE / 2f, 6, BARRE - 3, .85f, BLANC, true);
        boolean net = ClientPhone.online();
        for (int i = 0; i < 4; i++) Ui.round(g, 5 + i * 4, 23 - i * 1.8f, 2.6f, 2 + i * 1.8f, .6f, net ? BLANC : 0x50FFFFFF, net ? BLANC : 0x50FFFFFF);
        for (int i = 0; i < RECENTS.size(); i++) {
            String a = RECENTS.get(i);
            int y = 34 + i * 24;
            if (page.equals(a)) Ui.round(g, 1, y + 3, 1.6f, 13, .8f, BLANC, BLANC);
            icone(g, a, 4, y, 18);
            if (a.equals("messages")) pastille(g, 21, y + 1, PhoneScreen.MessagesUnread.count());
            zone(0, y - 2, BARRE, 23, () -> va(a));
        }
        Icons.draw(g, ClientPhone.setting("mediaVol", 80) == 0 ? "speaker_off" : "speaker", 13, 113, 12, 0xFFD5D6DC);
        zone(0, 104, BARRE, 18, () -> volumeVu = System.currentTimeMillis() - volumeVu < 3500 ? 0 : System.currentTimeMillis());
        boolean chez = page.equals("accueil");
        Ui.roundRect(g, 5, H - 23, 16, 16, 5, 0x30FFFFFF);
        Icons.draw(g, chez ? "expand" : "grid", 13, H - 15, 11, BLANC);
        zone(0, H - 28, BARRE, 28, () -> va(chez ? "tableau" : "accueil"));
    }

    private static void icone(GuiGraphics g, String a, int x, int y, int s) {
        if (a.equals("voiture") || a.equals("tableau")) {
            boolean v = a.equals("voiture");
            Ui.roundRectV(g, x, y, s, s, s * 23 / 100, v ? 0xFF6E7685 : 0xFF3C8CFF, v ? 0xFF3A404C : 0xFF1650C8);
            Icons.draw(g, v ? "car" : "expand", x + s / 2f, y + s / 2f, s * .62f, BLANC);
        } else Apps.drawIcon(g, a, x, y, s);
    }

    private static void pastille(GuiGraphics g, int x, int y, int n) {
        if (n <= 0) return;
        Ui.circle(g, x, y, 5, Ui.RED);
        Ui.scaled(g, n > 9 ? "9+" : "" + n, x + .3f, y - 2.6f, .7f, BLANC, true);
    }

    private static final String[][] APPLIS = {{"phone", "Téléphone"}, {"ytmusic", "Musique"}, {"radio", "Radio"}, {"gps", "Plans"},
            {"messages", "Messages"}, {"meteo", "Météo"}, {"voiture", "Voiture"}, {"lumi", "Lumi"}};

    private static void accueil(GuiGraphics g, int x, int lw) {
        int s = Math.min(38, (lw - 30) / 4 - 8), pas = (lw - 16) / 4, y0 = (H - 2 * (s + 24)) / 2 + 2;
        for (int i = 0; i < APPLIS.length; i++) {
            String[] a = APPLIS[i];
            int cx = x + 8 + pas * (i % 4) + pas / 2, y = y0 + i / 4 * (s + 24);
            icone(g, a[0], cx - s / 2, y, s);
            if (a[0].equals("messages")) pastille(g, cx + s / 2 - 1, y + 1, PhoneScreen.MessagesUnread.count());
            Ui.fit(g, a[1], cx, y + s + 5, pas - 2, .9f, BLANC, true);
            zone(cx - pas / 2, y - 3, pas, s + 19, () -> {
                if (a[0].equals("lumi")) Lumi.talk();
                else va(a[0]);
            });
        }
        if (System.currentTimeMillis() - Lumi.shownAt < 6000 && !Lumi.state.equals("off") && !Lumi.state.equals("idle")) {
            Ui.roundRect(g, x + 8, H - 24, lw - 16, 18, 9, 0xF01C1D24);
            Icons.draw(g, "mic", x + 19, H - 15, 11, Ui.PURPLE);
            Ui.fit(g, Lumi.state.equals("listening") ? "Je t'écoute…" : Lumi.answer, x + 28, H - 19, lw - 48, .9f, BLANC, false);
        }
    }

    /** Écran partagé : carte, prochaine manœuvre, musique. */
    private static void tableau(GuiGraphics g, int x, int lw) {
        int cw = lw * 57 / 100;
        carte(g, x, 0, cw, H);
        zone(x, 0, cw, H, () -> va("gps"));
        int rx = x + cw + 5, rw = w - rx - 5, hh = (H - 15) / 2;
        Ui.roundRect(g, rx, 5, rw, hh, 8, CARTE);
        if (Gps.active) etape(g, rx + 6, 11, rw - 12);
        else {
            Ui.scaled(g, "" + Math.round(voiture.kmh()), rx + rw / 2f, 13, 3f, BLANC, true);
            Ui.fit(g, "km/h", rx + rw / 2f, 42, rw - 10, .9f, GRIS, true);
            var m = ClientWeather.current();
            Ui.fit(g, m.temp() + "° · " + m.sky(), rx + rw / 2f, 56, rw - 10, .8f, GRIS, true);
        }
        int y = 10 + hh;
        Ui.roundRect(g, rx, y, rw, hh, 8, CARTE);
        lecture(g, rx + 5, y + 8, rw - 10, true);
        zone(rx, y, rw, 24, () -> va(Radios.station() >= 0 ? "radio" : "ytmusic"));
    }

    // ----- Plans

    private static void ligne(GuiGraphics g, float x0, float y0, float x1, float y1, float e, int c) {
        float d = (float) Math.hypot(x1 - x0, y1 - y0);
        g.pose().pushPose();
        g.pose().translate(x0, y0, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(y1 - y0, x1 - x0)));
        g.pose().scale(.25f, .25f, 1);
        g.fill((int) (-e * 1.5f), (int) (-e * 2), (int) (d * 4 + e * 1.5f), (int) (e * 2), c);
        g.pose().popPose();
    }

    /** Carte orientée dans le sens de la marche, la voiture au tiers du bas. */
    private static void carte(GuiGraphics g, int x, int y, int cw, int ch) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player.getRootVehicle();
        float pt = mc.getFrameTime();
        double px = mc.player.getX(pt), pz = mc.player.getZ(pt);
        float cap = (float) (Math.toRadians(180) - Math.toRadians(capVoiture(mc, pt)));
        int cx = x + cw / 2, cy = y + ch * 64 / 100, d = (int) Math.ceil(Math.hypot(cw, ch * 1.3)) + 6;
        g.enableScissor(x, y, x + cw, y + ch);
        g.fill(x, y, x + cw, y + ch, 0xFF2A2420);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotation(cap));
        g.pose().translate(-cx, -cy, 0);
        GpsApp.drawMap(g, cx - d / 2, cy - d / 2, d, d, zoom, px, pz);
        if (Gps.active) {
            float ax = cx, ay = cy;
            for (int passe = 0; passe < 2; passe++) {
                ax = cx;
                ay = cy;
                for (int i = Math.max(0, Gps.nearest); i < Gps.ROUTE.size(); i++) {
                    int[] q = Gps.ROUTE.get(i);
                    float bx = cx + (float) ((q[0] + .5 - px) * zoom), by = cy + (float) ((q[1] + .5 - pz) * zoom);
                    if (Math.hypot(bx - ax, by - ay) < 4 && i < Gps.ROUTE.size() - 1) continue;
                    if (Math.hypot(ax - cx, ay - cy) > d) break;
                    ligne(g, ax, ay, bx, by, passe == 0 ? 3f : 2f, passe == 0 ? 0xFF0B3C9A : 0xFF2F8BFF);
                    ax = bx;
                    ay = by;
                }
            }
            int fx = cx + (int) ((Gps.destX + .5 - px) * zoom), fy = cy + (int) ((Gps.destZ + .5 - pz) * zoom);
            Ui.circle(g, fx, fy, 5, BLANC);
            Ui.circle(g, fx, fy, 4, Ui.RED);
        }
        GpsApp.vehicules(g, cx, cy, px, pz, zoom, (float) Math.toDegrees(cap), d / 2.0);
        g.pose().popPose();
        Ui.circle(g, cx, cy, 8, 0x402F8BFF);
        Ui.circle(g, cx, cy, 6, BLANC);
        Ui.circle(g, cx, cy, 5, BLEU);
        for (int i = 0; i < 3; i++) g.fill(cx - i, cy - 3 + i * 2, cx + i + 1, cy - 1 + i * 2, BLANC);
        g.disableScissor();
    }

    /** Cap de la voiture : le regard du conducteur ne fait pas tourner la carte. */
    private static double capVoiture(Minecraft mc, float pt) {
        return cap == null ? mc.player.getViewYRot(pt) : cap.get();
    }

    /** Donné par le module Véhicules, en degrés de Minecraft. */
    public static java.util.function.Supplier<Double> cap;

    private static String action(int[] t) {
        String n = Gps.turnName(t);
        return switch (t[1]) {
            case -1 -> n.isEmpty() ? "À gauche" : n;
            case 1 -> n.isEmpty() ? "À droite" : n;
            case 2 -> Gps.destName;
            case 3 -> "Rond-point, " + Gps.exit(t) + " sortie";
            default -> n.isEmpty() ? "Tout droit" : n;
        };
    }

    private static void fleche(GuiGraphics g, int[] t, float x, float y, float s) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        if (t != null && (t[1] == 1 || t[1] == -1)) g.pose().mulPose(Axis.ZP.rotationDegrees(90 * t[1]));
        Icons.draw(g, t != null && t[1] == 2 ? "flag" : t != null && t[1] == 3 ? "refresh" : "up", 0, 0, s, BLANC);
        g.pose().popPose();
    }

    private static void etape(GuiGraphics g, int x, int y, int lw) {
        int[] t = Gps.nextTurn();
        fleche(g, t, x + 10, y + 11, 20);
        int r = Gps.remaining();
        Ui.fit(g, t == null ? Gps.distanceText(r) : Gps.distanceText(Gps.distTo(t[0])), x + 24, y + 4, lw - 24, 1.5f, BLANC, false);
        Ui.fit(g, t == null ? Gps.destName : action(t), x, y + 27, lw, .9f, BLANC, false);
        Ui.fit(g, Gps.durationText(r).replace("moins d'une minute", "< 1 min") + " · " + Gps.distanceText(r), x, y + 40, lw, .8f, 0xFF63D471, false);
        Ui.fit(g, "Arrivée " + Gps.eta(), x, y + 51, lw, .8f, GRIS, false);
    }

    /** Rappel de la prochaine manœuvre en haut des autres pages. */
    private static void manoeuvre(GuiGraphics g, int x, int lw) {
        int[] t = Gps.active ? Gps.nextTurn() : null;
        if (t == null || Gps.distTo(t[0]) > 130) return;
        Ui.roundRect(g, x + 6, 4, lw - 12, 20, 8, 0xF0104A2A);
        fleche(g, t, x + 18, 14, 14);
        Ui.fit(g, Gps.distanceText(Gps.distTo(t[0])) + " · " + action(t), x + 30, 10, lw - 46, 1f, BLANC, false);
        zone(x + 6, 4, lw - 12, 20, () -> va("gps"));
    }

    private static void plans(GuiGraphics g, int x, int lw) {
        if (onglet.equals("lieux")) {
            lieux(g, x, lw);
            return;
        }
        onglet = "carte";
        carte(g, x, 0, lw, H);
        if (Gps.active) {
            int cw = Math.min(92, lw * 45 / 100);
            Ui.roundRect(g, x + 5, 5, cw, 66, 8, 0xF01A1B21);
            etape(g, x + 10, 9, cw - 10);
            Ui.pill(g, "Arrêter", x + 5, H - 21, 50, 16, Ui.RED, BLANC);
            zone(x + 5, H - 21, 50, 16, Gps::stop);
        } else {
            Ui.roundRect(g, x + 5, 5, Math.min(120, lw - 40), 18, 9, 0xF01A1B21);
            Icons.draw(g, "search", x + 15, 14, 10, GRIS);
            Ui.fit(g, "Où va-t-on ?", x + 23, 10, 90, 1f, GRIS, false);
            zone(x + 5, 5, Math.min(120, lw - 40), 18, () -> onglet = "lieux");
        }
        var voie = Gps.currentWay();
        if (voie != null) {
            int vx = w - 17, vy = H - 18;
            Ui.circle(g, vx, vy, 12, BLANC);
            Ui.circle(g, vx, vy, 11, Ui.RED);
            Ui.circle(g, vx, vy, 8, voiture.kmh() > voie.speed + 3 ? 0xFFFFD9D6 : BLANC);
            Ui.scaled(g, "" + voie.speed, vx + .3f, vy - 3.2f, voie.speed >= 100 ? .7f : .85f, 0xFF111111, true);
        }
        String[] gl = {"plus", "minus", Gps.voice ? "speaker" : "speaker_off", "search"};
        Runnable[] ac = {() -> zoom = Math.min(5, zoom * 1.3f), () -> zoom = Math.max(.4f, zoom / 1.3f), () -> Gps.voice = !Gps.voice, () -> onglet = "lieux"};
        for (int i = 0; i < gl.length; i++) {
            Ui.circle(g, w - 14, 15 + i * 22, 9, 0xF01A1B21);
            Icons.draw(g, gl[i], w - 14, 15 + i * 22, 11, BLANC);
            zone(w - 25, 4 + i * 22, 24, 22, ac[i]);
        }
    }

    private static void lieux(GuiGraphics g, int x, int lw) {
        g.fill(x, 0, w, H, 0xFF14151A);
        champ(g, LIEU, x + 6, 5, lw - 34, "search");
        rond(g, w - 15, 14, "close", () -> onglet = "carte");
        String q = LIEU.value.trim().toLowerCase();
        List<Object[]> l = new ArrayList<>();
        for (CompoundTag f : GpsFavs.all()) if (q.isEmpty() || f.getString("name").toLowerCase().contains(q))
            l.add(new Object[]{f.getString("name"), "Favori", "star", 0xFFFFB800, (Runnable) () -> pars(f.getString("name"), f.getInt("x"), f.getInt("y"), f.getInt("z"))});
        for (var d : GpsApp.destinations(q)) l.add(new Object[]{d.title(), d.sub(), d.glyph(), d.color(), (Runnable) () -> pars(d.title(), d.tx(), d.ty(), d.tz())});
        if (q.isEmpty()) for (Object[] o : XaeroBridge.waypoints()) l.add(new Object[]{o[0], "Balise", "flag", 0xFF5856D6, (Runnable) () -> pars((String) o[0], (int) o[1], (int) o[2], (int) o[3])});
        liste(g, x, 28, lw, H - 28, l, q.isEmpty() ? "Aucun lieu enregistré" : "Aucun résultat");
    }

    private static void pars(String nom, int x, int y, int z) {
        Gps.car = true;
        Gps.start(x, y, z, nom);
        LIEU.value = "";
        onglet = "carte";
        defile = 0;
    }

    // ----- Éléments

    /** Lignes {titre, sous-titre, pictogramme, couleur, action}. */
    private static void liste(GuiGraphics g, int x, int y, int lw, int lh, List<Object[]> l, String vide) {
        if (l.isEmpty()) Ui.fit(g, vide, x + lw / 2f, y + lh / 2f - 6, lw - 20, 1f, GRIS, true);
        defileMax = Math.max(0, l.size() * 25 - lh + 4);
        defile = Math.min(defile, defileMax);
        g.enableScissor(x, y, x + lw, y + lh);
        for (int i = 0; i < l.size(); i++) {
            Object[] o = l.get(i);
            int ry = y + i * 25 - defile;
            if (ry < y - 25 || ry > y + lh) continue;
            Ui.circle(g, x + 17, ry + 12, 9, (int) o[3]);
            if (o[2] instanceof String s) Icons.draw(g, s, x + 17, ry + 12, 11, BLANC);
            Ui.fit(g, Ui.cut(Ui.font(), (String) o[0], lw - 44), x + 31, ry + 4, lw - 40, 1f, BLANC, false);
            Ui.fit(g, Ui.cut(Ui.font(), (String) o[1], (int) ((lw - 44) / .75f)), x + 31, ry + 15, lw - 40, .75f, GRIS, false);
            g.fill(x + 31, ry + 24, x + lw - 6, ry + 25, 0xFF2A2B33);
            int a = Math.max(ry, y), b = Math.min(ry + 25, y + lh);
            if (b > a) zone(x, a, lw, b - a, (Runnable) o[4]);
        }
        g.disableScissor();
        if (defileMax > 0) {
            float hb = Math.max(12, lh * (float) lh / (lh + defileMax));
            Ui.round(g, x + lw - 3, y + (lh - hb) * defile / defileMax, 2, hb, 1, 0x60FFFFFF, 0x60FFFFFF);
        }
    }

    private static void rond(GuiGraphics g, int cx, int cy, String glyphe, Runnable r) {
        Ui.circle(g, cx, cy, 9, 0xFF2C2D35);
        Icons.draw(g, glyphe, cx, cy, 11, BLANC);
        zone(cx - 11, cy - 11, 22, 22, r);
    }

    private static void champ(GuiGraphics g, TextField f, int x, int y, int lw, String glyphe) {
        boolean la = saisie == f;
        Ui.roundRect(g, x, y, lw, 18, 9, la ? 0xFF3A3B45 : 0xFF2C2D35);
        Icons.draw(g, glyphe, x + 10, y + 9, 10, GRIS);
        String s = f.value.isEmpty() && !la ? f.placeholder : f.value;
        while (Ui.font().width(s) > lw - 26 && !s.isEmpty()) s = s.substring(1);
        g.drawString(Ui.font(), s, x + 18, y + 5, f.value.isEmpty() && !la ? GRIS : BLANC, false);
        if (la && System.currentTimeMillis() / 500 % 2 == 0) g.fill(x + 19 + Ui.font().width(s), y + 4, x + 20 + Ui.font().width(s), y + 14, BLEU);
        zone(x, y, lw, 18, () -> saisie = f);
    }

    private static void onglets(GuiGraphics g, int x, int lw, String[][] o) {
        int ow = (lw - 12) / o.length;
        Ui.roundRect(g, x + 6, 5, ow * o.length, 17, 8, 0xFF2C2D35);
        for (int i = 0; i < o.length; i++) {
            String id = o[i][0];
            if (onglet.equals(id)) Ui.roundRect(g, x + 7 + i * ow, 6, ow - 2, 15, 7, 0xFF5B5D69);
            Ui.fit(g, o[i][1], x + 6 + i * ow + ow / 2f, 10, ow - 6, .9f, BLANC, true);
            zone(x + 6 + i * ow, 3, ow, 21, () -> {
                onglet = id;
                defile = 0;
            });
        }
    }

    // ----- Téléphone

    private static void telephone(GuiGraphics g, int x, int lw) {
        g.fill(x, 0, w, H, 0xFF14151A);
        onglets(g, x, lw, new String[][]{{"recents", "Récents"}, {"contacts", "Contacts"}, {"clavier", "Clavier"}});
        if (onglet.equals("clavier")) {
            clavier(g, x, lw);
            return;
        }
        List<Object[]> l = new ArrayList<>();
        if (onglet.equals("contacts")) {
            List<String> k = new ArrayList<>(ClientPhone.contacts.getAllKeys());
            k.sort(Comparator.comparing(n -> ClientPhone.name(n).toLowerCase()));
            for (String n : k) l.add(new Object[]{ClientPhone.name(n), com.minephone.item.SimCardItem.format(n), "person", 0xFF5E6472, (Runnable) () -> PhoneApp.call(n)});
        } else for (int i = ClientPhone.calls.size() - 1; i >= 0 && l.size() < 30; i--) {
            CompoundTag c = ClientPhone.calls.get(i);
            boolean sorti = c.getString("f").equals(ClientPhone.number), rate = !sorti && c.getString("st").equals("missed");
            String n = c.getString(sorti ? "t" : "f");
            l.add(new Object[]{ClientPhone.name(n), (rate ? "Manqué" : sorti ? "Sortant" : "Reçu") + " · " + Ui.when(c.getLong("ts")), sorti ? "arrow_out" : "arrow_in", rate ? Ui.RED : 0xFF5E6472, (Runnable) () -> PhoneApp.call(n)});
        }
        liste(g, x, 26, lw, H - 26, l, onglet.equals("contacts") ? "Aucun contact" : "Aucun appel récent");
    }

    private static void clavier(GuiGraphics g, int x, int lw) {
        int cw = Math.min(34, (lw - 70) / 3), gx = x + 8, ch = 27;
        String t = "123456789*0#";
        for (int i = 0; i < 12; i++) {
            char c = t.charAt(i);
            int bx = gx + i % 3 * (cw + 4), by = 28 + i / 3 * (ch + 3);
            Ui.roundRect(g, bx, by, cw, ch, 9, 0xFF2C2D35);
            Ui.scaled(g, "" + c, bx + cw / 2f, by + 8, 1.4f, BLANC, true);
            zone(bx, by, cw, ch, () -> {
                if (numero.length() < 10 && Character.isDigit(c)) numero += c;
            });
        }
        int rx = gx + 3 * (cw + 4) + 4, rw = w - rx - 6;
        Ui.fit(g, numero.isEmpty() ? "Numéro" : com.minephone.item.SimCardItem.format(numero), rx + rw / 2f, 36, rw, 1.2f, numero.isEmpty() ? GRIS : BLANC, true);
        if (ClientPhone.contacts.contains(numero)) Ui.fit(g, ClientPhone.name(numero), rx + rw / 2f, 50, rw, .8f, GRIS, true);
        Ui.circle(g, rx + rw / 2, 86, 16, Ui.GREEN);
        Icons.draw(g, "phone", rx + rw / 2f, 86, 18, BLANC);
        zone(rx + rw / 2 - 18, 68, 36, 36, () -> {
            if (numero.length() == 10 || !com.minephone.Secours.service(numero).isEmpty()) PhoneApp.call(numero);
        });
        Icons.draw(g, "backspace", rx + rw / 2f, 124, 16, GRIS);
        zone(rx + rw / 2 - 14, 112, 28, 24, () -> numero = numero.isEmpty() ? "" : numero.substring(0, numero.length() - 1));
    }

    private static void appel(GuiGraphics g) {
        boolean entrant = ClientPhone.callState.equals("in"), actif = ClientPhone.callState.equals("active");
        int x = BARRE + 6, lw = w - BARRE - 12, y = 6, hh = entrant ? H - 12 : 56;
        ZONES.add(new Zone(BARRE, y, w - BARRE, hh, () -> {}));
        Ui.roundRect(g, x, y, lw, hh, 10, 0xF8191B22);
        String nom = ClientPhone.callName(), sous = entrant ? "Appel entrant" : actif ? Ui.duration(System.currentTimeMillis() - ClientPhone.callSince) : "Appel…";
        if (entrant) {
            MessagesApp.contactAvatar(g, ClientPhone.callNum, nom, x + lw / 2 - 17, y + 10, 34, 0xFF191B22);
            Ui.fit(g, nom, x + lw / 2f, y + 51, lw - 16, 1.4f, BLANC, true);
            Ui.fit(g, sous, x + lw / 2f, y + 67, lw - 16, .9f, GRIS, true);
            bouton(g, x + lw / 4, y + hh - 28, "hangup", Ui.RED, () -> ClientPhone.send("call_hangup"));
            bouton(g, x + lw * 3 / 4, y + hh - 28, "phone", Ui.GREEN, () -> ClientPhone.send("call_answer"));
            return;
        }
        MessagesApp.contactAvatar(g, ClientPhone.callNum, nom, x + 8, y + 12, 32, 0xFF191B22);
        Ui.fit(g, nom, x + 47, y + 16, lw - 116, 1.2f, BLANC, false);
        Ui.fit(g, sous, x + 47, y + 31, lw - 116, .9f, GRIS, false);
        if (actif) bouton(g, x + lw - 56, y + 28, "mic_off", VoiceClient.muted ? 0xFF8E8E93 : 0xFF3A3B45, () -> VoiceClient.muted = !VoiceClient.muted);
        bouton(g, x + lw - 21, y + 28, "hangup", Ui.RED, () -> ClientPhone.send("call_hangup"));
    }

    private static void bouton(GuiGraphics g, int cx, int cy, String glyphe, int c, Runnable r) {
        Ui.circle(g, cx, cy, 15, c);
        Icons.draw(g, glyphe, cx, cy, 17, BLANC);
        zone(cx - 17, cy - 17, 34, 34, r);
    }

    // ----- Musique

    private static void joue(String q) {
        saisie = null;
        if (q.isEmpty()) return;
        Lumi.Music.play(q);
        TITRE.value = "";
        attente = "musique";
        attenteAt = System.currentTimeMillis();
    }

    /** Titre et commandes du morceau en cours. */
    private static void lecture(GuiGraphics g, int x, int y, int lw, boolean petit) {
        var it = BackgroundMedia.all().entrySet().iterator();
        if (!it.hasNext()) {
            Ui.fit(g, "Aucune lecture", x + lw / 2f, y + 6, lw, 1f, GRIS, true);
            Icons.draw(g, "music", x + lw / 2f, y + 34, 22, 0xFF4A4C58);
            return;
        }
        var en = it.next();
        var e = en.getValue();
        boolean cherche = attente.equals("musique") && System.currentTimeMillis() - attenteAt < 12000 && e.title.isEmpty();
        String t = cherche ? "Recherche…" : e.title.isEmpty() ? "Lecture en cours" : e.title;
        Ui.fit(g, Ui.clip(Ui.font(), t, petit ? lw : (int) (lw / 1.2f)), x + lw / 2f, y, lw, petit ? 1f : 1.2f, BLANC, true);
        Ui.fit(g, Ui.clip(Ui.font(), e.artist, (int) (lw / .8f)), x + lw / 2f, y + (petit ? 13 : 16), lw, .8f, GRIS, true);
        int cy = y + (petit ? 38 : 48), cx = x + lw / 2, d = Math.min(petit ? 24 : 38, lw / 3);
        String k = en.getKey();
        Icons.draw(g, "prev", cx - d, cy, petit ? 14 : 20, BLANC);
        Ui.circle(g, cx, cy, petit ? 11 : 15, BLANC);
        Icons.draw(g, e.paused ? "play" : "pause", cx, cy, petit ? 13 : 18, 0xFF15161B);
        Icons.draw(g, "next", cx + d, cy, petit ? 14 : 20, BLANC);
        int s = petit ? 12 : 17;
        zone(cx - d - s, cy - s, 2 * s, 2 * s, () -> {
            if (k.equals(Radios.CLE)) Radios.suivante(-1);
            else BackgroundMedia.prev(k);
        });
        zone(cx - s, cy - s, 2 * s, 2 * s, () -> BackgroundMedia.togglePause(k));
        zone(cx + d - s, cy - s, 2 * s, 2 * s, () -> {
            if (k.equals(Radios.CLE)) Radios.suivante(1);
            else BackgroundMedia.next(k);
        });
    }

    private static final String[] AMBIANCES = {"Hits du moment", "Rap français", "Pop", "Électro", "Rock", "Lo-fi détente", "Années 80", "Jazz", "Classique", "Reggaeton"};

    private static void musique(GuiGraphics g, int x, int lw) {
        g.fillGradient(x, 0, w, H, 0xFF3A1626, 0xFF0D0A10);
        int gw = lw * 54 / 100;
        champ(g, TITRE, x + 6, 5, gw - 6, "search");
        lecture(g, x + 8, 36, gw - 12, false);
        reglette(g, x + 5, 128, gw - 6);
        int rx = x + gw + 4, rw = w - rx - 5, n = AMBIANCES.length;
        defileMax = Math.max(0, n * 21 - H + 24);
        defile = Math.min(defile, defileMax);
        Ui.fit(g, "Ambiances", rx + 2, 9, rw, .9f, GRIS, false);
        g.enableScissor(rx, 20, w, H);
        for (int i = 0; i < n; i++) {
            int y = 21 + i * 21 - defile;
            String a = AMBIANCES[i];
            Ui.roundRect(g, rx, y, rw, 18, 7, 0x30FFFFFF);
            Ui.fit(g, a, rx + rw / 2f, y + 5, rw - 8, .95f, BLANC, true);
            int h0 = Math.max(y, 20), h1 = Math.min(y + 18, H);
            if (h1 > h0) zone(rx, h0, rw, h1 - h0, () -> joue("playlist " + a));
        }
        g.disableScissor();
    }

    private static void volume(int d) {
        regle(ClientPhone.setting("mediaVol", 80) + d, true);
    }

    private static void regle(int v, boolean garde) {
        if (System.currentTimeMillis() - volumeVu < 3500) volumeVu = System.currentTimeMillis();
        ClientPhone.settings().putInt("mediaVol", Math.max(0, Math.min(100, v)));
        if (garde) ClientPhone.saveSettings();
        BackgroundMedia.applyVolumeAll();
        dessine = 0;
    }

    /** Moins, curseur, plus : le volume « Médias » du téléphone, donc celui de la voiture. */
    private static void reglette(GuiGraphics g, int x, int cy, int lw) {
        int v = ClientPhone.setting("mediaVol", 80), bx = x + 22, bw = lw - 44;
        Icons.draw(g, v == 0 ? "speaker_off" : "minus", x + 9, cy, 12, BLANC);
        Icons.draw(g, "plus", x + lw - 9, cy, 12, BLANC);
        Ui.round(g, bx, cy - 2, bw, 4, 2, 0x40FFFFFF, 0x40FFFFFF);
        if (v > 0) Ui.round(g, bx, cy - 2, bw * v / 100f, 4, 2, BLANC, BLANC);
        Ui.round(g, bx + bw * v / 100f - 4, cy - 4, 8, 8, 4, BLANC, BLANC);
        zone(x - 2, cy - 11, 20, 22, () -> volume(-10));
        zone(x + lw - 18, cy - 11, 20, 22, () -> volume(10));
        rail = new int[]{bx, cy, bw};
    }

    private static void bandeVolume(GuiGraphics g) {
        int bw = Math.min(170, w - BARRE - 12), x = BARRE + 5, y = 99;
        ZONES.add(new Zone(x, y, bw, 28, () -> {}));
        Ui.roundRect(g, x, y, bw, 28, 10, 0xF8282A33);
        reglette(g, x + 4, y + 14, bw - 32);
        Ui.fit(g, "" + ClientPhone.setting("mediaVol", 80), x + bw - 14, y + 10, 22, 1f, BLANC, true);
    }

    // ----- Radio

    private static void radio(GuiGraphics g, int x, int lw) {
        g.fillGradient(x, 0, w, H, 0xFF3A2015, 0xFF0D0A0A);
        int s = Radios.station(), bas = s < 0 ? H : H - 40, cw = Math.max(1, (lw - 6) / Math.max(62, 1)), ow = (lw - 8) / cw, oh = 37;
        Ui.fit(g, "Radio", x + 9, 7, lw - 20, 1.3f, BLANC, false);
        Ui.smallRight(g, Radios.TOUTES.size() + " stations en direct", w - 8, 10, GRIS);
        int hh = bas - 22, lignes = (Radios.TOUTES.size() + cw - 1) / cw;
        defileMax = Math.max(0, lignes * oh - hh + 4);
        defile = Math.min(defile, defileMax);
        g.enableScissor(x, 22, w, bas);
        for (int i = 0; i < Radios.TOUTES.size(); i++) {
            var r = Radios.TOUTES.get(i);
            int ox = x + 4 + i % cw * ow, oy = 23 + i / cw * oh - defile;
            if (oy < 22 - oh || oy > bas) continue;
            boolean la = i == s;
            Ui.roundRectV(g, ox + 2, oy, ow - 4, oh - 4, 7, Ui.shade(r.couleur(), 1.15f) | 0xFF000000, Ui.shade(r.couleur(), .7f) | 0xFF000000);
            if (la) Ui.round(g, ox + 6, oy + oh - 8, ow - 12, 2, 1, BLANC, BLANC);
            Ui.fit(g, r.nom(), ox + ow / 2f, oy + 8, ow - 10, 1.1f, BLANC, true);
            Ui.fit(g, r.genre(), ox + ow / 2f, oy + 21, ow - 10, .75f, 0xD0FFFFFF, true);
            int n = i, a = Math.max(oy, 22), b = Math.min(oy + oh - 4, bas);
            if (b > a) zone(ox + 2, a, ow - 4, b - a, () -> {
                if (!Radios.joue(n)) ClientPhone.notify("radio", "Radio", "Le lecteur n'est pas prêt, réessaie dans un instant.");
            });
        }
        g.disableScissor();
        if (defileMax > 0) {
            float hb = Math.max(12, hh * (float) hh / (hh + defileMax));
            Ui.round(g, w - 4, 22 + (hh - hb) * defile / defileMax, 2, hb, 1, 0x60FFFFFF, 0x60FFFFFF);
        }
        if (s < 0) return;
        var r = Radios.TOUTES.get(s);
        var e = BackgroundMedia.get(Radios.CLE);
        Ui.roundRect(g, x + 4, bas + 3, lw - 8, 34, 9, 0xF8282A33);
        Ui.roundRect(g, x + 9, bas + 8, 24, 24, 6, r.couleur());
        Icons.draw(g, "signal", x + 21, bas + 20, 14, BLANC);
        int tw = lw - 126;
        Ui.fit(g, r.nom(), x + 39, bas + 9, tw, 1.15f, BLANC, false);
        Ui.fit(g, e.paused ? "En pause" : "● En direct", x + 39, bas + 23, tw, .75f, e.paused ? GRIS : 0xFFFF6B5E, false);
        int cx = w - 48, cy = bas + 20;
        Icons.draw(g, "prev", cx - 26, cy, 15, BLANC);
        Ui.circle(g, cx, cy, 12, BLANC);
        Icons.draw(g, e.paused ? "play" : "pause", cx, cy, 14, 0xFF15161B);
        Icons.draw(g, "next", cx + 26, cy, 15, BLANC);
        zone(cx - 40, cy - 16, 27, 32, () -> Radios.suivante(-1));
        zone(cx - 13, cy - 16, 26, 32, () -> BackgroundMedia.togglePause(Radios.CLE));
        zone(cx + 14, cy - 16, 27, 32, () -> Radios.suivante(1));
    }

    // ----- Messages

    private static final String[] REPONSES = {"Je conduis, je te rappelle.", "J'arrive !", "D'accord.", "Dans 10 minutes."};

    private static boolean deMoi(CompoundTag m) {
        return m.getString("f").equals(ClientPhone.number);
    }

    private static String autre(CompoundTag m) {
        return Groups.is(m.getString("t")) || deMoi(m) ? m.getString("t") : m.getString("f");
    }

    private static void repond(String s) {
        saisie = null;
        if (s.isEmpty() || conv.isEmpty()) return;
        if (!ClientPhone.online()) {
            ClientPhone.notify("messages", "Messages", "Pas de réseau : message non envoyé");
            return;
        }
        CompoundTag t = ClientPhone.action("send_msg");
        t.putString("to", conv);
        t.putString("type", "text");
        t.putString("text", s);
        Net.toServer(t);
        TEXTE.value = "";
    }

    private static void messages(GuiGraphics g, int x, int lw) {
        g.fill(x, 0, w, H, 0xFF14151A);
        if (conv.isEmpty()) {
            Map<String, CompoundTag> der = new HashMap<>();
            for (CompoundTag m : ClientPhone.msgs) der.merge(autre(m), m, (a, b) -> a.getLong("id") > b.getLong("id") ? a : b);
            List<CompoundTag> l = new ArrayList<>(der.values());
            l.sort(Comparator.comparingLong(m -> -m.getLong("id")));
            List<Object[]> r = new ArrayList<>();
            long vus = ClientPhone.settings().getLong("seenMsgs");
            for (CompoundTag m : l) {
                String n = autre(m);
                boolean neuf = !deMoi(m) && m.getLong("id") > PhoneScreen.MessagesUnread.seenOf(n, vus);
                r.add(new Object[]{ClientPhone.name(n), MessagesApp.preview(m), neuf ? "message" : "person", neuf ? Ui.GREEN : 0xFF5E6472, (Runnable) () -> {
                    conv = n;
                    PhoneScreen.MessagesUnread.markSeen(n);
                    if (neuf) lis(n);
                }});
            }
            Ui.fit(g, "Messages", x + 10, 9, lw - 20, 1.3f, BLANC, false);
            liste(g, x, 26, lw, H - 26, r, "Aucun message");
            return;
        }
        rond(g, x + 15, 14, "left", () -> conv = "");
        Ui.fit(g, ClientPhone.name(conv), x + 30, 9, lw - 92, 1.2f, BLANC, false);
        String n = conv;
        Ui.pill(g, "Lire", w - 38, 5, 32, 18, BLEU, BLANC);
        zone(w - 38, 5, 32, 18, () -> lis(n));
        int y = 82;
        for (int i = ClientPhone.msgs.size() - 1, k = 0; i >= 0 && k < 3 && y > 28; i--) {
            CompoundTag m = ClientPhone.msgs.get(i);
            if (!autre(m).equals(conv)) continue;
            boolean moi = deMoi(m);
            String s = MessagesApp.preview(m);
            if (moi) s = s.replaceFirst("^Vous : ", "");
            s = Ui.cut(Ui.font(), s, lw * 3 / 4 - 14);
            int bw = Ui.font().width(s) + 12;
            y -= 18;
            Ui.roundRect(g, moi ? w - 6 - bw : x + 6, y, bw, 16, 8, moi ? BLEU : 0xFF33343D);
            g.drawString(Ui.font(), s, (moi ? w - 6 - bw : x + 6) + 6, y + 4, BLANC, false);
            k++;
        }
        for (int i = 0; i < REPONSES.length; i++) {
            int bw = (lw - 17) / 2, bx = x + 6 + i % 2 * (bw + 5), by = 87 + i / 2 * 19;
            String s = REPONSES[i];
            Ui.pill(g, s, bx, by, bw, 16, 0xFF2C2D35, BLANC);
            zone(bx, by, bw, 16, () -> repond(s));
        }
        champ(g, TEXTE, x + 6, 127, lw - 34, "keyboard");
        rond(g, w - 15, 136, "send", () -> repond(TEXTE.value.trim()));
    }

    /** Lit à voix haute les derniers messages reçus de ce contact. */
    private static void lis(String n) {
        List<String> l = new ArrayList<>();
        for (int i = ClientPhone.msgs.size() - 1; i >= 0 && l.size() < 3; i--) {
            CompoundTag m = ClientPhone.msgs.get(i);
            if (!autre(m).equals(n)) continue;
            if (deMoi(m)) break;
            l.add(0, MessagesApp.preview(m));
        }
        Lumi.say(l.isEmpty() ? "Aucun nouveau message." : ClientPhone.name(n) + " a écrit : " + String.join(". ", l), null);
    }

    // ----- Météo, voiture

    private static void meteo(GuiGraphics g, int x, int lw) {
        var m = ClientWeather.current();
        g.fillGradient(x, 0, w, H, m.night() ? 0xFF16233F : m.rain() ? 0xFF46576A : 0xFF2F7FD6, m.night() ? 0xFF070A14 : m.rain() ? 0xFF1E2731 : 0xFF7DB9F0);
        Ui.fit(g, m.place(), x + lw / 2f, 26, lw - 20, 1.2f, BLANC, true);
        Icons.draw(g, m.storm() ? "storm" : m.snow() ? "snow" : m.rain() ? "rain" : m.night() ? "moon" : "sun", x + lw / 2f - 34, 74, 44, BLANC);
        Ui.scaled(g, m.temp() + "°", x + lw / 2f + 26, 58, 4f, BLANC, true);
        Ui.fit(g, m.sky(), x + lw / 2f, 108, lw - 20, 1.2f, BLANC, true);
    }

    /** Carte de l'ordinateur de bord : une ligne par valeur, et la remise à zéro pour le conducteur. */
    private static void trajet(GuiGraphics g, List<List<String>> t, int x, int y, int cw) {
        boolean zero = voiture.conduit();
        Ui.roundRect(g, x, y, cw, 109, 8, CARTE);
        int pas = zero ? 17 : 20;
        for (int i = 0; i < t.size(); i++) {
            List<String> l = t.get(i);
            int ly = y + 5 + i * pas;
            Ui.fit(g, l.get(0), x + 7, ly, cw - 14, .6f, GRIS, false);
            Ui.fit(g, (l.get(1) + " " + l.get(2)).trim(), x + 7, ly + 7, cw - 14, .85f, BLANC, false);
        }
        if (!zero) return;
        Ui.pill(g, "Remettre à zéro", x + 6, y + 92, cw - 12, 13, 0xFF33363F, BLANC);
        zone(x + 6, y + 90, cw - 12, 17, voiture::trajetZero);
    }

    private static void infos(GuiGraphics g, int x, int lw) {
        g.fillGradient(x, 0, w, H, 0xFF20242E, 0xFF0A0B0F);
        int bas = lw, xBas = x;
        List<List<String>> lignes = voiture.trajet();
        if (!lignes.isEmpty()) {
            int cw = lw * 52 / 100;
            trajet(g, lignes, x + lw - cw - 5, 6, cw);
            lw -= cw + 5;
        }
        Ui.fit(g, voiture.nom(), x + lw / 2f, 9, lw - 10, 1.1f, BLANC, true);
        Ui.fit(g, "" + Math.round(voiture.kmh()), x + lw / 2f, 30, lw - 10, 4.4f, BLANC, true);
        Ui.scaled(g, "km/h", x + lw / 2f, 69, 1f, GRIS, true);
        double p = voiture.plein();
        if (p >= 0) {
            int bx = x + 26, bw = lw - 40;
            Icons.draw(g, "fuel", x + 15, 92, 13, p < .12 ? Ui.ORANGE : BLANC);
            Ui.round(g, bx, 89, bw, 6, 3, 0x30FFFFFF, 0x30FFFFFF);
            int c = p < .12 ? Ui.ORANGE : Ui.GREEN;
            if (p > .01) Ui.round(g, bx, 89, (float) (bw * Math.min(1, p)), 6, 3, c, c);
            Ui.fit(g, Math.round(p * 100) + " %", x + lw / 2f, 100, lw - 20, .85f, GRIS, true);
        }
        int bw = Math.min(150, bas - 20), bx = xBas + (bas - bw) / 2;
        Ui.pill(g, "Déconnecter l'iPhone", bx, 121, bw, 18, 0xFF33363F, BLANC);
        zone(bx, 121, bw, 18, () -> {
            String id = voiture.id();
            ListTag l = ClientPhone.settings().getList("voitures", Tag.TAG_STRING);
            l.removeIf(t -> t.getAsString().equals(id));
            ClientPhone.settings().put("voitures", l);
            ClientPhone.saveSettings();
            ClientBt.disconnect();
        });
    }
}
