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

/** Tableau électrique d'un logement, tableau général d'un immeuble ou poste électrique. Vu de face : entrée à gauche et en haut, sortie à droite, au dos et en bas. */
public class PanelBlock extends DeviceBlock implements EntityBlock {
    public PanelBlock(Properties p) { super(p, Node.Kind.PANEL, Mount.WALL, Block.box(1.5, 0.5, 12.2, 14.5, 15.5, 16)); }

    /** Poste (dépasse de son bloc) ou tableau général. */
    public PanelBlock(Properties p, Node.Kind kind) {
        super(p, kind, Mount.FLOOR, kind == Node.Kind.POSTE ? Block.box(-7, 0, -3, 23, 26, 19) : Block.box(0.2, 0, 5.4, 15.8, 16, 16));
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack s, net.minecraft.world.level.BlockGetter l, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) {
        String k = kind() == Node.Kind.POSTE ? "substation" : kind() == Node.Kind.TGBT ? "main_switchboard" : "electric_panel";
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.electricity." + k).withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.electricity.sides").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public int faces(BlockState s) { return kind().distributes() ? 63 & ~com.electricity.grid.GridBlock.bit(s.getValue(FACING)) : super.faces(s); }

    @Override
    public int arrival(BlockState s) { return com.electricity.grid.GridBlock.bit(Direction.UP) | com.electricity.grid.GridBlock.bit(s.getValue(FACING).getClockWise()); }

    @Override
    protected Port port(Direction face) {
        if (!kind().distributes()) return plate(face, 8, 6.5, 7.5);
        double z = kind() == Node.Kind.POSTE ? 8 : 11;
        return switch (face) {
            case UP -> Port.at(8, 16, z, 0.1);
            case DOWN -> Port.at(8, 0, z, 0.1);
            case SOUTH -> Port.at(8, 8, 16, 0.1);
            default -> Port.at(8, 8, z, 0.3);
        };
    }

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
