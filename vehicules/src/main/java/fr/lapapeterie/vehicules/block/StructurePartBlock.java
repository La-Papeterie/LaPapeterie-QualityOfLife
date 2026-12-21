package fr.lapapeterie.vehicules.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Partie invisible d'une structure multi-blocs (pompe, totem de prix).
 * Les clics sont renvoyés au bloc principal ; casser une partie casse toute la structure.
 */
public class StructurePartBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 3);
    public static final IntegerProperty PY = IntegerProperty.create("py", 0, 15);

    public StructurePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PX, 0).setValue(PY, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PX, PY);
    }

    public static BlockPos masterPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return pos.relative(Multiblock.right(facing), -state.getValue(PX)).below(state.getValue(PY));
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockState master = level.getBlockState(masterPos(state, pos));
        if (master.getBlock() instanceof Multiblock.Master m) {
            return Multiblock.rotate(m.partShapeNorth(state.getValue(PX), state.getValue(PY)), state.getValue(FACING));
        }
        return Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos master = masterPos(state, pos);
        BlockState masterState = level.getBlockState(master);
        if (masterState.getBlock() instanceof Multiblock.Master) {
            return masterState.use(level, player, hand, hit.withPosition(master));
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos master = masterPos(state, pos);
        BlockState masterState = level.getBlockState(master);
        if (!level.isClientSide && masterState.getBlock() instanceof Multiblock.Master) {
            if (player.isCreative()) {
                level.removeBlock(master, false);
            } else {
                level.destroyBlock(master, true, player);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && !Multiblock.isResizing()) {
            BlockPos master = masterPos(state, pos);
            if (level.getBlockState(master).getBlock() instanceof Multiblock.Master) {
                level.destroyBlock(master, true);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        BlockState master = level.getBlockState(masterPos(state, pos));
        return master.getBlock() instanceof Multiblock.Master ? new ItemStack(master.getBlock()) : ItemStack.EMPTY;
    }

    
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return getCloneItemStack(level, pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }
}
