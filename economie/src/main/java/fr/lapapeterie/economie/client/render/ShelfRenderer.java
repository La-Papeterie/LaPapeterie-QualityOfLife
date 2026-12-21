package fr.lapapeterie.economie.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.economie.block.ShelfBlock;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.shop.ShelfBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Articles en rayon : plus il y a de stock, plus la case est remplie (jusqu'à 9 exemplaires visibles).
 * Prix sur la réglette, et fiche de l'article quand on vise la case.
 */
public class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity> {
    private static final float[] SPREAD = {0.0F, -0.085F, 0.085F};

    private final Font font;
    private final ItemRenderer items;

    public ShelfRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
        this.items = context.getItemRenderer();
    }

    /** Exemplaires visibles selon le stock : 64 et plus = case pleine, la case se vide sous 10. */
    public static int visible(int count) {
        if (count <= 0) {
            return 0;
        }
        return count >= 64 ? 9 : Math.max(1, Math.min(9, (count + 6) / 7));
    }

    private static float columnX(int col) {
        return -0.5F + 1 / 16F + (col + 0.5F) * (14 / 16F / 3);
    }

    @Override
    public void render(ShelfBlockEntity shelf, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = shelf.getBlockState().getValue(ShelfBlock.FACING);
        pose.pushPose();
        RenderUtil.faceFront(pose, facing);
        int aimed = aimedSlot(shelf);
        fr.lapapeterie.economie.shop.ShelfStyle style = shelf.style();
        for (int slot = 0; slot < style.slots(); slot++) {
            int col = slot % 3;
            int level = slot / 3;
            boolean hanging = style.hanging(level);
            float base = hanging ? 0.98F : style.base(level);
            float cx = columnX(col);
            ItemStack stack = shelf.item(slot);
            int n = visible(shelf.count(slot));
            boolean block = stack.getItem() instanceof BlockItem;
            for (int i = 0; i < n; i++) {
                // Remplissage du fond vers l'avant : la case se vide par l'avant
                float z = style.depth(level) + (i / 3 - 1) * style.depthStep();
                float x = cx + SPREAD[i % 3];
                pose.pushPose();
                pose.translate(x, base + (hanging ? 0.02F : block ? 0.07F : 0.1F), z);
                if (hanging) { // de profil sur un cintre, comme dans une boutique
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
                    hanger(pose, buffers, light);
                }
                float s = hanging ? 0.75F : block ? 0.22F : 0.28F;
                pose.scale(s, s, s);
                if (style == fr.lapapeterie.economie.shop.ShelfStyle.ETAL && !block) {
                    // fruits en volume : deux images croisées, chaque fruit tourné un peu au hasard
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(((slot * 7 + i * 13) % 9) * 10F));
                    for (int k = 0; k < 2; k++) {
                        items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, shelf.getLevel(), (int) shelf.getBlockPos().asLong() + slot * 31 + i);
                        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
                    }
                } else
                items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, shelf.getLevel(), (int) shelf.getBlockPos().asLong() + slot * 31 + i);
                pose.popPose();
            }
            // Réglette de prix
            float stripY = style.stripY(level);
            long price = shelf.price(slot);
            if (price > 0 || shelf.count(slot) > 0) {
                String text = price > 0 ? MoneyFormat.format(price) : "—";
                RenderUtil.text(pose, buffers, font, text, cx * 1.09F, stripY, // étiquettes de la réglette un peu plus écartées que les cases
                    style.stripZ(level), 0.045F, style == fr.lapapeterie.economie.shop.ShelfStyle.DRESSING || style == fr.lapapeterie.economie.shop.ShelfStyle.ETAL ? 0xFFFFFF : price > 0 ? 0xC0392B : 0x777777, 1, light);
            }
            if (slot == aimed && shelf.count(slot) > 0) {
                renderTag(pose, buffers, stack, shelf, slot, cx, base);
            }
        }
        pose.popPose();
    }

    /** Cintre en bois : crochet métal sur la barre, deux bras inclinés et une traverse. */
    private static void hanger(PoseStack pose, MultiBufferSource buffers, int light) {
        int wood = 0xFF8A5A2B, metal = 0xFFB8B8B8;
        RenderUtil.box(pose, buffers, -0.006F, 0.355F, -0.006F, 0.006F, 0.43F, 0.006F, metal, light);
        RenderUtil.box(pose, buffers, -0.006F, 0.42F, -0.006F, 0.035F, 0.432F, 0.006F, metal, light);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(0, 0.36F, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 17));
            RenderUtil.box(pose, buffers, side < 0 ? -0.28F : 0, -0.012F, -0.012F, side < 0 ? 0 : 0.28F, 0.012F, 0.012F, wood, light);
            pose.popPose();
        }
        RenderUtil.box(pose, buffers, -0.26F, 0.27F, -0.006F, 0.26F, 0.28F, 0.006F, wood, light);
    }

    private void renderTag(PoseStack pose, MultiBufferSource buffers, ItemStack stack, ShelfBlockEntity shelf, int slot, float cx, float base) {
        int bright = RenderUtil.FULL_BRIGHT;
        float z = 0.42F;
        float top = base + 0.43F;
        float half = 0.2F;
        RenderUtil.rect(pose, buffers, cx - half - 0.01F, top - 0.2F, cx + half + 0.01F, top + 0.01F, z, 0xFFFFD84A, bright);
        RenderUtil.rect(pose, buffers, cx - half, top - 0.19F, cx + half, top, z + 0.001F, 0xFFFFFFFF, bright);
        String name = font.plainSubstrByWidth(stack.getHoverName().getString(), (int) (2 * half / 0.04F * 9));
        RenderUtil.text(pose, buffers, font, name, cx, top - 0.01F, z + 0.002F, 0.04F, 0x222222, 1, bright);
        long price = shelf.price(slot);
        RenderUtil.text(pose, buffers, font, price > 0 ? MoneyFormat.format(price) : "Pas à vendre", cx, top - 0.065F, z + 0.002F, 0.07F, 0xC0392B, 1, bright);
        RenderUtil.text(pose, buffers, font, shelf.count(slot) + " en stock", cx, top - 0.15F, z + 0.002F, 0.035F, 0x666666, 1, bright);
    }

    private static int aimedSlot(ShelfBlockEntity shelf) {
        HitResult hit = Minecraft.getInstance().hitResult;
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK
                && (bhr.getBlockPos().equals(shelf.getBlockPos()) || bhr.getBlockPos().equals(shelf.getBlockPos().above()) && shelf.style().height() > 1)) {
            return ShelfBlock.slotAt(shelf.getBlockState(), shelf.getBlockPos(), bhr.getLocation());
        }
        return -1;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
