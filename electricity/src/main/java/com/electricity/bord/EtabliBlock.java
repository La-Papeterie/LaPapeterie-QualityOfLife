package com.electricity.bord;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Établi à moteurs : puissance et vitesse se règlent à l'écran, puis le moteur se monte sur le berceau. */
public class EtabliBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Côté joueur : ouvre l'écran de réglage. */
    public static Consumer<BlockPos> ecran = p -> {};
    private static final VoxelShape FORME = Block.box(0, 0, 0, 16, 14, 16);

    public EtabliBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return FORME; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new EtabliEntity(p, s); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.OFF_HAND || !(l.getBlockEntity(p) instanceof EtabliEntity e)) return InteractionResult.PASS;
        ItemStack main = player.getItemInHand(hand);
        if (e.moteur.isEmpty() && EtabliEntity.moteur(main)) {
            if (!l.isClientSide) e.pose(player.getAbilities().instabuild ? main.copyWithCount(1) : main.split(1), false);
        } else if (!e.moteur.isEmpty() && main.isEmpty() && !player.isShiftKeyDown() && e.monte(l)) {
            if (!l.isClientSide) {
                player.setItemInHand(hand, e.moteur);
                e.pose(ItemStack.EMPTY, false);
            }
        } else if (l.isClientSide) ecran.accept(p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(p) instanceof EtabliEntity e && !e.moteur.isEmpty()) popResource(l, p, e.moteur);
        super.onRemove(s, l, p, now, moved);
    }
}
