package com.cinematv.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Machine à pop-corn et distributeur de snacks : s'utilisent et se règlent comme le distributeur de tickets. */
public class SnackMachineBlock extends TicketMachineBlock {
    public final boolean popcorn;
    private final VoxelShape north;

    public SnackMachineBlock(boolean popcorn, Properties props) {
        super(props);
        this.popcorn = popcorn;
        north = popcorn ? Block.box(1, 0, 2, 15, 26, 14) : Block.box(0, 0, 1, 16, 32, 15);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ShapeUtil.rotate(north, state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SnackMachineBlockEntity(pos, state);
    }
}
