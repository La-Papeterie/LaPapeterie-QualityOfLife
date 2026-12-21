package fr.lapapeterie.vehicules.block;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Bloc appartenant au joueur qui l'a posé (gérant de station, gestionnaire de radar...). */
public abstract class OwnedBlockEntity extends BlockEntity {
    @Nullable
    protected UUID owner;
    protected String ownerName = "";

    protected OwnedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setOwner(Player player) {
        this.owner = player.getUUID();
        this.ownerName = fr.lapapeterie.economie.util.RpNames.of(player);
        setChanged();
    }

    @Nullable
    public UUID getOwner() {
        return owner;
    }

    public String getOwnerName() {
        return ownerName;
    }

    /** Le propriétaire, ou un opérateur du serveur. */
    public boolean canManage(ServerPlayer player) {
        return player.hasPermissions(2) || (owner != null && owner.equals(player.getUUID()));
    }

    /** Sauvegarde et renvoie les données aux clients (afficheurs). */
    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) {
            tag.putUUID("Proprietaire", owner);
        }
        tag.putString("ProprietaireNom", ownerName);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Proprietaire") ? tag.getUUID("Proprietaire") : null;
        ownerName = tag.getString("ProprietaireNom");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
