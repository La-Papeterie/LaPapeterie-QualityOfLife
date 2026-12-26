package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.LampBlockEntity;
import com.electricity.client.model.Models;
import com.electricity.create.CreateClient;
import com.electricity.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public class ElectricityClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Models.init();
        DeviceHints.init();
        CreateClient.init();
        com.electricity.client.bord.BordClient.init();
        BlockEntityRenderers.register(ElectricityMod.OUTLET_ENTITY, ctx -> new OutletRenderer());
        if (com.electricity.eau.Eau.LIQUIDS) BlockEntityRenderers.register(com.electricity.eau.Eau.ENTITE, ctx -> new EauRenderer());
        BlockEntityRenderers.register(ElectricityMod.SHUTTER_ENTITY, ctx -> new ShutterRenderer());
        BlockEntityRenderers.register(ElectricityMod.PYLON_ENTITY, ctx -> new PylonRenderer());
        MenuScreens.register(ElectricityMod.FURNACE_MENU, FurnaceScreen::new);

        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> { if (be instanceof LampBlockEntity l) LightPass.LAMPS.add(l); });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> { if (be instanceof LampBlockEntity l) LightPass.LAMPS.remove(l); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> LightPass.clear());
        ClientTickEvents.END_CLIENT_TICK.register(GridView::tick);
        FixedLights.init();
        WorldRenderEvents.START.register(ctx -> LightPass.begin(ctx.camera().getPosition(), ctx.projectionMatrix(), ctx.matrixStack().last().pose()));

        ClientPlayNetworking.registerGlobalReceiver(Net.VIEW, (mc, h, buf, rs) -> GridView.receive(buf));
        ClientPlayNetworking.registerGlobalReceiver(Net.DOWN, (mc, h, buf, rs) -> {
            CompoundTag t = buf.readNbt();
            if (t != null) mc.execute(() -> receive(mc, t));
        });
        if (com.electricity.compat.Phone.LOADED) com.electricity.compat.PhoneClient.init();
        if (com.electricity.compat.Cinema.LOADED) com.electricity.compat.ClubLights.init();
    }

    private static void receive(Minecraft mc, CompoundTag t) {
        switch (t.getString("a")) {
            case "panel" -> {
                if (mc.screen instanceof PanelScreen s && s.pos == t.getLong("pos")) s.update(t);
                else if (mc.screen instanceof EquipScreen s && s.pos == t.getLong("pos")) s.update(t);
                else if (t.getBoolean("open")) mc.setScreen(t.getString("kind").equals("PANEL") ? new PanelScreen(t) : new EquipScreen(t));
            }
            case "lamp" -> mc.setScreen(new LampScreen(BlockPos.of(t.getLong("pos"))));
            case "reseau" -> ReseauWin.recoit(t);
            case "eau" -> EauWin.recoit(t);
            case "incident" -> { // visible seulement devant un ordinateur
                if (!(mc.screen instanceof com.minephone.client.pc.ComputerScreen)) return;
                com.minephone.client.ClientEco.lastMsg = "Réseau électrique · " + t.getString("n") + "\n" + t.getString("t");
                com.minephone.client.ClientEco.lastMsgAt = System.currentTimeMillis();
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(ElectricityMod.BREAKER, 0.8F, 0.7F));
                ReseauWin.incident();
            }
            case "bord" -> com.electricity.client.bord.BordClient.receive(t);
            case "hue" -> { if (com.electricity.compat.Phone.LOADED) com.electricity.compat.PhoneClient.receive(t); }
            default -> {}
        }
    }

    /** Envoie une commande au serveur. */
    public static void send(String action, CompoundTag t) {
        t.putString("a", action);
        var b = PacketByteBufs.create();
        b.writeNbt(t);
        ClientPlayNetworking.send(Net.UP, b);
    }
}
