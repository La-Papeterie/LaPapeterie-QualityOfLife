package fr.lapapeterie.economie.shop;

import fr.lapapeterie.economie.item.EtiqueteuseItem;
import fr.lapapeterie.economie.money.MoneyFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Logique serveur des étagères. */
public final class ShelfService {
    private ShelfService() {}

    private static void bar(ServerPlayer player, String text, boolean error) {
        player.displayClientMessage(Component.literal(text).withStyle(error ? ChatFormatting.RED : ChatFormatting.GREEN), true);
    }

    @Nullable
    public static ShopBlockEntity caisse(ShelfBlockEntity shelf) {
        if (shelf.getLevel() == null) {
            return null;
        }
        List<ShopBlockEntity> all = caisses(shelf);
        return all.isEmpty() ? null : all.get(0);
    }

    /** Caisses reliées et chargées. Sans liaison, se relie à la plus proche (moins de 10 blocs). */
    public static List<ShopBlockEntity> caisses(ShelfBlockEntity shelf) {
        Level level = shelf.getLevel();
        List<ShopBlockEntity> out = new ArrayList<>();
        if (level == null) {
            return out;
        }
        // Liaison cassée (caisse détruite) : on l'oublie
        List<BlockPos> kept = new ArrayList<>();
        for (BlockPos pos : shelf.getLinks()) {
            ShopBlockEntity c = ShopService.caisseAt(level, pos);
            if (c != null) {
                out.add(c);
            }
            if (c != null || !level.isLoaded(pos)) {
                kept.add(pos);
            }
        }
        if (kept.isEmpty() && !level.isClientSide) {
            ShopBlockEntity near = ShopService.nearestCaisse(level, shelf.getBlockPos());
            if (near != null) {
                kept.add(near.getBlockPos());
                out.add(near);
            }
        }
        if (!kept.equals(shelf.getLinks()) && !level.isClientSide) {
            shelf.setLinks(kept);
        }
        return out;
    }

    private static boolean isStaff(List<ShopBlockEntity> caisses, ServerPlayer player) {
        return caisses.stream().anyMatch(c -> c.isStaff(player.getUUID()));
    }

    public static void placed(ServerPlayer player, ShelfBlockEntity shelf) {
        // Collée à une étagère déjà reliée : mêmes caisses
        for (Direction side : new Direction[]{shelf.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getClockWise(),
                shelf.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getCounterClockWise()}) {
            if (shelf.getLevel().getBlockEntity(shelf.getBlockPos().relative(side)) instanceof ShelfBlockEntity next && !next.getLinks().isEmpty()) {
                shelf.setLinks(next.getLinks());
                break;
            }
        }
        ShopBlockEntity caisse = caisse(shelf);
        ShopService.say(player, caisse == null ? "Aucune caisse à moins de " + ShopService.LINK_RANGE + " blocs : posez la caisse ou reliez avec la clé de gérant."
                : "Étagère reliée à « " + ShopService.displayName(caisse) + " ». Mettez-y des articles, puis réglez le prix avec l'étiqueteuse.", caisse == null);
    }

    public static void use(ServerPlayer player, ShelfBlockEntity shelf, int slot) {
        List<ShopBlockEntity> caisses = caisses(shelf);
        ShopBlockEntity caisse = caisses.isEmpty() ? null : caisses.get(0);
        ItemStack hand = player.getMainHandItem();
        boolean staff = isStaff(caisses, player);
        if (staff && shelf instanceof FridgeBlockEntity fridge && !fridge.leftovers().isEmpty()) {
            fridge.leftovers().forEach(s -> give(player, s));
            fridge.leftovers().clear();
            fridge.changed();
            bar(player, "Articles de l'ancien frigo rendus (plus de place dans les clayettes)", false);
            return;
        }
        if (staff && hand.getItem() instanceof EtiqueteuseItem) {
            shelf.setPrice(slot, EtiqueteuseItem.price(hand));
            caisses.forEach(c -> c.learnPrice(shelf.item(slot), EtiqueteuseItem.price(hand)));
            bar(player, EtiqueteuseItem.price(hand) > 0 ? "Prix de la case : " + MoneyFormat.format(EtiqueteuseItem.price(hand)) + " l'unité" : "Case retirée de la vente", false);
            return;
        }
        if (staff && !hand.isEmpty()) {
            int added = shelf.add(slot, hand);
            if (added == 0) {
                bar(player, shelf.count(slot) >= ShelfBlockEntity.MAX_STOCK ? "Case pleine" : "Cette case contient déjà un autre article", true);
                return;
            }
            hand.shrink(added);
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            long known = caisse.catalogPrice(shelf.item(slot));
            if (shelf.price(slot) <= 0 && known > 0) {
                shelf.setPrice(slot, known);
                bar(player, "+" + added + " en rayon — prix connu appliqué : " + MoneyFormat.format(known), false);
                return;
            }
            bar(player, "+" + added + " en rayon (" + shelf.count(slot) + " en stock)" + (shelf.price(slot) <= 0 ? " — réglez le prix avec l'étiqueteuse" : ""), false);
            return;
        }
        if (shelf.count(slot) == 0) {
            bar(player, "Rayon vide", true);
            return;
        }
        if (staff && player.isShiftKeyDown()) {
            give(player, shelf.take(slot, 64));
            bar(player, "Retiré du rayon (" + shelf.count(slot) + " restants)", false);
            return;
        }
        if (caisse == null || shelf.price(slot) <= 0) {
            bar(player, "Cet article n'est pas à vendre", true);
            return;
        }
        ItemStack taken = shelf.take(slot, player.isShiftKeyDown() ? 8 : 1);
        Antivol.set(taken, caisses.stream().map(ShopBlockEntity::getBlockPos).toList(), shelf.price(slot), ShopService.displayName(caisse));
        give(player, taken);
        player.level().playSound(null, shelf.getBlockPos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
        bar(player, taken.getCount() + "× " + taken.getHoverName().getString() + " — " + MoneyFormat.format(shelf.price(slot) * taken.getCount())
                + " (à payer en caisse)", false);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
