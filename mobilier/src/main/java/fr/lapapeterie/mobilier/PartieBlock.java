package fr.lapapeterie.mobilier;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloc invisible occupé par un grand meuble : tout est renvoyé au bloc maître. */
public class PartieBlock extends BaseEntityBlock {
    public PartieBlock() {
        super(BlockBehaviour.Properties.of().strength(1.2f, 3).noOcclusion().noLootTable().dynamicShape().pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, b) -> false).isSuffocating((s, l, b) -> false));
    }

    public static BlockPos maitre(BlockGetter l, BlockPos p) {
        BlockPos m = l.getBlockEntity(p) instanceof Entite e ? e.maitre() : null;
        return m != null && l.getBlockState(m).getBlock() instanceof MeubleBlock ? m : null;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        BlockPos m = maitre(l, p);
        if (m == null) return Shapes.empty();
        BlockState b = l.getBlockState(m);
        return ((MeubleBlock) b.getBlock()).def.forme(b.getValue(MeubleBlock.FACING), p.getX() - m.getX(), p.getY() - m.getY(), p.getZ() - m.getZ());
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        BlockPos m = maitre(l, p);
        return m == null || ((MeubleBlock) l.getBlockState(m).getBlock()).def.passe ? Shapes.empty() : getShape(s, l, p, c);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
        BlockPos m = maitre(l, p);
        if (m == null) return InteractionResult.PASS;
        BlockState b = l.getBlockState(m);
        return ((MeubleBlock) b.getBlock()).use(b, l, m, pl, hand, hit, p);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        BlockPos m = maitre(l, p);
        return m == null ? ItemStack.EMPTY : l.getBlockState(m).getBlock().getCloneItemStack(l, m, l.getBlockState(m));
    }

    @Override
    public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        BlockPos m = maitre(l, p);
        if (m != null && !l.isClientSide) l.destroyBlock(m, !pl.isCreative(), pl);
        super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        BlockPos m = s.is(n.getBlock()) || l.isClientSide ? null : maitre(l, p);
        super.onRemove(s, l, p, n, moved);
        if (m != null) l.destroyBlock(m, true); // explosion, machine : le meuble entier tombe
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Entite(p, s);
    }

    public static final class Entite extends BlockEntity {
        private BlockPos ecart;

        public Entite(BlockPos p, BlockState s) {
            super(Mobilier.PARTIE_ENTITE, p, s);
        }

        void maitre(BlockPos m) {
            ecart = m.subtract(worldPosition);
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }

        public BlockPos maitre() {
            return ecart == null ? null : worldPosition.offset(ecart);
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            if (ecart != null) t.put("Ecart", NbtUtils.writeBlockPos(ecart));
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            ecart = t.contains("Ecart") ? NbtUtils.readBlockPos(t.getCompound("Ecart")) : null;
        }

        @Override
        public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
