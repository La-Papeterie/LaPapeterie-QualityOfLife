package com.minephone.immo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongConsumer;

/** Panneau immobilier : « À vendre » ou « À louer », le prix et le nom du logement voisin. Clic : l'annonce sur le téléphone. */
public class PanneauBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Ouvre l'annonce ; posé par le client. */
    public static LongConsumer ouvre = id -> {};
    private static final VoxelShape X = Shapes.or(box(1.2, 0, 7, 3.2, 16, 9), box(3, 8, 7, 15.6, 16, 9)), Z = Shapes.or(box(7, 0, 1.2, 9, 16, 3.2), box(7, 8, 3, 9, 16, 15.6)),
            XI = Shapes.or(box(12.8, 0, 7, 14.8, 16, 9), box(.4, 8, 7, 13, 16, 9)), ZI = Shapes.or(box(7, 0, 12.8, 9, 16, 14.8), box(7, 8, .4, 9, 16, 13));

    public PanneauBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case NORTH -> X;
            case SOUTH -> XI;
            case EAST -> Z;
            default -> ZI;
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
        // Côté client seulement : une région WorldGuard refuserait le clic d'un visiteur au serveur
        if (l.isClientSide && l.getBlockEntity(p) instanceof Entite e) ouvre.accept(e.id);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Entite(p, s);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : (w, p, st, e) -> {
            if (w.getGameTime() % 40 == Math.floorMod(p.asLong(), 40) && e instanceof Entite x) x.lit((ServerLevel) w);
        };
    }

    public static class Entite extends BlockEntity {
        public long id;
        public String titre = "", prix = "", nom = "";

        public Entite(BlockPos p, BlockState s) {
            super(Immo.PANNEAU_BE.get(), p, s);
        }

        private void lit(ServerLevel w) {
            CompoundTag l = Logements.autour(w, worldPosition, Logements.MARGE);
            long i = l == null ? 0 : l.getLong("id"), vente = l == null ? 0 : l.getLong("prix"), loyer = l == null ? 0 : l.getLong("loyer");
            boolean loue = l != null && !l.getString("locataire").isEmpty();
            String a = l == null ? "" : loue ? "LOUÉ" : vente > 0 ? "À VENDRE" : loyer > 0 ? "À LOUER" : Logements.chef(l) != null ? "OCCUPÉ" : "LIBRE",
                    b = l == null || loue ? "" : vente > 0 ? com.minephone.server.ServerEco.money(vente) : loyer > 0 ? com.minephone.server.ServerEco.money(loyer) + " / sem." : "",
                    n = l == null ? "" : l.getString("nom");
            if (i == id && a.equals(titre) && b.equals(prix) && n.equals(nom)) return;
            id = i;
            titre = a;
            prix = b;
            nom = n;
            setChanged();
            w.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            t.putLong("Id", id);
            t.putString("Titre", titre);
            t.putString("Prix", prix);
            t.putString("Nom", nom);
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            id = t.getLong("Id");
            titre = t.getString("Titre");
            prix = t.getString("Prix");
            nom = t.getString("Nom");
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
