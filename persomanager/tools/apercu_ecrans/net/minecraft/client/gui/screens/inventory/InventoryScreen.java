package net.minecraft.client.gui.screens.inventory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

/** Remplace l'inventaire du jeu : le personnage des écrans, dessiné sans carte graphique. */
public class InventoryScreen extends net.minecraft.client.gui.screens.Screen {
    public InventoryScreen(net.minecraft.world.entity.player.Player p) { super(net.minecraft.network.chat.Component.empty()); }

    public static void renderEntityInInventory(GuiGraphics g, int x, int y, int scale, Quaternionf pose, Quaternionf cam, LivingEntity e) { com.persomanager.client.ApercuEcrans.body(x, y, scale, e); }
}
