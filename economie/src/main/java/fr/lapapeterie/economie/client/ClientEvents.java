package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.client.render.ShelfRenderer;
import fr.lapapeterie.economie.client.render.ShopRenderer;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.AtmStatePacket;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.network.ShopStatePacket;
import fr.lapapeterie.economie.registry.ModBlockEntities;
import fr.lapapeterie.economie.shop.Antivol;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.network.chat.Component;

/** Initialisation côté client (Fabric) : rendus des magasins, paquets et infobulle antivol. */
public final class ClientEvents implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModBlockEntities.SHOP.get(), ShopRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.SHELF.get(), ShelfRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.FRIDGE.get(), ShelfRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.ATM_STATE, (client, handler, buf, sender) -> {
            AtmStatePacket packet = new AtmStatePacket(buf);
            client.execute(() -> ClientPacketHandler.handleAtm(packet));
        });
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.SHOP_STATE, (client, handler, buf, sender) -> {
            ShopStatePacket packet = new ShopStatePacket(buf);
            client.execute(() -> ClientPacketHandler.handleShop(packet));
        });

        ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
            Antivol.Tag tag = Antivol.get(stack);
            if (tag != null) {
                lines.add(Component.literal("🔒 Antivol — " + MoneyFormat.format(tag.unitPrice()) + " l'unité")
                        .withStyle(ChatFormatting.RED));
                lines.add(Component.literal("Non payé · " + tag.shopName()).withStyle(ChatFormatting.DARK_GRAY));
            }
        });
    }
}
