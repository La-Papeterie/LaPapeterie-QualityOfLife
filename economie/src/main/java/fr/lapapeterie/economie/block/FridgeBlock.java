package fr.lapapeterie.economie.block;

import fr.lapapeterie.economie.shop.FridgeBlockEntity;
import fr.lapapeterie.economie.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Frigo vitré de magasin (2 blocs). Un clic ouvre la porte, puis on prend l'article visé comme sur une étagère. */
public class FridgeBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.world.level.block.state.properties.DoubleBlockHalf> HALF =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty OPEN =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
    /** La porte se referme 10 s après la dernière utilisation. */
    private static final int CLOSE_DELAY = 200;

    public FridgeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER).setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (pos.getY() >= context.getLevel().getMaxBuildHeight() - 1 || !context.getLevel().getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isLower(state) ? new FridgeBlockEntity(pos, state) : null;
    }

    private static boolean isLower(BlockState state) {
        return state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER;
    }

    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return isLower(state) ? net.minecraft.world.level.block.RenderShape.MODEL : net.minecraft.world.level.block.RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir.getAxis() == Direction.Axis.Y && isLower(state) == (dir == Direction.UP)) {
            return neighbor.is(this) && neighbor.getValue(HALF) != state.getValue(HALF) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        if (!level.isClientSide && placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof FridgeBlockEntity fridge) {
            fr.lapapeterie.economie.shop.ShelfService.placed(player, fridge);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).getItem() instanceof fr.lapapeterie.economie.item.CleGerantItem) {
            return InteractionResult.PASS;
        }
        BlockPos lower = isLower(state) ? pos : pos.below();
        BlockState base = level.getBlockState(lower);
        if (!base.is(this)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && level.getBlockEntity(lower) instanceof FridgeBlockEntity fridge) {
            if (!base.getValue(OPEN)) {
                setOpen(level, lower, base, true);
                level.playSound(null, lower, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.6F);
            } else {
                int slot = ShelfBlock.slotAt(base, lower, hit.getLocation());
                if (slot >= 0) {
                    fr.lapapeterie.economie.shop.ShelfService.use(serverPlayer, fridge, slot);
                }
            }
            fridge.closeAt = level.getGameTime() + CLOSE_DELAY;
            level.scheduleTick(lower, this, CLOSE_DELAY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void setOpen(Level level, BlockPos lower, BlockState base, boolean open) {
        level.setBlock(lower, base.setValue(OPEN, open), Block.UPDATE_ALL);
        BlockState top = level.getBlockState(lower.above());
        if (top.is(base.getBlock())) {
            level.setBlock(lower.above(), top.setValue(OPEN, open), Block.UPDATE_ALL);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!isLower(state) || !state.getValue(OPEN)) {
            return;
        }
        long left = level.getBlockEntity(pos) instanceof FridgeBlockEntity fridge ? fridge.closeAt - level.getGameTime() : 0;
        if (left > 0) {
            level.scheduleTick(pos, this, (int) left);
        } else {
            setOpen(level, pos, state, false);
            level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.6F);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FridgeBlockEntity fridge) {
            for (int i = 0; i < fridge.style().slots(); i++) {
                ItemStack out;
                while (!(out = fridge.take(i, 64)).isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, out);
                }
            }
            fridge.leftovers().forEach(s -> Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
