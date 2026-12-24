package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Moteur électrique à arbre : fait tourner Create, donc aussi les hélices, les roues à réaction et les paliers de Clockwork. */
public class ArbreBlock extends DirectionalKineticBlock implements IBE<ArbreEntity> {
    public ArbreBlock(Properties p) { super(p); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = getPreferredFacing(ctx);
        if (d == null || ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) d = ctx.getNearestLookingDirection().getOpposite();
        return defaultBlockState().setValue(FACING, d);
    }

    @Override public boolean hasShaftTowards(LevelReader w, BlockPos p, BlockState s, Direction f) { return f == s.getValue(FACING); }
    @Override public Direction.Axis getRotationAxis(BlockState s) { return s.getValue(FACING).getAxis(); }
    @Override public Class<ArbreEntity> getBlockEntityClass() { return ArbreEntity.class; }
    @Override public BlockEntityType<? extends ArbreEntity> getBlockEntityType() { return ElectricityMod.ARBRE_ENTITY; }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        ItemStack i = super.getCloneItemStack(l, p, s);
        return l.getBlockEntity(p) instanceof ArbreEntity e ? e.reglage().pose(i) : i;
    }

    @Override
    public void appendHoverText(ItemStack s, BlockGetter l, List<Component> tip, TooltipFlag f) {
        Reglage r = Reglage.lit(s, true);
        tip.add(Component.translatable("tooltip.electricity.shaft_motor", r.ch(), r.vmax(), Math.round(ArbreEntity.capacite(r) * r.vmax())).withStyle(ChatFormatting.AQUA));
    }
}
