package fr.lapapeterie.vehicules.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Radar de 2 blocs de haut (tourelle, caisson en deux parties) : même fonctionnement que le radar fixe. */
public class TallRadarBlock extends RadarBlock implements Multiblock.Master {
    private final VoxelShape bottom;
    private final VoxelShape top;

    public TallRadarBlock(Properties properties, VoxelShape bottom, VoxelShape top) {
        super(properties);
        this.bottom = bottom;
        this.top = top;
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
        return top;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Multiblock.rotate(bottom, state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return Multiblock.canPlace(context, state.getValue(FACING), 1, 2) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            Multiblock.placeParts(level, pos, state.getValue(FACING), 1, 2);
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
}
