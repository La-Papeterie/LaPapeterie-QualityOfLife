package com.persomanager.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EntityType;

public final class ClientModEvents implements ClientModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        ClientNet.register();
        ClothingLayer.registerDefinitions();
        var hood = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping("key.persomanager.hood", org.lwjgl.glfw.GLFW.GLFW_KEY_H, "key.categories.persomanager"));
        var cap = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping("key.persomanager.cap", org.lwjgl.glfw.GLFW.GLFW_KEY_F8, "key.categories.persomanager"));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (hood.consumeClick()) if (mc.player != null) ClientNet.toggleWorn(0);
            while (cap.consumeClick()) if (mc.player != null) ClientNet.toggleWorn(1);
        });
        for (var en : com.persomanager.clothing.Clothes.TINT.entrySet()) { // déclinaisons de couleur : calque 1 de l'icône teint
            int c = en.getValue();
            net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((s, i) -> i == 1 ? c : -1, com.persomanager.clothing.Clothes.BY_ID.get(en.getKey()).get());
        }
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> ClientEvents.onLogout());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof PlayerRenderer r) {
                helper.register(new HeadLayer<>(r));
                helper.register(new BustLayer(r));
                helper.register(new HairLayer(r));
                helper.register(new MouthLayer<>(r));
                helper.register(new ClothingLayer<>(r, ctx.getModelSet(), r.getModel().slim));
            } else if (type != EntityType.ARMOR_STAND && renderer.getModel() instanceof HumanoidModel) {
                // Toutes les entités au modèle humanoïde (zombies, PNJ d'autres mods…)
                LivingEntityRenderer lr = renderer;
                helper.register(new BustLayer(lr));
                helper.register(new HairLayer(lr));
                helper.register(new ClothingLayer(lr, ctx.getModelSet(), false));
            }
        });
    }
}
