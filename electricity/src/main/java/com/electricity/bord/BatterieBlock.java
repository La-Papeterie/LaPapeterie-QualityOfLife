package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.BatteryBlock;
import com.electricity.block.DeviceBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Batterie de traction 20 kWh. Toutes celles d'un bateau s'additionnent. À terre, elle se recharge aussi sur un réseau par ses câbles. */
public class BatterieBlock extends DeviceBlock implements EntityBlock {
    public BatterieBlock(Properties p) {
        super(p, Node.Kind.BATTERY, Mount.BOX, Block.box(0.5, 0, 1.5, 15.5, 12.5, 14.5));
        registerDefaultState(defaultBlockState().setValue(BatteryBlock.CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BatteryBlock.CHARGE);
    }

    @Override public int faces(BlockState s) { return 63; }

    @Override
    protected Port port(Direction face) {
        return switch (face) {
            case EAST, WEST -> Port.box(8, 1, 4, 8, 10, 12, 0.8);
            case UP -> Port.box(4, 16, 5, 12, 16, 11, 3.8);
            case DOWN -> Port.box(3, 0, 4, 13, 0, 12, 0.4);
            default -> Port.box(3, 1, 8, 13, 10, 8, 1.8);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new BatterieEntity(p, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != ElectricityMod.BATTERIE_ENTITY ? null : (w, p, b, e) -> ((BatterieEntity) e).tick();
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack s, net.minecraft.world.level.BlockGetter l, java.util.List<Component> tip, net.minecraft.world.item.TooltipFlag f) {
        var t = s.getTagElement(net.minecraft.world.item.BlockItem.BLOCK_ENTITY_TAG);
        double wh = t == null ? 0 : t.getDouble("Wh");
        tip.add(Component.translatable("tooltip.electricity.marine_battery", Math.round(100 * wh / BatterieEntity.CAPACITE), String.format("%.1f", wh / 1000)).withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer && level.getBlockEntity(pos) instanceof BatterieEntity b)
            player.displayClientMessage(Component.translatable("msg.electricity.marine_battery", Math.round(100 * b.wh() / BatterieEntity.CAPACITE), String.format("%.1f", b.wh() / 1000)), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
