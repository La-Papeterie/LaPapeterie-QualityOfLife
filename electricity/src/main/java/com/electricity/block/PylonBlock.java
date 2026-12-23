package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pied d'un support de ligne aérienne. Un câble ordinaire s'y raccorde, le reste du support est fait de {@link PylonPartBlock}. */
public class PylonBlock extends DeviceBlock implements EntityBlock {
    public final PylonStyle style;

    public PylonBlock(Properties p, PylonStyle style) {
        super(p, Node.Kind.PYLON, style == PylonStyle.WALL ? Mount.WALL : Mount.FLOOR, switch (style) {
            case GIANT, LATTICE -> Block.box(1, 0, 1, 15, 4, 15);
            case WALL -> Block.box(0.5, 5, 5, 15.5, 11.5, 16);
            default -> Block.box(4, 0, 4, 12, 16, 12);
        });
        this.style = style;
    }

    @Override
    protected Port port(Direction face) {
        if (style == PylonStyle.WALL) return plate(face, 8, 2, 2);
        return face == Direction.DOWN ? Port.at(8, 0, 8, 0.4) : Port.at(8, 1.5, 8, style.legs > 0 ? 1.4 : 4.4);
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new PylonBlockEntity(pos, s); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        if (s == null) return null;
        for (BlockPos o : style.parts()) {
            BlockPos p = ctx.getClickedPos().offset(o);
            if (!ctx.getLevel().isOutsideBuildHeight(p) && ctx.getLevel().getBlockState(p).canBeReplaced()) continue;
            if (ctx.getPlayer() != null && ctx.getLevel().isClientSide) ctx.getPlayer().displayClientMessage(Component.translatable("msg.electricity.pylon.room", style.height), true);
            return null;
        }
        return s;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (level.isClientSide) return;
        for (BlockPos o : style.parts()) {
            level.setBlock(pos.offset(o), ElectricityMod.PYLON_PART.defaultBlockState(), 2);
            if (level.getBlockEntity(pos.offset(o)) instanceof PylonPartBlock.Entity e) e.set(pos, style, s.getValue(FACING));
        }
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(s, level, pos, now, moved);
        if (s.is(now.getBlock()) || level.isClientSide) return;
        for (BlockPos o : style.parts()) if (level.getBlockEntity(pos.offset(o)) instanceof PylonPartBlock.Entity e && pos.equals(e.base())) level.removeBlock(pos.offset(o), false);
    }

    @Override public VoxelShape getOcclusionShape(BlockState s, BlockGetter l, BlockPos p) { return net.minecraft.world.phys.shapes.Shapes.empty(); }
    @Override public VoxelShape getVisualShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return net.minecraft.world.phys.shapes.Shapes.empty(); }

    /** Pied du support dont ce bloc fait partie, ou null. */
    public static BlockPos base(BlockGetter level, BlockPos p) {
        if (level.getBlockState(p).getBlock() instanceof PylonBlock) return p;
        BlockPos b = level.getBlockEntity(p) instanceof PylonPartBlock.Entity e ? e.base() : null;
        return b != null && level.getBlockState(b).getBlock() instanceof PylonBlock ? b : null;
    }
}
