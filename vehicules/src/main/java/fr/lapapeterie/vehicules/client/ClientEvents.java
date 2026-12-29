package fr.lapapeterie.vehicules.client;

import fr.lapapeterie.vehicules.client.fines.FinesClient;
import fr.lapapeterie.vehicules.client.fines.RadarCamera;
import fr.lapapeterie.vehicules.client.render.PompeRenderer;
import fr.lapapeterie.vehicules.client.render.PriceBoardRenderer;
import fr.lapapeterie.vehicules.fabric.RegisterGuiOverlaysEvent;
import fr.lapapeterie.vehicules.fabric.TickEvent;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Initialisation côté client (Fabric). */
public final class ClientEvents implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModNetwork.registerClient();
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.renderer.RenderType.cutout(),
                fr.lapapeterie.vehicules.registry.ModBlocks.RADAR.get(), fr.lapapeterie.vehicules.registry.ModBlocks.PREFECTURE.get());
        BlockEntityRenderers.register(ModBlockEntities.POMPE.get(), PompeRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.TOTEM.get(), PriceBoardRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.PEDAGO.get(), fr.lapapeterie.vehicules.client.render.PedagoRenderer::new);

        BlockEntityRenderers.register(ModBlockEntities.TAS.get(), fr.lapapeterie.vehicules.client.render.TasRenderer::new);

        RegisterGuiOverlaysEvent overlays = new RegisterGuiOverlaysEvent();
        FlashOverlay.ModEvents.registerOverlays(overlays);
        HudRenderCallback.EVENT.register((graphics, partialTick) -> overlays.overlays.forEach(overlay ->
                overlay.render(null, graphics, partialTick, graphics.guiWidth(), graphics.guiHeight())));

        for (var key : SpeedHud.KEYS) net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(key);
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(BordClient.TOUCHE);
        HudRenderCallback.EVENT.register((graphics, partialTick) -> Compteur.render(graphics, graphics.guiWidth(), graphics.guiHeight()));
        HudRenderCallback.EVENT.register((graphics, partialTick) -> SpeedHud.render(graphics, graphics.guiWidth(), graphics.guiHeight()));

        for (var key : EnginsClient.KEYS) net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(key);
        HudRenderCallback.EVENT.register((graphics, partialTick) -> EnginsClient.render(graphics, graphics.guiWidth(), graphics.guiHeight()));
        HudRenderCallback.EVENT.register((graphics, partialTick) -> PompiersClient.jauge(graphics, graphics.guiWidth(), graphics.guiHeight()));
        fr.lapapeterie.vehicules.pompiers.TuyauItem.cherche = PompiersClient::cherche;
        // MTS a chargé ses packs à coup sûr : sur un serveur, la définition du canon est aussi lue chez le joueur.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> fr.lapapeterie.vehicules.pompiers.Citerne.retireFumee());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(PompiersClient::dessine);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(PointsClient::dessine);
        CarPlayVue.init();
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(CarPlayVue::dessine);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(Tableau::dessine);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(Retros::dessine);
        fr.lapapeterie.qualityoflife.client.Visee.devant = () -> CarPlayVue.texte() != null ? CarPlayVue.texte() : PointsClient.texte();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            EnginsClient.tick();
            PompiersClient.tick();
            PointsClient.tick();
            CarPlayVue.tick();
            Compteur.tick();
            Tableau.tick();
            BordClient.tick();
            DeuxRoues.tick();
            SpeedHud.tick();
            FlashOverlay.ForgeEvents.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
            // shortcut: Forge prend la photo au début de l'image (RenderTickEvent START) ; ici en fin de tick client, hors rendu.
            RadarCamera.onRenderTick(new TickEvent.RenderTickEvent(TickEvent.Phase.START, client.getFrameTime()));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            FinesClient.clear();
            SpeedHud.clear();
            BordClient.oublie();
            PompiersClient.oublie();
            CarPlayVue.oublie();
            Tableau.oublie();
            Retros.vide();
        });
    }

    /** Une clé de véhicule dans la main principale. */
    public static boolean cle() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p != null && p.getMainHandItem().getItem() instanceof fr.lapapeterie.vehicules.item.CleItem;
    }
}
