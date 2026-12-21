package fr.lapapeterie.economie.item;

import fr.lapapeterie.economie.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Carte bancaire nominative. Elle n'est utilisable que par son titulaire,
 * et seulement tant qu'elle n'a pas été remplacée (opposition).
 */
public class BankCardItem extends Item {
    private static final String TAG_OWNER = "Titulaire";
    private static final String TAG_OWNER_NAME = "TitulaireNom";
    private static final String TAG_NUMBER = "Numero";

    public BankCardItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(UUID owner, String ownerName, String number) {
        ItemStack stack = new ItemStack(ModItems.CARTE_BANCAIRE.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID(TAG_OWNER, owner);
        tag.putString(TAG_OWNER_NAME, ownerName);
        tag.putString(TAG_NUMBER, number);
        return stack;
    }

    @Nullable
    public static UUID getOwner(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(TAG_OWNER) ? tag.getUUID(TAG_OWNER) : null;
    }

    @Nullable
    public static String getNumber(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_NUMBER) ? tag.getString(TAG_NUMBER) : null;
    }

    /** « **** **** **** 1234 » */
    public static String mask(String number) {
        if (number == null || number.length() < 4) {
            return "****";
        }
        return "**** **** **** " + number.substring(number.length() - 4);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_NUMBER)) {
            tooltip.add(Component.literal("Carte vierge").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.literal("Titulaire : " + tag.getString(TAG_OWNER_NAME)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(mask(tag.getString(TAG_NUMBER))).withStyle(ChatFormatting.DARK_GRAY));
    }
}
