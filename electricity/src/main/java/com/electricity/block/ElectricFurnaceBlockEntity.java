package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import com.electricity.grid.Solver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Cuit au rythme de la puissance reçue : 8 s par objet sous 230 V. */
public class ElectricFurnaceBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, PowerUser {
    public static final int WATTS = 2500, TIME = 160;
    private static final int[] TOP = {0}, BOTTOM = {1};
    private NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private double progress, volts;
    private boolean cooking;

    /** Avancement (pour mille), tension, puissance. */
    private final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return i == 0 ? (int) (1000 * progress / TIME) : i == 1 ? (int) Math.round(volts) : cooking ? (int) (WATTS * ratio()) : 0; }
        @Override public void set(int i, int v) {}
        @Override public int getCount() { return 3; }
    };

    public ElectricFurnaceBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.FURNACE_ENTITY, pos, state); }

    private double ratio() { return volts < Solver.MIN_VOLTS ? 0 : Math.pow(volts / Solver.VOLTS, 2); }

    @Override public void onPower(Node n) { volts = n.live ? n.volts : 0; }

    void tick() {
        ItemStack in = items.get(0), out = items.get(1);
        ItemStack result = ItemStack.EMPTY;
        if (!in.isEmpty()) result = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, this, level).map(r -> r.assemble(this, level.registryAccess())).orElse(ItemStack.EMPTY);
        boolean ok = !result.isEmpty() && (out.isEmpty() || ItemStack.isSameItemSameTags(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize());
        if (ok != cooking) {
            cooking = ok;
            Grid.of((ServerLevel) level).watts(worldPosition, ok ? WATTS : 0);
        }
        boolean hot = ok && ratio() > 0;
        if (hot) {
            progress += ratio();
            if (progress >= TIME) {
                progress = 0;
                in.shrink(1);
                if (out.isEmpty()) items.set(1, result.copy());
                else out.grow(result.getCount());
            }
            setChanged();
        } else if (!ok) progress = 0;
        if (getBlockState().getValue(BlockStateProperties.LIT) != hot) level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, hot), 3);
    }

    @Override public int getContainerSize() { return 2; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { return ContainerHelper.removeItem(items, i, n); }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); }
    @Override public boolean stillValid(Player p) { return net.minecraft.world.Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); }
    @Override public boolean canPlaceItem(int i, ItemStack s) { return i == 0; }
    @Override public int[] getSlotsForFace(Direction d) { return d == Direction.DOWN ? BOTTOM : TOP; }
    @Override public boolean canPlaceItemThroughFace(int i, ItemStack s, Direction d) { return i == 0; }
    @Override public boolean canTakeItemThroughFace(int i, ItemStack s, Direction d) { return i == 1; }
    @Override protected Component getDefaultName() { return Component.translatable("block.electricity.electric_furnace"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new FurnaceMenu(id, inv, this, data); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        ContainerHelper.saveAllItems(t, items);
        t.putDouble("progress", progress);
        t.putDouble("volts", volts);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        items = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items);
        progress = t.getDouble("progress");
        volts = t.getDouble("volts");
    }
}
