package com.electricity.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ruban de LED : corniche ou nez de marche. Le courant passe d'un bloc au suivant. */
public class StripBlock extends LampBlock {
    /** Bande de marche : 0 = posée au sol, 1 = nez d'une dalle, 2 = nez d'un escalier (deux bandes). */
    public static final IntegerProperty BASE = IntegerProperty.create("base", 0, 2);
    /** Au-dessus d'une dalle ou d'un escalier : une fine zone à viser au bord de la marche. */
    private static final VoxelShape LOW = Block.box(0, 0, 0, 16, 1, 16);

    public StripBlock(Properties p, LampStyle style) {
        super(p, style);
        registerDefaultState(defaultBlockState().setValue(BASE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BASE);
    }

    @Override public int faces(BlockState s) { return 63; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(BASE) == 0 ? super.getShape(s, l, p, c) : LOW; }
    @Override public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : seat(s, ctx.getLevel(), ctx.getClickedPos());
    }

    /** La bande épouse ce qu'il y a dessous, et se tourne dans le sens de la descente. */
    private BlockState seat(BlockState s, BlockGetter level, BlockPos pos) {
        if (style != LampStyle.LED_STEP) return s;
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof StairBlock && below.getValue(StairBlock.HALF) == Half.BOTTOM) return s.setValue(BASE, 2).setValue(FACING, below.getValue(StairBlock.FACING).getOpposite());
        return s.setValue(BASE, below.getBlock() instanceof SlabBlock && below.getValue(SlabBlock.TYPE) == SlabType.BOTTOM ? 1 : 0);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor level, BlockPos pos, BlockPos from) {
        return d == Direction.DOWN ? seat(s, level, pos) : s;
    }
}
