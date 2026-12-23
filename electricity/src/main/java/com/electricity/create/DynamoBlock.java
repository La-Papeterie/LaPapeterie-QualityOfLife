package com.electricity.create;

import com.electricity.ElectricityMod;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Dynamo : l'arbre de Create entre par la face avant, les câbles se raccordent aux cinq autres. */
public class DynamoBlock extends DirectionalKineticBlock implements IBE<DynamoBlockEntity>, GridBlock {
    public DynamoBlock(Properties p) { super(p); }

    @Override public Node.Kind kind() { return Node.Kind.DYNAMO; }
    @Override public int faces(BlockState s) { return 63 & ~GridBlock.bit(s.getValue(FACING)); }

    @Override
    public Port port(BlockState s, Direction face) {
        Direction f = s.getValue(FACING);
        if (f.getAxis().isVertical()) return Port.box(6, 6, 6, 10, 10, 10, 2.2);
        return (switch (Port.local(face, f)) {
            case UP -> Port.at(8, 16, 7.4, 0.3);
            case DOWN -> Port.at(8, 0, 7.4, 1.8);
            // Au sol, le câble rejoint la patte de fixation ; plus haut, le flanc.
            case EAST, WEST -> Port.box(8, 0.5, 5, 8, 9, 10, 3.6);
            default -> Port.box(6, 3.2, 16, 10, 10, 16, 0.6);
        }).turned(f);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = getPreferredFacing(ctx);
        if (d == null || ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) d = ctx.getNearestLookingDirection().getOpposite();
        return defaultBlockState().setValue(FACING, d);
    }

    @Override public boolean hasShaftTowards(LevelReader w, BlockPos p, BlockState s, Direction f) { return f == s.getValue(FACING); }
    @Override public Direction.Axis getRotationAxis(BlockState s) { return s.getValue(FACING).getAxis(); }
    @Override public Class<DynamoBlockEntity> getBlockEntityClass() { return DynamoBlockEntity.class; }
    @Override public BlockEntityType<? extends DynamoBlockEntity> getBlockEntityType() { return ElectricityMod.DYNAMO_ENTITY; }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s, level, pos, old, moved);
        GridBlock.placed(s, level, pos);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        GridBlock.removed(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }
}
