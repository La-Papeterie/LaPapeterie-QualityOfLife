package fr.lapapeterie.vehicules.chantier;

import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Contenu d'une case de tas : au plus {@link TasBlock#MAX} unités, toutes matières confondues. */
public class TasBlockEntity extends BlockEntity {
    final int[] contenu = new int[Vrac.TOUS.length];
    private int dernier;

    public TasBlockEntity(BlockPos p, BlockState s) {
        super(ModBlockEntities.TAS.get(), p, s);
    }

    public int total() {
        return Vrac.total(contenu);
    }

    /** Matière visible : la dernière versée, sinon la principale. */
    public Vrac dessus() {
        return contenu[dernier] > 0 ? Vrac.TOUS[dernier] : Vrac.principale(contenu);
    }

    void vide() {
        java.util.Arrays.fill(contenu, 0);
    }

    void ajoute(Vrac v) {
        contenu[v.ordinal()]++;
        dernier = v.ordinal();
        maj();
    }

    Vrac retire() {
        Vrac v = dessus();
        if (v == null) return null;
        contenu[v.ordinal()]--;
        if (total() == 0) level.removeBlock(worldPosition, false);
        else maj();
        return v;
    }

    private void maj() {
        setChanged();
        BlockState s = getBlockState().setValue(TasBlock.COUCHES, total());
        if (s != getBlockState()) level.setBlock(worldPosition, s, Block.UPDATE_ALL);
        level.sendBlockUpdated(worldPosition, s, s, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putIntArray("contenu", contenu);
        t.putByte("dernier", (byte) dernier);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        vide();
        int[] q = t.getIntArray("contenu");
        System.arraycopy(q, 0, contenu, 0, Math.min(q.length, contenu.length));
        dernier = Math.floorMod(t.getByte("dernier"), contenu.length);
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
