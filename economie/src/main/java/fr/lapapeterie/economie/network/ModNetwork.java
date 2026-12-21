package fr.lapapeterie.economie.network;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.bank.AtmService;
import fr.lapapeterie.economie.shop.ShopService;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Réseau Fabric : un canal par paquet, mêmes paquets que la version Forge. */
public final class ModNetwork {
    public static final ResourceLocation ATM_STATE = id("atm_state");
    public static final ResourceLocation ATM_ACTION = id("atm_action");
    public static final ResourceLocation SHOP_STATE = id("shop_state");
    public static final ResourceLocation SHOP_ACTION = id("shop_action");

    private ModNetwork() {}

    private static ResourceLocation id(String path) {
        return new ResourceLocation(LaPapeterieEconomie.MODID, path);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ATM_ACTION, (server, player, handler, buf, sender) -> {
            AtmActionPacket packet = new AtmActionPacket(buf);
            server.execute(() -> AtmService.handle(player, packet));
        });
        ServerPlayNetworking.registerGlobalReceiver(SHOP_ACTION, (server, player, handler, buf, sender) -> {
            ShopActionPacket packet = new ShopActionPacket(buf);
            server.execute(() -> ShopService.handle(player, packet));
        });
    }

    public static void sendTo(ServerPlayer player, Object message) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ResourceLocation channel;
        if (message instanceof AtmStatePacket packet) {
            packet.encode(buf);
            channel = ATM_STATE;
        } else if (message instanceof ShopStatePacket packet) {
            packet.encode(buf);
            channel = SHOP_STATE;
        } else {
            throw new IllegalArgumentException("Paquet serveur inconnu : " + message);
        }
        ServerPlayNetworking.send(player, channel, buf);
    }

    public static void sendToServer(Object message) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ResourceLocation channel;
        if (message instanceof AtmActionPacket packet) {
            packet.encode(buf);
            channel = ATM_ACTION;
        } else if (message instanceof ShopActionPacket packet) {
            packet.encode(buf);
            channel = SHOP_ACTION;
        } else {
            throw new IllegalArgumentException("Paquet client inconnu : " + message);
        }
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(channel, buf);
    }
}
