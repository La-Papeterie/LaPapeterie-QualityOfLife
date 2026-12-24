package fr.lapapeterie.vehicules.pompiers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Borne d'incendie. Le raccord est devant ; l'eau arrive par un tuyau Flowcraft, voir {@link fr.lapapeterie.vehicules.pompiers.compat.BorneEau}. */
public class BorneBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape FORME = Block.box(3.5, 0, 3.5, 12.5, 15.5, 12.5);

    public BorneBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public static BorneBlock cree(Properties p) {
        return Reseau.FLOWCRAFT ? new fr.lapapeterie.vehicules.pompiers.compat.BorneEau(p) : new BorneBlock(p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return FORME;
    }

    static Vec3 raccord(BlockPos p, BlockState s) {
        Direction d = s.getValue(FACING);
        return new Vec3(p.getX() + .5 + d.getStepX() * .42, p.getY() + .62, p.getZ() + .5 + d.getStepZ() * .42);
    }
}
