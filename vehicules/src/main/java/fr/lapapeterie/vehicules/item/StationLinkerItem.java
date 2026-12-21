package fr.lapapeterie.vehicules.item;

import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.block.StructurePartBlock;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import fr.lapapeterie.vehicules.service.PumpService;
import fr.lapapeterie.vehicules.station.StationNetworks;

import java.util.List;
import java.util.UUID;

/**
 * Outil de liaison de station : clic droit sur un totem pour le sélectionner,
 * puis clic droit sur les pompes pour les relier à ce totem (elles prennent ses prix).
 * Clic droit sur un autre totem : il rejoint le réseau du totem sélectionné (prix et nom communs, sans limite de distance).
 * Accroupi + clic droit sur une pompe ou un totem : le délier. Accroupi + clic droit dans le vide : vider la sélection.
 */
public class StationLinkerItem extends Item {
    private static final String TAG_TOTEM = "Totem";
    private static final String TAG_DIM = "Dimension";
    private static final String TAG_NAME = "NomStation";
    private static final String TAG_NET = "Reseau";

    public StationLinkerItem(Properties properties) {
        super(properties);
    }

    
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.PARTIE.get())) {
            pos = StructurePartBlock.masterPos(state, pos);
        }
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof PriceBoardBlockEntity totem) {
            if (!totem.canManage(serverPlayer)) {
                say(serverPlayer, "Ce totem appartient à " + totem.getOwnerName() + ".", true);
                return InteractionResult.FAIL;
            }
            StationNetworks networks = StationNetworks.get(serverPlayer.server);
            if (player.isShiftKeyDown()) {
                if (totem.getNetwork() == null) {
                    say(serverPlayer, "Ce totem n'est relié à aucun autre totem.", true);
                } else {
                    totem.setNetwork(null);
                    say(serverPlayer, "Totem retiré du réseau : ses prix ne sont plus partagés.", false);
                    level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.6F, 1.2F);
                }
                return InteractionResult.SUCCESS;
            }
            CompoundTag selected = stack.getTag();
            if (selected != null && selected.hasUUID(TAG_NET) && selected.getLong(TAG_TOTEM) != pos.asLong()
                    && networks.state(selected.getUUID(TAG_NET)) != null) {
                // Un totem est déjà sélectionné : celui-ci rejoint son réseau, quelle que soit la distance.
                UUID net = selected.getUUID(TAG_NET);
                totem.setNetwork(net);
                totem.applyNetworkState(networks.state(net));
                PumpService.refreshStation(level, pos);
                say(serverPlayer, "Totem relié à la station « " + totem.getStationName() + " » : prix et nom partagés.", false);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.2F);
                return InteractionResult.SUCCESS;
            }
            if (totem.getNetwork() == null) {
                totem.setNetwork(UUID.randomUUID());
            }
            networks.publish(totem);
            CompoundTag tag = stack.getOrCreateTag();
            tag.putUUID(TAG_NET, totem.getNetwork());
            tag.putLong(TAG_TOTEM, pos.asLong());
            tag.putString(TAG_DIM, level.dimension().location().toString());
            tag.putString(TAG_NAME, totem.getStationName());
            say(serverPlayer, "Station « " + totem.getStationName() + " » sélectionnée : cliquez sur les pompes ou les autres totems à relier.", false);
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.6F);
            return InteractionResult.SUCCESS;
        }

        if (be instanceof PompeBlockEntity pump) {
            if (!pump.canManage(serverPlayer)) {
                say(serverPlayer, "Cette pompe appartient à " + pump.getOwnerName() + ".", true);
                return InteractionResult.FAIL;
            }
            if (player.isShiftKeyDown()) {
                if (pump.unlink()) {
                    say(serverPlayer, "Pompe déliée : elle utilise de nouveau ses propres prix.", false);
                    level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.6F, 1.2F);
                } else {
                    say(serverPlayer, "Cette pompe n'est reliée à aucune station.", true);
                }
                return InteractionResult.SUCCESS;
            }
            BlockPos totemPos = selectedTotem(stack, level);
            if (totemPos == null) {
                say(serverPlayer, "Sélectionnez d'abord un totem (clic droit dessus).", true);
                return InteractionResult.FAIL;
            }
            int max = VehiclesConfig.STATION_RADIUS.get();
            // Station en réseau : la pompe se relie au totem du réseau le plus proche (il reçoit les prix du réseau).
            PriceBoardBlockEntity near = stack.getTag().hasUUID(TAG_NET)
                    ? StationNetworks.nearest(level, pos, stack.getTag().getUUID(TAG_NET), max) : null;
            if (near != null) {
                totemPos = near.getBlockPos();
            }
            if (!(level.getBlockEntity(totemPos) instanceof PriceBoardBlockEntity totem)) {
                say(serverPlayer, "Le totem sélectionné n'existe plus.", true);
                stack.removeTagKey(TAG_TOTEM);
                return InteractionResult.FAIL;
            }
            if (totemPos.distSqr(pos) > (double) max * max) {
                say(serverPlayer, "Pompe trop loin du totem (" + max + " blocs maximum).", true);
                return InteractionResult.FAIL;
            }
            if (!totem.canManage(serverPlayer)) {
                say(serverPlayer, "Vous ne gérez pas cette station.", true);
                return InteractionResult.FAIL;
            }
            pump.linkTo(totemPos);
            totem.setLinker(player);
            say(serverPlayer, "Pompe reliée à la station « " + totem.getStationName() + " ».", false);
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.2F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.hasTag()) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                stack.setTag(null);
                say(serverPlayer, "Sélection effacée.", false);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Nullable
    private static BlockPos selectedTotem(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_TOTEM) || !level.dimension().location().toString().equals(tag.getString(TAG_DIM))) {
            return null;
        }
        return BlockPos.of(tag.getLong(TAG_TOTEM));
    }

    private static void say(ServerPlayer player, String message, boolean error) {
        player.displayClientMessage(Component.literal(message).withStyle(error ? ChatFormatting.RED : ChatFormatting.GREEN), true);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(TAG_TOTEM);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_TOTEM)) {
            BlockPos pos = BlockPos.of(tag.getLong(TAG_TOTEM));
            tooltip.add(Component.literal("Station : " + tag.getString(TAG_NAME)).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("Totem en " + pos.toShortString()).withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Aucune station sélectionnée").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal("Clic droit sur un totem : sélectionner la station").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Clic droit sur une pompe : la relier").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Clic droit sur un autre totem : le relier (prix et nom partagés)").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Accroupi + clic droit sur un totem : le retirer du réseau").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Accroupi + clic droit sur une pompe : la délier").withStyle(ChatFormatting.GRAY));
    }
}
