package fr.lapapeterie.mobilier.compat;

import com.mrcrayfish.furniture.refurbished.electricity.Connection;
import com.mrcrayfish.furniture.refurbished.electricity.IModuleNode;
import fr.lapapeterie.mobilier.MeubleEntity;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Appareil relié au réseau de Refurbished ; le mod Electricity alimente lui aussi tout ce qui est un {@link IModuleNode}. */
public final class Cable extends MeubleEntity implements IModuleNode {
    private final Set<Connection> liens = new HashSet<>();
    private final Set<BlockPos> sources = new HashSet<>();
    private boolean recoit, marche;

    private Cable(BlockPos p, BlockState s) {
        super(p, s);
    }

    public static MeubleEntity cree(BlockPos p, BlockState s) {
        return new Cable(p, s);
    }

    @Override public boolean alimente() { return marche || def().libre; }
    @Override public BlockPos getNodePosition() { return worldPosition; }
    @Override public Level getNodeLevel() { return level; }
    @Override public BlockEntity getNodeOwner() { return this; }
    @Override public boolean isNodePowered() { return marche; }

    @Override
    public void setNodePowered(boolean on) {
        marche = on;
        setChanged();
    }

    @Override public Set<Connection> getNodeConnections() { return liens; }
    @Override public void setNodeReceivingPower(boolean on) { recoit = on; }
    @Override public boolean isNodeReceivingPower() { return recoit; }
    @Override public Set<BlockPos> getPowerSources() { return sources; }

    @Override
    protected void retire() {
        onNodeDestroyed();
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        writeNodeNbt(t);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        readNodeNbt(t);
    }
}
