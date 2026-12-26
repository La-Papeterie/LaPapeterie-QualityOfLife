package com.electricity.block;

import com.electricity.ElectricityMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Mémorise le bloc qui cache le câble, et ce que gardait son entité (aspect des blocs décoratifs des mods). */
public class CableBlockEntity extends Synced implements Covered {
    private BlockState cover;
    private CompoundTag data;
    /** Entité du bloc montré, jamais posée dans le monde : son modèle y lit ses matières. */
    private BlockEntity ghost;

    /** Ce que lit le modèle pendant la construction du chunk. */
    public record Look(BlockState state, BlockEntity entity) {}

    public CableBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.CABLE_ENTITY, pos, state); }

    @Override public BlockState getCover() { return cover; }

    public CompoundTag data() { return data; }

    public void setCover(BlockState s, CompoundTag data) {
        cover = s;
        this.data = data;
        ghost = null;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (cover != null) tag.put("Cover", NbtUtils.writeBlockState(cover));
        if (data != null) tag.put("CoverData", data);
    }

    @Override
    public void load(CompoundTag tag) {
        cover = tag.contains("Cover") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Cover")) : null;
        data = tag.contains("CoverData") ? tag.getCompound("CoverData") : null;
        ghost = null;
        super.load(tag);
    }

    /** Lu par le modèle, sur le thread du jeu. */
    public Object getRenderData() {
        if (cover == null) return null;
        if (ghost == null && data != null && level != null && cover.getBlock() instanceof EntityBlock e) try {
            ghost = e.newBlockEntity(worldPosition, cover);
            if (ghost != null) {
                ghost.setLevel(level);
                ghost.load(data);
            }
        } catch (RuntimeException ex) { // un mod qui exige d'être vraiment posé : le bloc garde son aspect par défaut
            ElectricityMod.LOGGER.warn("Apparence de {} incomplète : {}", cover, ex.toString());
            ghost = null;
            data = null;
        }
        return new Look(cover, ghost);
    }
}
