package com.electricity.block;

import com.electricity.ElectricityMod;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class FurnaceMenu extends AbstractContainerMenu {
    private final Container box;
    public final ContainerData data;

    public FurnaceMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(2), new SimpleContainerData(3)); }

    public FurnaceMenu(int id, Inventory inv, Container box, ContainerData data) {
        super(ElectricityMod.FURNACE_MENU, id);
        this.box = box;
        this.data = data;
        addSlot(new Slot(box, 0, 44, 35));
        addSlot(new Slot(box, 1, 116, 35) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
        });
        for (int y = 0; y < 3; y++) for (int x = 0; x < 9; x++) addSlot(new Slot(inv, 9 + x + y * 9, 8 + x * 18, 84 + y * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 142));
        addDataSlots(data);
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        Slot slot = slots.get(i);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), old = s.copy();
        if (i < 2 ? !moveItemStackTo(s, 2, 38, true) : !moveItemStackTo(s, 0, 1, false)) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(p, s);
        return old;
    }
}
