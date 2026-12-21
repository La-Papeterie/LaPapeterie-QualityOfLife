package fr.lapapeterie.economie.item;

import fr.lapapeterie.economie.block.ShelfBlock;
import fr.lapapeterie.economie.shop.ShelfBlockEntity;
import fr.lapapeterie.economie.shop.ShelfService;
import fr.lapapeterie.economie.shop.ShopBlockEntity;
import fr.lapapeterie.economie.shop.ShopService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Clé de gérant, deux modes (accroupi + clic dans le vide pour changer) :
 * <ul>
 *   <li>Liaison : clic sur une caisse pour la choisir, puis clic sur une étagère, un frigo, un TPE, un monnayeur
 *   ou un portique pour le relier (ou le délier) à cette caisse, sans limite de distance. Une étagère peut être reliée
 *   à plusieurs caisses. Accroupi + clic sur une étagère : retour à la caisse la plus proche.</li>
 *   <li>Taille : clic sur une étagère pour l'allonger d'un élément vers la droite, accroupi pour la raccourcir.</li>
 * </ul>
 */
public class CleGerantItem extends Item {
    /** Longueur maximale d'une étagère, en blocs. */
    private static final int MAX_LENGTH = 8;

    public CleGerantItem(Properties properties) {
        super(properties);
    }

    private static boolean sizeMode(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().getBoolean("size");
    }

    @Nullable
    private static BlockPos selected(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("caisse") ? BlockPos.of(tag.getLong("caisse")) : null;
    }

    private static void bar(Player player, String text, boolean error) {
        player.displayClientMessage(Component.literal(text).withStyle(error ? ChatFormatting.RED : ChatFormatting.GREEN), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                stack.getOrCreateTag().putBoolean("size", !sizeMode(stack));
                bar(player, sizeMode(stack) ? "Mode taille : clic = allonger l'étagère, accroupi = raccourcir"
                        : "Mode liaison : clic sur une caisse, puis sur ce qu'il faut y relier", false);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos();
        if (sizeMode(stack)) {
            if (level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf && level.getBlockState(pos).getBlock() instanceof ShelfBlock) {
                if (canManage(player, shelf)) {
                    resize(player, level, pos, !player.isShiftKeyDown());
                }
            } else {
                bar(player, "Mode taille : visez une étagère", true);
            }
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof ShopBlockEntity shop && shop.kind().caisse()) {
            if (!shop.isStaff(player.getUUID())) {
                bar(player, "Vous ne travaillez pas à cette caisse", true);
                return InteractionResult.CONSUME;
            }
            stack.getOrCreateTag().putLong("caisse", pos.asLong());
            bar(player, "Caisse choisie : « " + ShopService.displayName(shop) + " ». Cliquez sur ce qu'il faut y relier.", false);
            return InteractionResult.CONSUME;
        }
        BlockPos lower = level.getBlockEntity(pos) == null ? pos.below() : pos;
        if (level.getBlockEntity(lower) instanceof ShelfBlockEntity shelf) {
            if (!canManage(player, shelf)) {
                return InteractionResult.CONSUME;
            }
            if (player.isShiftKeyDown()) {
                shelf.setLinks(List.of());
                ShopBlockEntity near = ShelfService.caisse(shelf);
                bar(player, near == null ? "Liaisons effacées (aucune caisse proche)" : "Reliée à la caisse la plus proche : « " + ShopService.displayName(near) + " »", false);
                return InteractionResult.CONSUME;
            }
            ShopBlockEntity caisse = selectedCaisse(player, level, stack);
            if (caisse != null) {
                boolean added = shelf.toggleLink(caisse.getBlockPos());
                bar(player, (added ? "Reliée à « " : "Déliée de « ") + ShopService.displayName(caisse) + " » — " + shelf.getLinks().size() + " caisse(s)", false);
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, added ? 1.4F : 0.8F);
            }
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof ShopBlockEntity device) {
            ShopBlockEntity caisse = selectedCaisse(player, level, stack);
            if (caisse != null) {
                device.setLink(caisse.getBlockPos().immutable());
                bar(player, "Relié à « " + ShopService.displayName(caisse) + " »", false);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Nullable
    private static ShopBlockEntity selectedCaisse(ServerPlayer player, Level level, ItemStack stack) {
        ShopBlockEntity caisse = ShopService.caisseAt(level, selected(stack));
        if (caisse == null) {
            bar(player, "Cliquez d'abord sur une caisse avec la clé", true);
            return null;
        }
        if (!caisse.isStaff(player.getUUID())) {
            bar(player, "Vous ne travaillez pas à cette caisse", true);
            return null;
        }
        return caisse;
    }

    /** Sans caisse reliée, tout le monde peut régler ; sinon il faut travailler dans une des caisses. */
    private static boolean canManage(ServerPlayer player, ShelfBlockEntity shelf) {
        List<ShopBlockEntity> caisses = ShelfService.caisses(shelf);
        if (caisses.isEmpty() || caisses.stream().anyMatch(c -> c.isStaff(player.getUUID()))) {
            return true;
        }
        bar(player, "Cette étagère appartient à un autre magasin", true);
        return false;
    }

    /** Allonge ou raccourcit d'un élément, côté droit de la rangée d'étagères visée. */
    private static void resize(ServerPlayer player, Level level, BlockPos pos, boolean grow) {
        BlockState state = level.getBlockState(pos);
        Direction right = ShelfBlock.leftOf(state.getValue(ShelfBlock.FACING)).getOpposite();
        BlockPos end = pos;
        int length = 1;
        while (same(level, end.relative(right), state)) {
            end = end.relative(right);
            length++;
        }
        if (grow) {
            BlockPos next = end.relative(right);
            if (length >= MAX_LENGTH) {
                bar(player, "Longueur maximale : " + MAX_LENGTH + " blocs", true);
                return;
            }
            if (!level.getBlockState(next).canBeReplaced()) {
                bar(player, "Pas de place à droite de l'étagère", true);
                return;
            }
            level.setBlock(next, state.getBlock().defaultBlockState().setValue(ShelfBlock.FACING, state.getValue(ShelfBlock.FACING)), Block.UPDATE_ALL);
            if (level.getBlockEntity(next) instanceof ShelfBlockEntity added && level.getBlockEntity(end) instanceof ShelfBlockEntity from) {
                added.setLinks(from.getLinks());
            }
            level.playSound(null, next, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1F, 1F);
            bar(player, "Étagère allongée : " + (length + 1) + " blocs", false);
        } else {
            if (length <= 1) {
                bar(player, "L'étagère ne fait déjà qu'un bloc", true);
                return;
            }
            // Le stock de l'élément retiré tombe au sol
            level.destroyBlock(end, true, player);
            bar(player, "Étagère raccourcie : " + (length - 1) + " bloc" + (length - 1 > 1 ? "s" : ""), false);
        }
    }

    private static boolean same(Level level, BlockPos pos, BlockState state) {
        BlockState other = level.getBlockState(pos);
        return other.is(state.getBlock()) && other.getValue(ShelfBlock.FACING) == state.getValue(ShelfBlock.FACING);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal(sizeMode(stack) ? "Mode : taille des étagères" : "Mode : liaison aux caisses").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Accroupi + clic dans le vide : changer de mode").withStyle(ChatFormatting.GRAY));
    }
}
