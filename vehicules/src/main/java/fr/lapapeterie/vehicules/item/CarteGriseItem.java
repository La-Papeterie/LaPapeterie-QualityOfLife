package fr.lapapeterie.vehicules.item;

import fr.lapapeterie.vehicules.registration.RegistrationData;
import fr.lapapeterie.vehicules.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** Certificat d'immatriculation (« carte grise ») d'un véhicule. */
public class CarteGriseItem extends Item {
    public CarteGriseItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(RegistrationData.Registration registration) {
        ItemStack stack = new ItemStack(ModItems.CARTE_GRISE.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("Immatriculation", registration.plate);
        tag.putUUID("Vehicule", registration.vehicle);
        tag.putString("Modele", registration.model);
        tag.putUUID("Titulaire", registration.owner);
        tag.putString("TitulaireNom", registration.ownerName);
        tag.putLong("Date", registration.date);
        tag.putInt("Serie", registration.serial);
        return stack;
    }

    @Nullable
    public static String getPlate(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("Immatriculation") ? tag.getString("Immatriculation") : null;
    }

    @Override
    public Component getName(ItemStack stack) {
        String plate = getPlate(stack);
        return plate == null ? super.getName(stack)
                : Component.translatable(getDescriptionId(stack)).append(" — " + plate);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("Immatriculation")) {
            tooltip.add(Component.literal("Document vierge").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.literal("A. Immatriculation : " + tag.getString("Immatriculation")).withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.literal("B. Date : " + fr.lapapeterie.vehicules.util.GameDate.format(tag.getLong("Date"), false)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("C.1 Titulaire : " + tag.getString("TitulaireNom")).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("D.3 Modèle : " + tag.getString("Modele")).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("N° de formule : " + tag.getInt("Serie")).withStyle(ChatFormatting.DARK_GRAY));
    }
}
