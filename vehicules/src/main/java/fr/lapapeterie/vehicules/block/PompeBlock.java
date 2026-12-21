package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import fr.lapapeterie.vehicules.service.PumpService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Pompe à essence (2 blocs de haut). Clic droit : faire le plein.
 * Accroupi + clic droit (gérant ou opérateur) : régler les prix de la station.
 */
public class PompeBlock extends FacingEntityBlock implements Multiblock.Master {
    private static final VoxelShape BOTTOM = Block.box(2, 0, 4, 14, 16, 12);
    private static final VoxelShape TOP = Block.box(2, 0, 4, 14, 16, 12);

    public PompeBlock(Properties properties) {
        super(properties);
    }

    /** La pompe entière est dessinée par le code (couleur de la station). */
    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public int structureWidth() {
        return 1;
    }

    @Override
    public int structureHeight() {
        return 2;
    }

    @Override
    public VoxelShape partShapeNorth(int dx, int dy) {
        return TOP;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Multiblock.rotate(BOTTOM, state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return Multiblock.canPlace(context, facing, 1, 2) ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            Multiblock.placeParts(level, pos, state.getValue(FACING), 1, 2);
            if (level.getBlockEntity(pos) instanceof PompeBlockEntity pump) {
                pump.refreshDisplay();
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            Multiblock.removeParts(level, pos, state.getValue(FACING), 1, 2);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PompeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.POMPE.get(), PompeBlockEntity::serverTick);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof PompeBlockEntity pump) {
            if (player.isShiftKeyDown() && pump.canManage(serverPlayer)) {
                PumpService.openConfig(serverPlayer, pump);
            } else {
                PumpService.open(serverPlayer, pump, "", false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
