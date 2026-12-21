package fr.lapapeterie.economie.item;

import fr.lapapeterie.economie.money.Denomination;
import fr.lapapeterie.economie.money.MoneyFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Une pièce ou un billet en euros. */
public class CurrencyItem extends Item {
    private final Denomination denomination;

    public CurrencyItem(Denomination denomination) {
        super(new Item.Properties().stacksTo(64));
        this.denomination = denomination;
    }

    public Denomination getDenomination() {
        return denomination;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Valeur : " + MoneyFormat.format(denomination.cents())).withStyle(ChatFormatting.GRAY));
        if (stack.getCount() > 1) {
            tooltip.add(Component.literal("Total : " + MoneyFormat.format(denomination.cents() * stack.getCount()))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
