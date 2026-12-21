package fr.lapapeterie.economie.item;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.shop.Antivol;
import fr.lapapeterie.economie.shop.ShopBlockEntity;
import fr.lapapeterie.economie.shop.ShopKind;
import fr.lapapeterie.economie.shop.ShopService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Étiqueteuse antivol. Accroupi + clic sur une caisse : relier. Accroupi + clic dans le vide : régler le prix.
 * Clic sur un coffre : étiqueter tout son contenu. Clic dans le vide : étiqueter l'objet en main gauche.
 * Prix à 0 € : retire les étiquettes.
 */
public class EtiqueteuseItem extends Item {
    public EtiqueteuseItem(Properties properties) {
        super(properties);
    }

    public static long price(ItemStack stack) {
        return stack.getTag() == null ? 0 : stack.getTag().getLong("price");
    }

    public static void setPrice(ItemStack stack, long cents) {
        stack.getOrCreateTag().putLong("price", Math.max(0, cents));
    }

    @Nullable
    public static BlockPos shop(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("shop") ? BlockPos.of(tag.getLong("shop")) : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack tool = context.getItemInHand();
        BlockEntity be = level.getBlockEntity(context.getClickedPos());
        if (be instanceof ShopBlockEntity shop && shop.kind().caisse()) {
            if (!shop.isStaff(player.getUUID())) {
                ShopService.say(player, "Seuls le gérant et les employés peuvent relier une étiqueteuse à cette caisse.", true);
                return InteractionResult.FAIL;
            }
            tool.getOrCreateTag().putLong("shop", shop.getBlockPos().asLong());
            tool.getOrCreateTag().putString("shopName", ShopService.displayName(shop));
            ShopService.say(player, "Étiqueteuse reliée à la caisse « " + ShopService.displayName(shop) + " ».", false);
            return InteractionResult.SUCCESS;
        }
        if (be == null) {
            return InteractionResult.PASS;
        }
        ShopBlockEntity caisse = ShopService.labelShop(player, tool);
        if (caisse == null) {
            return InteractionResult.FAIL;
        }
        long price = price(tool);
        int count = 0;
        if (be instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (apply(container.getItem(i), caisse, price)) {
                    count++;
                }
            }
            container.setChanged();
        } else {
            var handler = java.util.Optional.<fr.lapapeterie.economie.fabric.NoItemHandler>empty();
            if (handler.isPresent()) {
                for (int i = 0; i < handler.get().getSlots(); i++) {
                    if (apply(handler.get().getStackInSlot(i), caisse, price)) {
                        count++;
                    }
                }
                be.setChanged();
            } else {
                return InteractionResult.PASS;
            }
        }
        ShopService.say(player, price > 0
                ? count + " pile(s) étiquetée(s) à " + MoneyFormat.format(price) + " l'unité."
                : count + " étiquette(s) antivol retirée(s).", false);
        return InteractionResult.SUCCESS;
    }

    private static boolean apply(ItemStack stack, ShopBlockEntity caisse, long price) {
        if (!Antivol.canTag(stack)) {
            return false;
        }
        if (price <= 0) {
            if (Antivol.get(stack) == null) {
                return false;
            }
            Antivol.remove(stack);
            return true;
        }
        caisse.learnPrice(stack, price);
        Antivol.set(stack, caisse.getBlockPos(), price, ShopService.displayName(caisse));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) {
                fr.lapapeterie.economie.client.EtiqueteuseScreen.open(price(tool));
            }
            return InteractionResultHolder.success(tool);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && hand == InteractionHand.MAIN_HAND) {
            ItemStack target = player.getOffhandItem();
            if (target.isEmpty()) {
                ShopService.say(serverPlayer, "Prenez l'article à étiqueter dans la main gauche (ou cliquez sur un coffre).", true);
                return InteractionResultHolder.fail(tool);
            }
            ShopBlockEntity caisse = ShopService.labelShop(serverPlayer, tool);
            if (caisse != null && apply(target, caisse, price(tool))) {
                ShopService.say(serverPlayer, price(tool) > 0 ? "Article étiqueté à " + MoneyFormat.format(price(tool)) + " l'unité." : "Étiquette retirée.", false);
            }
        }
        return InteractionResultHolder.sidedSuccess(tool, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        long price = price(stack);
        tooltip.add(Component.literal(price > 0 ? "Prix : " + MoneyFormat.format(price) : "Prix : 0 € (retire les étiquettes)").withStyle(ChatFormatting.GOLD));
        CompoundTag tag = stack.getTag();
        tooltip.add(Component.literal(tag != null && tag.contains("shop") ? "Caisse : " + tag.getString("shopName") : "Non reliée (accroupi + clic sur une caisse)")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Accroupi + clic : changer le prix").withStyle(ChatFormatting.DARK_GRAY));
    }
}
