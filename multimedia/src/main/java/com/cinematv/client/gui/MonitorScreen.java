package com.cinematv.client.gui;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.client.vue.VueClient;
import com.cinematv.client.vue.VueLointaine;
import com.cinematv.network.ModNetwork;
import com.cinematv.network.MonitorLinkPacket;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Écran de surveillance : toutes ses caméras côte à côte. Clic sur une image : plein écran, on peut l'orienter. Le même s'ouvre
 * en cliquant un moniteur et depuis l'appli Police, pour les écrans reliés à la police.
 */
public class MonitorScreen extends Screen {
    public static final int RANGE = 64;
    private static final int TETE = 28, PIED = 26;
    /** Null depuis l'appli Police : on ne règle pas l'écran à distance. */
    private final BlockPos monitor;
    private final VueClient.Source source;
    private final Screen parent;
    private CompoundTag liste;
    private int ticks, page;

    public MonitorScreen(BlockPos monitor) {
        this(monitor, VueClient.Source.moniteur(monitor), null);
    }

    private MonitorScreen(BlockPos monitor, VueClient.Source source, Screen parent) {
        super(Component.literal("Surveillance"));
        this.monitor = monitor;
        this.source = source;
        this.parent = parent;
    }

    public static MonitorScreen police(long id, Screen parent) {
        return new MonitorScreen(null, VueClient.Source.police(id), parent);
    }

    /** Caméras chargées à moins de 64 blocs, triées par distance (CAM 1 = la plus proche). */
    public static List<BlockPos> cameras(net.minecraft.client.multiplayer.ClientLevel level, BlockPos from) {
        List<BlockPos> out = new ArrayList<>();
        int cx = from.getX() >> 4, cz = from.getZ() >> 4, r = RANGE / 16 + 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (!level.hasChunk(cx + dx, cz + dz)) continue;
                for (BlockEntity be : level.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
                    if (be instanceof ClubDeviceBlockEntity c && c.kind() == ClubDeviceBlock.Kind.CAMERA
                            && c.getBlockPos().distSqr(from) <= RANGE * RANGE) {
                        out.add(c.getBlockPos().immutable());
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(p -> p.distSqr(from)));
        return out;
    }

    /** Colonnes de la mosaïque : 1, 2 ou 3. */
    public static int colonnes(int n) {
        return n <= 1 ? 1 : n <= 4 ? 2 : 3;
    }

    private BlockPos linked() {
        return monitor != null && minecraft.level.getBlockEntity(monitor) instanceof ClubDeviceBlockEntity m ? m.linkedCamera : null;
    }

    private void link(BlockPos cam) {
        ModNetwork.CHANNEL.sendToServer(new MonitorLinkPacket(monitor, cam));
        if (minecraft.level.getBlockEntity(monitor) instanceof ClubDeviceBlockEntity m) m.linkedCamera = cam; // aperçu immédiat
        rebuildWidgets();
    }

    private boolean regle() {
        return monitor != null && liste != null && liste.getBoolean("regle");
    }

    private void demande() {
        Net.toServer(source.action("vue_liste"));
    }

    @Override
    protected void init() {
        if (liste == null) {
            VueClient.liste = null;
            demande();
        }
        int y = height - PIED + 3, n = liste == null ? 0 : cams().size(), pages = Math.max(1, (n + 8) / 9);
        page = Math.min(page, pages - 1);
        addRenderableWidget(Button.builder(Component.literal(parent == null ? "Fermer" : "Retour"), b -> onClose()).bounds(width - 76, y, 70, 20).build());
        if (pages > 1) addRenderableWidget(Button.builder(Component.literal("Page " + (page + 1) + " / " + pages), b -> {
            page = (page + 1) % pages;
            rebuildWidgets();
        }).bounds(width - 150, y, 70, 20).build());
        if (!regle()) return;
        boolean on = liste.getBoolean("police");
        addRenderableWidget(Button.builder(Component.literal(on ? "Relié à la police : oui" : "Relié à la police : non"), b -> {
            CompoundTag t = source.action("vue_police");
            t.putBoolean("on", !on);
            Net.toServer(t);
        }).bounds(6, y, 140, 20).build());
        if (linked() != null) addRenderableWidget(Button.builder(Component.literal("Toutes sur l'écran"), b -> link(null)).bounds(150, y, 110, 20).build());
    }

    private List<BlockPos> cams() {
        return liste == null ? List.of() : VueClient.cameras(liste);
    }

    private String nom(int i) {
        String n = liste.getList("cams", Tag.TAG_COMPOUND).getCompound(i).getString("n");
        return "CAM " + (i + 1) + (n.isEmpty() ? "" : "  " + n);
    }

    @Override
    public void tick() {
        if (++ticks % 40 == 0) demande(); // caméras posées ou retirées entre-temps
        if (VueClient.liste != null && !VueClient.liste.equals(liste)) {
            liste = VueClient.liste;
            rebuildWidgets();
        }
    }

    /** Place de la case i : x, y, largeur, hauteur. */
    private int[] place(int i, int n) {
        int c = colonnes(n), l = (n + c - 1) / c, m = 4;
        int w = Math.min((width - 12 - m * (c - 1)) / c, (height - TETE - PIED - 8 - m * (l - 1)) / l * 16 / 9), h = w * 9 / 16;
        int x0 = (width - c * w - m * (c - 1)) / 2, y0 = TETE + 4 + (height - TETE - PIED - 8 - l * h - m * (l - 1)) / 2;
        return new int[]{x0 + i % c * (w + m), y0 + i / c * (h + m), w, h};
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, width, height, 0xFF0C111B, 0xFF060910);
        g.fillGradient(0, 0, width, TETE, 0xFF1A2232, 0xFF0E131D);
        g.fill(0, TETE, width, TETE + 1, 0xFF2A3346);
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        if (blink) Look.glow(g, 10, 9, 16, 15, 3, 0xFFFF3B30, 3);
        Look.round(g, 10, 9, 16, 15, 3, blink ? 0xFFFF3B30 : 0xFF5A1A18);
        String titre = liste == null || liste.getString("nom").isEmpty() ? "SURVEILLANCE" : liste.getString("nom").toUpperCase();
        g.drawString(font, titre, 22, 10, 0xFFE8ECF2);
        String heure = fr.lapapeterie.temps.Horloge.text(minecraft.level);
        g.drawString(font, heure, width - 10 - font.width(heure), 10, 0xFF6B7891);
        List<BlockPos> l = cams();
        if (l.isEmpty()) g.drawCenteredString(font, liste == null ? "Connexion aux caméras…" : "Aucune caméra à moins de " + RANGE + " blocs de l'écran.", width / 2, height / 2, 0xFF888888);
        int de = page * 9, n = Math.min(9, l.size() - de);
        for (int i = 0; i < n; i++) {
            int[] r = place(i, n);
            BlockPos cam = l.get(de + i);
            boolean dessus = mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[3];
            VueLointaine v = VueClient.image(source, liste.getString("dim"), cam, false);
            image(g, v, r[0], r[1], r[2], r[3]);
            g.fill(r[0], r[1] + r[3] - 12, r[0] + r[2], r[1] + r[3], 0xA0000000);
            g.drawString(font, font.plainSubstrByWidth(nom(de + i), r[2] - 8), r[0] + 4, r[1] + r[3] - 10, 0xFFE8ECF2);
            if (dessus) g.renderOutline(r[0], r[1], r[2], r[3], 0xFF6FA8FF);
            if (regle()) {
                boolean montre = cam.equals(linked());
                String s = montre ? "Sur l'écran" : "Mettre sur l'écran";
                int w = font.width(s) + 8;
                if (montre || dessus) {
                    g.fill(r[0] + r[2] - w, r[1], r[0] + r[2], r[1] + 13, montre ? 0xFF24449C : 0xE01A2232);
                    g.drawString(font, s, r[0] + r[2] - w + 4, r[1] + 3, 0xFFFFFFFF);
                }
            }
        }
        super.render(g, mx, my, pt);
    }

    /** Image d'une caméra, ou ce qui l'empêche. */
    public static void image(GuiGraphics g, VueLointaine v, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF05070B);
        var t = v.texture();
        if (t == null) {
            g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, v.eteinte() ? "PAS DE SIGNAL" : "Connexion…", x + w / 2, y + h / 2 - 4, v.eteinte() ? 0xFFE53935 : 0xFF6B7891);
            return;
        }
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
        g.blit(t, x, y, w, h, 0, 1, 1, -1, 1, 1); // l'image est rangée tête en bas
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        List<BlockPos> l = cams();
        int de = page * 9, n = Math.min(9, l.size() - de);
        for (int i = 0; i < n; i++) {
            int[] r = place(i, n);
            if (mx < r[0] || my < r[1] || mx >= r[0] + r[2] || my >= r[1] + r[3]) continue;
            BlockPos cam = l.get(de + i);
            boolean montre = cam.equals(linked());
            if (regle() && my < r[1] + 13 && mx >= r[0] + r[2] - font.width(montre ? "Sur l'écran" : "Mettre sur l'écran") - 8) link(montre ? null : cam);
            else minecraft.setScreen(new CameraViewScreen(l, de + i, source, liste.getString("dim"), this));
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
