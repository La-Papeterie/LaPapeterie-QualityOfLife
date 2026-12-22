package com.cinematv.client.gui;

import com.cinematv.block.ShopBlockEntity;
import com.cinematv.block.SnackMachineBlockEntity;
import com.cinematv.cinema.Snack;
import com.cinematv.client.cinema.CinemaClient;
import com.cinematv.compat.Eco;
import com.cinematv.compat.EcoBar;
import com.cinematv.network.ModNetwork;
import com.cinematv.network.ShopPacket;
import com.cinematv.shop.CineShop;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Prix des snacks d'une caisse « Cinéma », d'une machine à pop-corn ou d'un distributeur, et entreprise qui touche les ventes. */
public class SnackPricesScreen extends Screen {
    private final Screen parent;
    private final BlockPos pos;
    private final EditBox[] price = new EditBox[Snack.ALL.length];
    private String biz;
    private int top;

    public SnackPricesScreen(Screen parent, BlockPos pos) {
        super(Component.literal("Prix des snacks"));
        this.parent = parent;
        this.pos = pos;
    }

    @Override
    protected void init() {
        var be = minecraft.level.getBlockEntity(pos);
        if (!CineShop.snacks(be)) {
            onClose();
            return;
        }
        int w = 260, x = width / 2 - w / 2, y = top = 46;
        for (Snack s : Snack.ALL) {
            if (be instanceof SnackMachineBlockEntity m && !m.sells(s)) continue;
            EditBox b = new EditBox(font, x + w - 70, y, 66, 16, Component.literal(s.label));
            b.setMaxLength(8);
            b.setHint(Component.literal("Pas vendu"));
            long p = CineShop.price(be, s);
            b.setValue(p > 0 ? Eco.edit(p) : "");
            price[s.ordinal()] = addRenderableWidget(b);
            y += 20;
        }
        if (be instanceof ShopBlockEntity shop) {
            if (biz == null) biz = shop.bizId;
            addRenderableWidget(BizButton.create(x, y + 8, w, "Ventes versées à : ", () -> biz, id -> biz = id));
        }
        addRenderableWidget(Button.builder(Component.literal("Enregistrer"), b -> save()).bounds(width / 2 - 105, height - 28, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Terminé"), b -> onClose()).bounds(width / 2 + 5, height - 28, 100, 20).build());
    }

    private void save() {
        var be = minecraft.level.getBlockEntity(pos);
        if (be instanceof ShopBlockEntity shop) {
            CompoundTag t = shop.settings();
            for (Snack s : Snack.ALL) if (price[s.ordinal()] != null) t.putLong(s.key(), Math.max(0, Eco.parse(price[s.ordinal()].getValue())));
            t.putString("Biz", biz);
            ModNetwork.CHANNEL.sendToServer(ShopPacket.settings(pos, t));
        } else if (EcoBar.isCinema(be)) {
            JsonObject j = new JsonObject();
            j.addProperty("a", "shopset");
            for (Snack s : Snack.ALL) j.addProperty(s.key(), Math.max(0, Eco.parse(price[s.ordinal()].getValue())));
            CinemaClient.send(pos, j);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Look.backdrop(g, width, height, false);
        Look.card(g, children(), 37);
        Look.header(g, font, width, "PRIX DES SNACKS (€)", "Case vide = pas en vente", Look.GOLD);
        int x = width / 2 - 130, y = top;
        for (Snack s : Snack.ALL) {
            if (price[s.ordinal()] == null) continue;
            g.drawString(font, s.label, x + 4, y + 4, Look.TEXT);
            y += 20;
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
