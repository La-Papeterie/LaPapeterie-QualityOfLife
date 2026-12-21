package fr.lapapeterie.economie.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.shop.ShopBlockEntity;
import fr.lapapeterie.economie.shop.ShopBlockEntity.Status;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Écrans dynamiques : afficheur client et écran caissier, TPE, monnayeur et voyants du portique. */
public class ShopRenderer implements BlockEntityRenderer<ShopBlockEntity> {
    private static final int BRIGHT = RenderUtil.FULL_BRIGHT;
    private static final int LCD = 0xFF0B1F14;
    private static final int GREEN = 0x5CFF9A;
    private static final int AMBER = 0xFFB52E;
    private static final int RED = 0xFF5050;

    private final Font font;

    public ShopRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    /** Ce qu'affiche un écran relié à une caisse. */
    private enum Show { IDLE, WAITING, PAID, REFUSED }

    private static Show show(@Nullable ShopBlockEntity caisse, Level level) {
        if (caisse == null) {
            return Show.IDLE;
        }
        long age = level.getGameTime() - caisse.getStatusTime();
        return switch (caisse.getStatus()) {
            case PAID -> age < 100 ? Show.PAID : Show.IDLE;
            case REFUSED -> age < 60 ? Show.REFUSED : caisse.getCart().isEmpty() ? Show.IDLE : Show.WAITING;
            case WAITING -> Show.WAITING;
            default -> Show.IDLE;
        };
    }

    @Override
    public void render(ShopBlockEntity shop, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = shop.getLevel();
        if (level == null) {
            return;
        }
        Direction facing = shop.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        pose.pushPose();
        RenderUtil.faceFront(pose, facing);
        switch (shop.kind()) {
            case CAISSE -> renderCaisse(shop, level, pose, buffers, light, true);
            case CAISSE_AUTO -> {
                // Grand écran en haut de la borne, TPE sur le module de paiement
                pose.pushPose();
                // écran du modèle : y 22,5..31 px, face avant z = 6 px ; l'afficheur (0,46 de haut) doit tenir dedans
                pose.translate(0, 1.122F, 0.256F);
                pose.scale(1.1F, 1.1F, 1.1F);
                renderCaisse(shop, level, pose, buffers, light, false);
                pose.popPose();
                pose.pushPose();
                pose.translate(0, 13 / 16F, 4 / 16F);
                renderTpe(shop, level, pose, buffers, light);
                pose.popPose();
            }
            case CAISSE_TPE -> {
                renderCaisse(shop, level, pose, buffers, light, true);
                // TPE intégré, posé à droite de la caisse (même modèle réduit à 65 %)
                pose.pushPose();
                pose.translate(-0.497F, 0, -0.03125F);
                pose.scale(0.65F, 0.65F, 0.65F);
                pose.translate(0, 0, 0.03125F);
                renderTpe(shop, level, pose, buffers, light);
                pose.popPose();
            }
            case TPE -> renderTpe(linked(shop, level), level, pose, buffers, light);
            case MONNAYEUR -> renderMonnayeur(linked(shop, level), level, pose, buffers, light);
            case PORTIQUE -> renderGate(shop, level, pose, buffers, light);
        }
        pose.popPose();
    }

    @Nullable
    private static ShopBlockEntity linked(ShopBlockEntity shop, Level level) {
        return shop.getLink() != null && level.getBlockEntity(shop.getLink()) instanceof ShopBlockEntity c ? c : null;
    }

    private void renderCaisse(ShopBlockEntity caisse, Level level, PoseStack pose, MultiBufferSource buffers, int light, boolean cashierScreen) {
        Show show = show(caisse, level);
        // Afficheur client (face avant du panneau)
        float z = -0.122F;
        RenderUtil.rect(pose, buffers, -0.29F, 0.27F, 0.29F, 0.73F, z, LCD, BRIGHT);
        float tz = z + 0.002F;
        String name = caisse.getShopName().isEmpty() ? (caisse.getBusinessName().isEmpty() ? "CAISSE" : caisse.getBusinessName()) : caisse.getShopName();
        RenderUtil.text(pose, buffers, font, fit(name.toUpperCase(Locale.ROOT), 0.54F, 0.045F), 0, 0.71F, tz, 0.045F, 0xA0C8B0, 1, BRIGHT);
        switch (show) {
            case IDLE -> {
                RenderUtil.text(pose, buffers, font, "BIENVENUE", 0, 0.54F, tz, 0.075F, GREEN, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, "Passez vos articles", 0, 0.40F, tz, 0.04F, 0x7FB894, 1, BRIGHT);
            }
            case WAITING -> {
                RenderUtil.text(pose, buffers, font, caisse.getCart().size() + " ARTICLE" + (caisse.getCart().size() > 1 ? "S" : ""), 0, 0.63F, tz, 0.04F, 0xA0C8B0, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, fit(MoneyFormat.format(caisse.total()), 0.54F, 0.1F), 0, 0.55F, tz, 0.1F, AMBER, 1, BRIGHT);
                if (level.getGameTime() / 20 % 2 == 0) {
                    RenderUtil.text(pose, buffers, font, "CARTE OU ESPÈCES", 0, 0.36F, tz, 0.04F, GREEN, 1, BRIGHT);
                }
            }
            case PAID -> {
                RenderUtil.text(pose, buffers, font, "✔ PAYÉ", 0, 0.57F, tz, 0.08F, GREEN, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, MoneyFormat.format(caisse.getLastTotal()) + " — Merci !", 0, 0.40F, tz, 0.04F, 0xA0C8B0, 1, BRIGHT);
            }
            case REFUSED -> {
                RenderUtil.text(pose, buffers, font, "✖ REFUSÉ", 0, 0.57F, tz, 0.08F, RED, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, fit(caisse.getStatusText(), 0.54F, 0.04F), 0, 0.40F, tz, 0.04F, 0xE0A0A0, 1, BRIGHT);
            }
        }

        if (!cashierScreen) {
            return;
        }
        // Écran du caissier (face arrière)
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        z = 0.253F;
        tz = z + 0.002F;
        RenderUtil.rect(pose, buffers, -0.29F, 0.27F, 0.29F, 0.73F, z, 0xFF101826, BRIGHT);
        RenderUtil.text(pose, buffers, font, fit(caisse.getCustomerName().isEmpty() ? "Aucun client" : caisse.getCustomerName(), 0.54F, 0.04F),
                -0.27F, 0.71F, tz, 0.04F, 0x9FC3FF, 0, BRIGHT);
        List<ShopBlockEntity.Line> cart = caisse.getCart();
        float y = 0.65F;
        int from = Math.max(0, cart.size() - 5);
        for (int i = from; i < cart.size(); i++) {
            String price = MoneyFormat.format(cart.get(i).cents());
            RenderUtil.text(pose, buffers, font, fit(cart.get(i).label(), 0.32F, 0.035F), -0.27F, y, tz, 0.035F, 0xE0E0E0, 0, BRIGHT);
            RenderUtil.text(pose, buffers, font, price, 0.27F, y, tz, 0.035F, 0xE0E0E0, 2, BRIGHT);
            y -= 0.05F;
        }
        RenderUtil.rect(pose, buffers, -0.27F, 0.34F, 0.27F, 0.345F, tz, 0xFF5A6A80, BRIGHT);
        RenderUtil.text(pose, buffers, font, "TOTAL", -0.27F, 0.325F, tz, 0.045F, 0xFFFFFF, 0, BRIGHT);
        int color = show == Show.PAID ? GREEN : show == Show.REFUSED ? RED : AMBER;
        RenderUtil.text(pose, buffers, font, MoneyFormat.format(show == Show.PAID ? caisse.getLastTotal() : caisse.total()), 0.27F, 0.325F, tz, 0.045F, color, 2, BRIGHT);
        pose.popPose();
    }

    private void renderTpe(@Nullable ShopBlockEntity caisse, Level level, PoseStack pose, MultiBufferSource buffers, int light) {
        float z = 0.0645F;
        float tz = z + 0.002F;
        RenderUtil.rect(pose, buffers, -0.15F, 0.22F, 0.15F, 0.35F, z, 0xFF9DB89E, BRIGHT);
        Show show = show(caisse, level);
        switch (show) {
            case IDLE -> RenderUtil.text(pose, buffers, font, caisse == null ? "NON RELIÉ" : "BONJOUR", 0, 0.305F, tz, 0.035F, 0x1F3A22, 1, BRIGHT);
            case WAITING -> {
                RenderUtil.text(pose, buffers, font, fit(MoneyFormat.format(caisse.total()), 0.27F, 0.045F), 0, 0.325F, tz, 0.045F, 0x0E2010, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, "INSÉREZ CARTE", 0, 0.265F, tz, 0.025F, 0x1F3A22, 1, BRIGHT);
            }
            case PAID -> RenderUtil.text(pose, buffers, font, "ACCEPTÉ ✔", 0, 0.305F, tz, 0.035F, 0x0E6B1E, 1, BRIGHT);
            case REFUSED -> RenderUtil.text(pose, buffers, font, "REFUSÉ", 0, 0.305F, tz, 0.035F, 0x9B1C1C, 1, BRIGHT);
        }
        // Clavier
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 3; col++) {
                float x1 = -0.12F + col * 0.085F;
                float y1 = 0.185F - row * 0.038F;
                int key = row == 3 ? (col == 0 ? 0xFFC0392B : col == 2 ? 0xFF27AE60 : 0xFFD0D0D0) : 0xFFD0D0D0;
                RenderUtil.rect(pose, buffers, x1, y1, x1 + 0.07F, y1 + 0.03F, z, key, light);
            }
        }
    }

    private void renderMonnayeur(@Nullable ShopBlockEntity caisse, Level level, PoseStack pose, MultiBufferSource buffers, int light) {
        float z = 0.252F;
        float tz = z + 0.002F;
        RenderUtil.rect(pose, buffers, -0.3F, 0.56F, 0.3F, 0.82F, z, LCD, BRIGHT);
        RenderUtil.text(pose, buffers, font, "ESPÈCES", 0, 0.8F, tz, 0.04F, 0xA0C8B0, 1, BRIGHT);
        Show show = show(caisse, level);
        switch (show) {
            case IDLE -> RenderUtil.text(pose, buffers, font, caisse == null ? "NON RELIÉ" : "EN ATTENTE", 0, 0.70F, tz, 0.055F, GREEN, 1, BRIGHT);
            case WAITING -> {
                RenderUtil.text(pose, buffers, font, fit(MoneyFormat.format(caisse.total()), 0.56F, 0.08F), 0, 0.72F, tz, 0.08F, AMBER, 1, BRIGHT);
                RenderUtil.text(pose, buffers, font, "Clic droit pour payer", 0, 0.62F, tz, 0.035F, 0x7FB894, 1, BRIGHT);
            }
            case PAID -> RenderUtil.text(pose, buffers, font, "MONNAIE RENDUE", 0, 0.70F, tz, 0.05F, GREEN, 1, BRIGHT);
            case REFUSED -> RenderUtil.text(pose, buffers, font, "INSUFFISANT", 0, 0.70F, tz, 0.055F, RED, 1, BRIGHT);
        }
        // Fente à billets, fente à pièces, bac de monnaie
        RenderUtil.rect(pose, buffers, -0.22F, 0.44F, 0.12F, 0.48F, z, 0xFF111111, light);
        RenderUtil.text(pose, buffers, font, "BILLETS", -0.05F, 0.53F, tz, 0.03F, 0xCCCCCC, 1, light);
        RenderUtil.rect(pose, buffers, 0.17F, 0.42F, 0.2F, 0.5F, z, 0xFF111111, light);
        RenderUtil.rect(pose, buffers, -0.22F, 0.1F, 0.22F, 0.24F, z, 0xFF1A1A1A, light);
        RenderUtil.text(pose, buffers, font, "MONNAIE", 0, 0.29F, tz, 0.03F, 0xCCCCCC, 1, light);
    }

    private void renderGate(ShopBlockEntity gate, Level level, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean alarm = gate.getAlarmUntil() > level.getGameTime();
        boolean blink = level.getGameTime() / 4 % 2 == 0;
        int color = alarm ? (blink ? 0xFFFF2020 : 0xFF600000) : 0xFF1F8A4C;
        for (float side : new float[]{-0.4375F, 0.4375F}) {
            for (float z : new float[]{0.096F, -0.096F}) {
                RenderUtil.rect(pose, buffers, side - 0.025F, 0.15F, side + 0.025F, 0.9F, z, color, BRIGHT);
            }
        }
    }

    private String fit(String text, float maxWidth, float size) {
        return font.plainSubstrByWidth(text, (int) (maxWidth / size * 9.0F));
    }

    @Override
    public boolean shouldRenderOffScreen(ShopBlockEntity shop) {
        return shop.kind() == fr.lapapeterie.economie.shop.ShopKind.CAISSE_AUTO;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
