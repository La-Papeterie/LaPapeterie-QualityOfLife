package fr.lapapeterie.vehicules.client.fines;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.ModNetwork;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import fr.lapapeterie.vehicules.fabric.TickEvent;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/**
 * Prend la « photo » du radar : le monde est rendu une fois depuis la position du radar,
 * orienté vers le véhicule, juste avant l'image normale (le joueur ne voit rien).
 * L'image est réduite, légendée, encodée en JPEG puis envoyée au serveur.
 */
public final class RadarCamera {
    public static final int WIDTH = 1280;
    public static final int HEIGHT = 720;

    private static FinePackets.TakePhoto pending;

    private RadarCamera() {}

    public static void request(FinePackets.TakePhoto packet) {
        pending = packet;
    }
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || pending == null) {
            return;
        }
        FinePackets.TakePhoto request = pending;
        pending = null;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        NativeImage shot = capture(minecraft, request, event.renderTickTime);
        if (shot == null) {
            return;
        }
        // Réduction + encodage hors du thread de rendu
        Util.backgroundExecutor().execute(() -> {
            try {
                byte[] jpeg = encode(shot, request);
                minecraft.execute(() -> upload(request.fineId(), jpeg));
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Photo radar impossible à encoder", e);
            } finally {
                shot.close();
            }
        });
    }

    private static NativeImage capture(Minecraft minecraft, FinePackets.TakePhoto request, float partialTick) {
        Entity previousCamera = minecraft.getCameraEntity();
        CameraType previousType = minecraft.options.getCameraType();
        ArmorStand camera = new ArmorStand(EntityType.ARMOR_STAND, minecraft.level);
        camera.setInvisible(true);

        Vec3 target = MtsBridge.positionOf(minecraft.level, request.vehicle());
        target = target == null ? request.target() : target.add(0, 0.8, 0);
        Vec3 eye = request.eye();
        Vec3 dir = target.subtract(eye);
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dir.y, Math.sqrt(dir.x * dir.x + dir.z * dir.z)) * Mth.RAD_TO_DEG);
        camera.setPos(eye.x, eye.y - camera.getEyeHeight(), eye.z);
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.setYHeadRot(yaw);
        camera.setOldPosAndRot();
        camera.yHeadRotO = yaw;

        RenderTarget target3d = minecraft.getMainRenderTarget();
        // Téléobjectif : champ de vision serré sur le véhicule pour reconnaître le conducteur
        int previousFov = minecraft.options.fov().get();
        try {
            minecraft.options.fov().set(30);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.setCameraEntity(camera);
            minecraft.gameRenderer.setRenderHand(false);
            target3d.bindWrite(true);
            minecraft.gameRenderer.renderLevel(partialTick, Util.getNanos(), new PoseStack());
            return Screenshot.takeScreenshot(target3d);
        } catch (Throwable t) {
            LaPapeterieVehicules.LOGGER.warn("Photo radar impossible (shaders ?)", t);
            return null;
        } finally {
            minecraft.options.fov().set(previousFov);
            minecraft.gameRenderer.setRenderHand(true);
            minecraft.setCameraEntity(previousCamera == null ? minecraft.player : previousCamera);
            minecraft.options.setCameraType(previousType);
            target3d.bindWrite(true);
        }
    }

    private static byte[] encode(NativeImage shot, FinePackets.TakePhoto request) throws Exception {
        // Recadrage 16:9 centré puis réduction
        int srcW = shot.getWidth();
        int srcH = shot.getHeight();
        int cropW = Math.min(srcW, srcH * 16 / 9);
        int cropH = cropW * 9 / 16;
        int offX = (srcW - cropW) / 2;
        int offY = (srcH - cropH) / 2;
        // Réduction par moyenne de zone (pas de crénelage), jamais d'agrandissement au-delà de la capture
        int outW = Math.min(WIDTH, cropW), outH = outW * 9 / 16;
        BufferedImage image = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < outH; y++) {
            int sy0 = offY + y * cropH / outH, sy1 = Math.max(sy0 + 1, offY + (y + 1) * cropH / outH);
            for (int x = 0; x < outW; x++) {
                int sx0 = offX + x * cropW / outW, sx1 = Math.max(sx0 + 1, offX + (x + 1) * cropW / outW);
                long r = 0, gg = 0, b = 0, n = 0;
                for (int yy = sy0; yy < sy1 && yy < srcH; yy++)
                    for (int xx = sx0; xx < sx1 && xx < srcW; xx++) {
                        int abgr = shot.getPixelRGBA(xx, yy);
                        r += abgr & 0xFF;
                        gg += (abgr >> 8) & 0xFF;
                        b += (abgr >> 16) & 0xFF;
                        n++;
                    }
                if (n == 0) n = 1;
                image.setRGB(x, y, (int) (r / n) << 16 | (int) (gg / n) << 8 | (int) (b / n));
            }
        }
        final int WIDTH = outW, HEIGHT = outH;
        float ui = HEIGHT / 216f;

        // Bandeau façon cliché radar
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, HEIGHT - Math.round(30 * ui), WIDTH, Math.round(30 * ui));
        g.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, Math.round(11 * ui)));
        g.setColor(new Color(255, 214, 0));
        g.drawString(request.caption1(), Math.round(6 * ui), HEIGHT - Math.round(18 * ui));
        g.setColor(Color.WHITE);
        g.drawString(request.caption2(), Math.round(6 * ui), HEIGHT - Math.round(5 * ui));
        g.dispose();

        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.92F);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static void upload(long fineId, byte[] jpeg) {
        int chunk = FinePackets.PhotoChunk.CHUNK_SIZE;
        int total = (jpeg.length + chunk - 1) / chunk;
        for (int i = 0; i < total; i++) {
            byte[] part = Arrays.copyOfRange(jpeg, i * chunk, Math.min(jpeg.length, (i + 1) * chunk));
            ModNetwork.sendToServer(new FinePackets.PhotoChunk(fineId, i, total, part));
        }
    }
}
