package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public class FeuEntity extends Synced implements Piece {
    private final Lien lien = new Lien();

    public FeuEntity(BlockPos p, BlockState s) { super(ElectricityMod.FEU_ENTITY, p, s); }

    void teinte(int t) { if (getBlockState().getValue(FeuBlock.TEINTE) != t) level.setBlock(worldPosition, getBlockState().setValue(FeuBlock.TEINTE, t), 2 | 16); }

    void allume(boolean on) { if (getBlockState().getValue(BlockStateProperties.LIT) != on) level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, on), 2 | 16); }

    @Override public Lien lien() { return lien; }
    @Override public void montre() { setChanged(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        lien.save(t);
    }

    @Override
    public void load(CompoundTag t) {
        lien.load(t);
        super.load(t);
    }
}
