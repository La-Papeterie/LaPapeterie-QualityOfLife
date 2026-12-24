package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Borne de quai : prend le courant du réseau (comme une prise, sur un disjoncteur du tableau) et recharge le bateau amarré à côté. */
public class BorneBlock extends DeviceBlock implements EntityBlock {
    public BorneBlock(Properties p) { super(p, Node.Kind.OUTLET, Mount.FLOOR, Block.box(4, 0, 4.5, 12, 16, 11.5)); }

    @Override
    protected Port port(Direction face) {
        return switch (face) {
            case EAST, WEST -> Port.box(8, 0.5, 6, 8, 2, 10, 4);
            case DOWN -> Port.box(6, 0, 6, 10, 0, 10, 0.4);
            default -> Port.box(6, 0.5, 8, 10, 2, 8, 4.5);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new BorneEntity(p, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != ElectricityMod.BORNE_ENTITY ? null : (w, p, b, e) -> ((BorneEntity) e).tick();
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer q && l.getBlockEntity(p) instanceof BorneEntity e) e.clic(q);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
