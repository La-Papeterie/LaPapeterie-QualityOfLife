package com.cinematv.client.gui;

import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.NamedDevice;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.network.ConfigureVideoScreenPacket;
import com.cinematv.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Réglages d'un "Screen" : taille de l'image et table DJ dont il affiche la fenêtre vidéo. */
public class VideoScreenConfigScreen extends Screen {
    private final BlockPos pos;
    private int w, h;
    /** Courbure, noirs OLED, couleurs, netteté, lueur (%), fluidité (0 ou 1). */
    private int[] pic;
    private static final String[] PIC = {"Courbure", "Noirs OLED", "Couleurs", "Netteté", "Lueur autour"};
    private BlockPos booth;
    private final List<BlockPos> booths = new ArrayList<>();

    public VideoScreenConfigScreen(BlockPos pos) {
        super(Component.literal("Screen"));
        this.pos = pos;
    }

    private VideoScreenBlockEntity be() {
        return minecraft.level.getBlockEntity(pos) instanceof VideoScreenBlockEntity v ? v : null;
    }

    @Override
    protected void init() {
        VideoScreenBlockEntity be = be();
        if (be == null) {
            onClose();
            return;
        }
        if (booths.isEmpty()) {
            w = be.width;
            h = be.height;
            booth = be.booth;
            for (BlockPos d : ClubDeviceBlockEntity.CLIENT_DJ) if (d.distSqr(pos) < 96 * 96) booths.add(d);
            booths.sort(java.util.Comparator.comparingDouble(d -> d.distSqr(pos)));
        }
        if (pic == null) pic = new int[]{be.curve, be.look.oled(), be.look.vivid(), be.look.sharp(), be.look.glow(), be.look.smooth() ? 1 : 0};
        int bw = Math.min(220, width / 2 - 20), cx = width / 2 - bw / 2 - 6, y = 50, px = width / 2 + 6;
        for (int i = 0; i < 5; i++) {
            int k = i;
            addRenderableWidget(new AbstractSliderButton(px, 50 + i * 24, bw, 20, Component.empty(), pic[k] / 100.0) {
                { updateMessage(); }
                @Override protected void updateMessage() { setMessage(Component.literal(PIC[k] + " : " + Math.round(value * 100) + " %")); }
                @Override protected void applyValue() { pic[k] = (int) Math.round(value * 100); send(); }
            });
        }
        addRenderableWidget(Button.builder(Component.literal("Fluidité maximale : " + (pic[5] != 0 ? "oui" : "non")), b -> {
            pic[5] ^= 1;
            send();
            rebuildWidgets();
        }).bounds(px, 50 + 5 * 24, bw, 20).build());
        int max = be.maxSize();
        addRenderableWidget(new AbstractSliderButton(cx - bw / 2, y, bw, 20, Component.empty(), (w - 1) / (double) (max - 1)) {
            { updateMessage(); }
            @Override protected void updateMessage() { setMessage(Component.literal("Largeur : " + (1 + (int) Math.round(value * (max - 1))) + " blocs")); }
            @Override protected void applyValue() { w = 1 + (int) Math.round(value * (max - 1)); send(); }
        });
        y += 24;
        addRenderableWidget(new AbstractSliderButton(cx - bw / 2, y, bw, 20, Component.empty(), (h - 1) / (double) (max - 1)) {
            { updateMessage(); }
            @Override protected void updateMessage() { setMessage(Component.literal("Hauteur : " + (1 + (int) Math.round(value * (max - 1))) + " blocs")); }
            @Override protected void applyValue() { h = 1 + (int) Math.round(value * (max - 1)); send(); }
        });
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("Format 16:9 (selon la largeur)"), b -> {
            h = Math.max(1, Math.round(w * 9 / 16f));
            send();
            rebuildWidgets();
        }).bounds(cx - bw / 2, y, bw, 20).build());
        y += 34;
        addRenderableWidget(Button.builder(Component.literal(boothLabel()), b -> {
            int i = booth == null ? -1 : booths.indexOf(booth);
            i++;
            booth = i >= booths.size() ? null : booths.get(i);
            send();
            rebuildWidgets();
        }).bounds(cx - bw / 2, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Terminé"), b -> onClose())
                .bounds(width / 2 - 50, height - 28, 100, 20).build());
    }

    private String boothLabel() {
        if (booth == null) return "Source : table DJ la plus proche";
        return "Source : " + NamedDevice.displayName(minecraft.level, booth) + " (" + booth.toShortString() + ")";
    }

    private void send() {
        VideoScreenBlockEntity be = be();
        if (be == null) return;
        be.width = w;
        be.height = h;
        be.booth = booth;
        be.curve = pic[0];
        be.look = new com.minephone.client.web.Look(pic[1], pic[2], pic[3], pic[5] != 0, pic[4]);
        ModNetwork.CHANNEL.sendToServer(new ConfigureVideoScreenPacket(pos, w, h, booth, pic));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Look.backdrop(g, width, height, true);
        Look.card(g, children(), 37);
        Look.header(g, font, width, be() != null && be().imax() ? "ÉCRAN IMAX" : "SCREEN", "Lier aussi avec l'outil de réglage : accroupi + clic sur l'écran, puis clic sur la table", Look.BLUE);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
