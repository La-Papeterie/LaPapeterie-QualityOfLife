package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.TotemStylePacket;
import fr.lapapeterie.vehicules.service.PumpService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Totem de prix de la station : un bloc plein, de 2 × 5 blocs à la pose, redimensionnable
 * (1 à 4 de large, 2 à 12 de haut), avec les prix sur une face ou sur les deux.
 * Clic droit : prix de la station (gérant). Clic droit avec la clé d'Immersive Vehicles : apparence.
 */
public class PriceBoardBlock extends FacingEntityBlock implements Multiblock.Master {
    public static final int WIDTH = 2;
    public static final int HEIGHT = 5;
    /** Clé d'Immersive Vehicles, utilisée pour personnaliser le totem. */
    public static final ResourceLocation MTS_WRENCH = new ResourceLocation("mts", "mts.wrench");

    public PriceBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    public int structureWidth() {
        return WIDTH;
    }

    @Override
    public int structureHeight() {
        return HEIGHT;
    }

    @Override
    public VoxelShape partShapeNorth(int dx, int dy) {
        return Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        // Tout est dessiné par le PriceBoardRenderer
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return Multiblock.canPlace(context, facing, WIDTH, HEIGHT) ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            Multiblock.placeParts(level, pos, state.getValue(FACING), WIDTH, HEIGHT);
            if (level.getBlockEntity(pos) instanceof PriceBoardBlockEntity totem) {
                totem.refreshDisplay();
                PumpService.refreshStation(level, pos);
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            Multiblock.removeAllParts(level, pos, state.getValue(FACING));
            super.onRemove(state, level, pos, newState, moving);
            if (!level.isClientSide) {
                PumpService.refreshStation(level, pos);
                fr.lapapeterie.vehicules.station.StationsGps.retire(level, pos);
            }
            return;
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PriceBoardBlockEntity(pos, state);
    }

    public static boolean isWrench(ItemStack stack) {
        return !stack.isEmpty() && MTS_WRENCH.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof PriceBoardBlockEntity totem) {
            boolean wrench = isWrench(player.getItemInHand(hand));
            if (totem.canEditPrices(serverPlayer)) {
                if (wrench) {
                    ModNetwork.sendTo(serverPlayer, TotemStylePacket.of(totem));
                } else {
                    PumpService.openTotemConfig(serverPlayer, totem);
                }
            } else {
                serverPlayer.displayClientMessage(Component.literal("Station " + totem.getStationName()
                        + " — gérée par " + totem.getOwnerName()).withStyle(ChatFormatting.YELLOW), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Applique une nouvelle apparence (taille, double face, couleur).
     * @return un message d'erreur, ou {@code null} si tout a été appliqué
     */
    @Nullable
    public static String applyStyle(PriceBoardBlockEntity totem, int width, int height, boolean doubleSided, int accent) {
        Level level = totem.getLevel();
        if (level == null) {
            return "Totem introuvable.";
        }
        BlockPos pos = totem.getBlockPos();
        Direction facing = totem.getBlockState().getValue(FACING);
        int w = PriceBoardBlockEntity.clampWidth(width);
        int h = PriceBoardBlockEntity.clampHeight(height);
        String error = null;
        if (w != totem.getWidth() || h != totem.getHeight()) {
            if (Multiblock.canResize(level, pos, facing, w, h)) {
                Multiblock.resize(level, pos, facing, w, h);
                totem.setSize(w, h);
            } else {
                error = "Pas assez de place pour un totem de " + w + " × " + h + " blocs : la taille n'a pas changé.";
            }
        }
        totem.setStyle(doubleSided, accent);
        totem.sync();
        return error;
    }
}
