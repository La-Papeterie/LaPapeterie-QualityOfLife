package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Prise murale 16 A. Reçoit les lampes à poser, les télés et les appareils (mallette). */
public class OutletBlock extends DeviceBlock implements EntityBlock {
    /** Une fiche est branchée : elle fait partie du modèle du bloc. */
    public static final BooleanProperty PLUGGED = BooleanProperty.create("plugged");

    /** Modèle connecté : voyant allumé, la prise donne le courant. */
    public static final BooleanProperty LIT = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

    public OutletBlock(Properties p) {
        super(p, Node.Kind.OUTLET, Mount.WALL, Block.box(5, 5, 14.9, 11, 11, 16));
        registerDefaultState(defaultBlockState().setValue(PLUGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(PLUGGED);
    }

    /** Prise connectée : marche et arrêt par la box, ou d'un clic à main vide. */
    public static class Smart extends OutletBlock {
        public Smart(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(LIT);
        }

        @Override
        public net.minecraft.world.InteractionResult use(BlockState s, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
            if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return net.minecraft.world.InteractionResult.PASS;
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof OutletBlockEntity be) {
                be.turn(!be.on);
                level.playSound(null, pos, ElectricityMod.CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, be.on ? 1.05F : 0.92F);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    @Override protected Port port(Direction face) { return plate(face, 8, 3, 3); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new OutletBlockEntity(pos, s); }
    @Override public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || type != ElectricityMod.OUTLET_ENTITY ? null : (l, p, st, be) -> ((OutletBlockEntity) be).tick();
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof OutletBlockEntity be) be.unplugAll();
        super.onRemove(s, level, pos, now, moved);
    }
}
