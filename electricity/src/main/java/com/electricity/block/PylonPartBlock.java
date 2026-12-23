package com.electricity.block;

import com.electricity.ElectricityMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Case du mât ou d'un pied : on peut y viser et casser le support, et on s'y cogne. Celles du mât dessinent chacune leur tranche du modèle. */
public class PylonPartBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public PylonPartBlock(Properties p) { super(p); }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new Entity(pos, s); }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        BlockPos b = PylonBlock.base(l, p);
        return b == null ? ItemStack.EMPTY : new ItemStack(l.getBlockState(b).getBlock());
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player p) {
        BlockPos b = PylonBlock.base(level, pos);
        if (b != null && !level.isClientSide) level.destroyBlock(b, !p.isCreative(), p);
        super.playerWillDestroy(level, pos, s, p);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        BlockPos b = s.is(now.getBlock()) || level.isClientSide ? null : PylonBlock.base(level, pos);
        super.onRemove(s, level, pos, now, moved);
        if (b != null) level.destroyBlock(b, true);
    }

    public static final class Entity extends Synced {
        private BlockPos offset;
        /** Tranche dessinée ici : support, orientation et hauteur ; null pour un pied. */
        private PylonStyle style;
        private Direction facing = Direction.NORTH;

        public Entity(BlockPos pos, BlockState s) { super(ElectricityMod.PYLON_PART_ENTITY, pos, s); }

        void set(BlockPos base, PylonStyle style, Direction facing) {
            offset = base.subtract(worldPosition);
            this.style = offset.getX() == 0 && offset.getZ() == 0 ? style : null;
            this.facing = facing;
            sync();
        }

        /** Lu à la construction du chunk. */
        public Object getRenderData() { return style == null ? null : new PylonStyle.Slice(style, facing, -offset.getY()); }

        public BlockPos base() { return offset == null ? null : worldPosition.offset(offset); }

        @Override
        protected void saveAdditional(CompoundTag t) {
            super.saveAdditional(t);
            if (offset != null) t.putLong("base", offset.asLong());
            if (style != null) t.putString("style", style.id);
            t.putByte("facing", (byte) facing.get2DDataValue());
        }

        @Override
        public void load(CompoundTag t) {
            offset = t.contains("base") ? BlockPos.of(t.getLong("base")) : null;
            style = null;
            for (PylonStyle s : PylonStyle.values()) if (s.id.equals(t.getString("style"))) style = s;
            facing = Direction.from2DDataValue(t.getByte("facing"));
            super.load(t);
        }
    }
}
