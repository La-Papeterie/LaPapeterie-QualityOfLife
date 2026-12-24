package com.electricity.bord;

import com.electricity.ElectricityMod;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Hors-bord électrique, accroché derrière le tableau arrière. FACING regarde vers la poupe ; l'hélice est un bloc plus bas. */
public class HorsBordBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape FORME = Block.box(2, 0, 2, 14, 16, 14);

    public HorsBordBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getClickedFace();
        return defaultBlockState().setValue(FACING, f.getAxis().isHorizontal() ? f : c.getHorizontalDirection());
    }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return FORME; }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new HorsBordEntity(p, s); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!l.isClientSide && l.getBlockEntity(p) instanceof HorsBordEntity e)
            player.displayClientMessage(Component.translatable("msg.electricity.outboard", e.reglage().ch(), e.reglage().vmax(), Component.translatable(e.dansEau() ? "msg.electricity.outboard.wet" : "msg.electricity.outboard.dry")), true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        ItemStack i = super.getCloneItemStack(l, p, s);
        return l.getBlockEntity(p) instanceof HorsBordEntity e ? e.reglage().pose(i) : i;
    }

    @Override
    public void appendHoverText(ItemStack s, BlockGetter l, List<Component> tip, TooltipFlag f) {
        Reglage r = Reglage.lit(s, false);
        tip.add(Component.translatable("tooltip.electricity.outboard_motor", r.ch(), r.vmax()).withStyle(ChatFormatting.AQUA));
    }
}
