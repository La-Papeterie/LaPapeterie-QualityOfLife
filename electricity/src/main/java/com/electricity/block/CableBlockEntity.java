package com.electricity.block;

import com.electricity.ElectricityMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;

/** Mémorise le bloc qui cache le câble. */
public class CableBlockEntity extends Synced implements Covered {
    private BlockState cover;

    public CableBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.CABLE_ENTITY, pos, state); }

    @Override public BlockState getCover() { return cover; }

    public void setCover(BlockState s) {
        cover = s;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (cover != null) tag.put("Cover", NbtUtils.writeBlockState(cover));
    }

    @Override
    public void load(CompoundTag tag) {
        cover = tag.contains("Cover") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Cover")) : null;
        super.load(tag);
    }

    /** Lu par le modèle pendant la construction du chunk. */
    public Object getRenderData() { return cover; }
}
