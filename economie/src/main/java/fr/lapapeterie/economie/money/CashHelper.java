package fr.lapapeterie.economie.money;

import fr.lapapeterie.economie.item.CurrencyItem;
import fr.lapapeterie.economie.registry.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Manipulation de l'argent liquide présent dans l'inventaire d'un joueur.
 */
public final class CashHelper {
    private CashHelper() {}

    /** Total du liquide (pièces + billets) porté par le joueur, en centimes. */
    public static long countCash(Player player) {
        long total = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof CurrencyItem currency) {
                total += currency.getDenomination().cents() * stack.getCount();
            }
        }
        return total;
    }

    /** Retire tout le liquide de l'inventaire et renvoie le montant retiré. */
    public static long removeAllCash(Player player) {
        long total = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof CurrencyItem currency) {
                total += currency.getDenomination().cents() * stack.getCount();
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        return total;
    }

    /**
     * Fait payer un montant en liquide. La monnaie est rendue automatiquement
     * avec le moins de pièces et billets possible.
     * @return false (et rien n'est retiré) si le joueur n'a pas assez de liquide.
     */
    public static boolean takeCash(Player player, long cents) {
        if (cents < 0 || countCash(player) < cents) {
            return false;
        }
        long total = removeAllCash(player);
        giveCash(player, total - cents, false);
        return true;
    }

    /**
     * Donne un montant en liquide au joueur (ce qui ne rentre pas dans l'inventaire tombe au sol).
     * @param billsOnly si vrai, on donne des billets en priorité (un éventuel reste inférieur à 5 € est rendu en pièces).
     */
    public static void giveCash(Player player, long cents, boolean billsOnly) {
        long remaining = cents;
        for (Denomination denomination : Denomination.descending()) {
            if (billsOnly && !denomination.isBill() && remaining >= Denomination.BILLET_5_EUROS.cents()) {
                continue;
            }
            long count = remaining / denomination.cents();
            remaining -= count * denomination.cents();
            while (count > 0) {
                int size = (int) Math.min(count, 64);
                ItemStack stack = new ItemStack(ModItems.money(denomination), size);
                player.getInventory().add(stack);
                if (!stack.isEmpty()) {
                    player.drop(stack, false);
                }
                count -= size;
            }
        }
    }
}
