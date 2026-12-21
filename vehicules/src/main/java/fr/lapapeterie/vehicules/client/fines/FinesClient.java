package fr.lapapeterie.vehicules.client.fines;

import com.mojang.blaze3d.platform.NativeImage;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.FineView;
import fr.lapapeterie.vehicules.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** État côté client des avis de contravention et cache des photos. */
public final class FinesClient {
    public static List<FineView> mine = new ArrayList<>();
    public static List<FineView> police = new ArrayList<>();
    public static boolean isPolice;
    public static String message = "";
    public static boolean error;
    /** Décalage entre l'horloge du serveur et celle du client. */
    public static long serverOffset;
    /** Incrémenté à chaque mise à jour : les vues s'en servent pour se rafraîchir. */
    public static int revision;

    /** Notification « téléphone » (fournie par l'intégration MinePhone si elle est présente). */
    @Nullable
    public static BiConsumer<String, String> phoneNotifier;

    private enum PhotoState { LOADING, READY, NONE }

    private record Photo(PhotoState state, @Nullable ResourceLocation texture, int width, int height) {}

    private static final Map<Long, Photo> PHOTOS = new HashMap<>();

    private FinesClient() {}

    public static long serverNow() {
        return System.currentTimeMillis() + serverOffset;
    }

    public static void receive(FinePackets.FinesList packet) {
        mine = packet.mine();
        police = packet.police();
        isPolice = packet.isPolice();
        message = packet.message();
        error = packet.error();
        serverOffset = packet.serverNow() - System.currentTimeMillis();
        revision++;
        if (packet.open()) {
            Minecraft.getInstance().setScreen(new FinesScreen());
        }
    }

    public static void notice(String title, String body) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone")) {
            minecraft.player.sendSystemMessage(Component.literal("✉ " + title + " : ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(body).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(phoneNotifier != null || net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone") ? "  (appli Amendes)" : "  (/amendes)").withStyle(ChatFormatting.GRAY)));
        }
        if (phoneNotifier != null) {
            try {
                phoneNotifier.accept(title, body);
            } catch (RuntimeException e) {
                LaPapeterieVehicules.LOGGER.debug("Notification MinePhone impossible", e);
            }
        }
        requestList();
    }

    public static void requestList() {
        ModNetwork.sendToServer(new FinePackets.RequestList(false));
    }

    public static void action(long fineId, FinePackets.Action.Kind kind, String text) {
        ModNetwork.sendToServer(new FinePackets.Action(fineId, kind, text));
    }

    // ------------------------------------------------------------------ Photos

    /** Texture de la photo, ou null (chargement en cours ou pas de photo). Lance le téléchargement si besoin. */
    @Nullable
    public static ResourceLocation photo(FineView fine) {
        Photo photo = PHOTOS.get(fine.id());
        if (photo == null && fine.hasPhoto()) {
            PHOTOS.put(fine.id(), new Photo(PhotoState.LOADING, null, 0, 0));
            ModNetwork.sendToServer(new FinePackets.RequestPhoto(fine.id()));
            return null;
        }
        return photo != null && photo.state() == PhotoState.READY ? photo.texture() : null;
    }

    public static boolean photoLoading(long fineId) {
        Photo photo = PHOTOS.get(fineId);
        return photo != null && photo.state() == PhotoState.LOADING;
    }

    public static void receivePhoto(long fineId, byte[] jpeg) {
        Photo old = PHOTOS.remove(fineId);
        if (old != null && old.texture() != null) {
            Minecraft.getInstance().getTextureManager().release(old.texture());
        }
        if (jpeg.length == 0) {
            PHOTOS.put(fineId, new Photo(PhotoState.NONE, null, 0, 0));
            return;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(jpeg));
            if (image == null) {
                PHOTOS.put(fineId, new Photo(PhotoState.NONE, null, 0, 0));
                return;
            }
            NativeImage nativeImage = new NativeImage(image.getWidth(), image.getHeight(), false);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getRGB(x, y);
                    // NativeImage attend de l'ABGR
                    int abgr = 0xFF000000 | ((argb & 0xFF) << 16) | (argb & 0xFF00) | ((argb >> 16) & 0xFF);
                    nativeImage.setPixelRGBA(x, y, abgr);
                }
            }
            ResourceLocation id = Minecraft.getInstance().getTextureManager()
                    .register("lapapeterie_amende_" + fineId, new DynamicTexture(nativeImage));
            PHOTOS.put(fineId, new Photo(PhotoState.READY, id, image.getWidth(), image.getHeight()));
        } catch (Exception e) {
            LaPapeterieVehicules.LOGGER.warn("Photo de l'avis n° {} illisible", fineId, e);
            PHOTOS.put(fineId, new Photo(PhotoState.NONE, null, 0, 0));
        }
    }

    public static void clear() {
        for (Photo photo : PHOTOS.values()) {
            if (photo.texture() != null) {
                Minecraft.getInstance().getTextureManager().release(photo.texture());
            }
        }
        PHOTOS.clear();
        mine = new ArrayList<>();
        police = new ArrayList<>();
        message = "";
    }
}
