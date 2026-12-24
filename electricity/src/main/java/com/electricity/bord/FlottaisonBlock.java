package com.electricity.bord;

import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Flotteur réglable ou pompe de ballast : un clic ouvre les réglages de la flottaison. */
public class FlottaisonBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Côté joueur : ouvre l'écran de réglage. */
    public static Consumer<BlockPos> ecran = p -> {};
    private static final VoxelShape POMPE = Block.box(1, 0, 1, 15, 15, 15);
    private final boolean pompe;

    protected FlottaisonBlock(Properties p, boolean pompe) {
        super(p);
        this.pompe = pompe;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static Block flotteur(Properties p) { return new FlottaisonBlock(p, false); }

    /** Avec Flowcraft, ses tuyaux se raccordent à la pompe. */
    public static Block pompe(Properties p) { return FabricLoader.getInstance().isModLoaded("flowcraft") ? new com.electricity.compat.PompeRaccordee(p) : new FlottaisonBlock(p, true); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return pompe ? POMPE : Shapes.block(); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return pompe ? new PompeEntity(p, s) : new FlotteurEntity(p, s); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        // Un tuyau ou un bloc en main se pose contre, sans ouvrir l'écran.
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (l.isClientSide) ecran.accept(p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
