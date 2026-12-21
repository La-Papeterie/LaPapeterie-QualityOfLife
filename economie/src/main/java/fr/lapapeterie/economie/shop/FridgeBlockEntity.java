package fr.lapapeterie.economie.shop;

import fr.lapapeterie.economie.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Frigo vitré de magasin : 4 clayettes de 3 cases, comme une étagère. On ouvre la porte d'un clic,
 * puis on prend l'article visé.
 */
public class FridgeBlockEntity extends ShelfBlockEntity {
    /** Articles d'un ancien frigo (inventaire 27 places) qui n'ont pas trouvé de case : rendus au premier employé. */
    private final List<ItemStack> leftovers = new ArrayList<>();
    /** Heure de fermeture automatique de la porte. */
    public long closeAt;

    public FridgeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FRIDGE.get(), pos, state);
    }

    public List<ItemStack> leftovers() {
        return leftovers;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!leftovers.isEmpty()) {
            NonNullList<ItemStack> list = NonNullList.withSize(leftovers.size(), ItemStack.EMPTY);
            for (int i = 0; i < leftovers.size(); i++) {
                list.set(i, leftovers.get(i));
            }
            CompoundTag left = new CompoundTag();
            ContainerHelper.saveAllItems(left, list);
            tag.put("leftovers", left);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        leftovers.clear();
        if (tag.contains("leftovers")) {
            NonNullList<ItemStack> list = NonNullList.withSize(256, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("leftovers"), list);
            list.stream().filter(s -> !s.isEmpty()).forEach(leftovers::add);
        }
        if (tag.contains("Items") && !tag.contains("slots")) {
            // Ancien frigo (1.3 à 1.4.2) : on range son inventaire dans les cases
            NonNullList<ItemStack> old = NonNullList.withSize(27, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, old);
            for (ItemStack stack : old) {
                Antivol.remove(stack);
                for (int slot = 0; slot < style().slots() && !stack.isEmpty(); slot++) {
                    stack.shrink(add(slot, stack));
                }
                if (!stack.isEmpty()) {
                    leftovers.add(stack);
                }
            }
        }
    }
}
