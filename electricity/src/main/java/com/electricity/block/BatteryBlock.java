package com.electricity.block;

import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import com.electricity.grid.Solver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Batterie murale 10 kWh. Les batteries voisines se raccordent entre elles. */
public class BatteryBlock extends DeviceBlock {
    /** Segments allumés de la jauge. */
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 5);

    public BatteryBlock(Properties p) {
        super(p, Node.Kind.BATTERY, Mount.BOX, Block.box(0.8, 0, 9, 15.2, 16, 16));
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(CHARGE);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) {
            Node n = Grid.of(sl).get(pos);
            if (n != null) player.displayClientMessage(status(n), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected Port port(Direction face) {
        return switch (face) {
            case EAST, WEST -> Port.box(8, 0.5, 10.8, 8, 15.4, 14.2, 1);
            case UP, DOWN -> Port.box(4, 8, 11.4, 12, 8, 14.2, 0.4);
            default -> Port.box(3, 1, 16, 13, 15, 16, 0.5);
        };
    }

    public static Component status(Node n) {
        String state = n.output > 1 ? "msg.electricity.discharging" : n.output < -1 ? "msg.electricity.charging" : "msg.electricity.idle";
        return Component.translatable("msg.electricity.battery", Math.round(100 * n.energy / Solver.BATTERY_WH), String.format("%.1f", n.energy / 1000), Component.translatable(state), Math.round(Math.abs(n.output)));
    }

    public static void show(ServerLevel level, BlockPos p, Node n) {
        BlockState s = level.getBlockState(p);
        int c = n.energy < 50 ? 0 : Math.max(1, (int) Math.ceil(5 * n.energy / Solver.BATTERY_WH - 0.02));
        if (s.getBlock() instanceof BatteryBlock && s.getValue(CHARGE) != c) level.setBlock(p, s.setValue(CHARGE, c), 2 | 16);
    }
}
