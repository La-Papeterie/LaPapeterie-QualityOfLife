package com.electricity.bord;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Feu de navigation : rouge à bâbord, vert à tribord, blanc dans l'axe. Sa couleur suit sa place sur le bateau. */
public class FeuBlock extends Block implements EntityBlock {
    /** 0 blanc, 1 rouge, 2 vert. */
    public static final IntegerProperty TEINTE = IntegerProperty.create("tint", 0, 2);
    private static final VoxelShape FORME = Block.box(5, 0, 5, 11, 10, 11);

    public FeuBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(TEINTE, 0).setValue(BlockStateProperties.LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(TEINTE, BlockStateProperties.LIT); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return FORME; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new FeuEntity(p, s); }
}
