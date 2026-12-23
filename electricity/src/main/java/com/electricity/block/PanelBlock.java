package com.electricity.block;

import com.electricity.ElectricityMod;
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

/** Tableau électrique mural. */
public class PanelBlock extends DeviceBlock implements EntityBlock {
    public PanelBlock(Properties p) { super(p, Node.Kind.PANEL, Mount.WALL, Block.box(1.5, 0.5, 12.2, 14.5, 15.5, 16)); }

    @Override protected Port port(Direction face) { return plate(face, 8, 6.5, 7.5); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new PanelBlockEntity(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || type != ElectricityMod.PANEL_ENTITY ? null : (l, p, st, be) -> ((PanelBlockEntity) be).tick();
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PanelBlockEntity be) be.open(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
