package fr.lapapeterie.vehicules.item;

import fr.lapapeterie.vehicules.registration.RegistrationData;
import fr.lapapeterie.vehicules.registry.ModItems;
import fr.lapapeterie.vehicules.service.Cles;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Clé d'un véhicule immatriculé : clic droit pour verrouiller ou déverrouiller à distance. Un objet par style ; le lien est dans ses données. */
public class CleItem extends Item {
    public CleItem(Properties properties) {
        super(properties);
    }

    public static ItemStack cree(RegistrationData.Registration r) {
        ItemStack s = new ItemStack(ModItems.CLES.get(Cles.style(r.type)).get());
        CompoundTag t = s.getOrCreateTag();
        t.putUUID("Vehicule", r.vehicle);
        t.putString("Immatriculation", r.plate);
        t.putString("Modele", r.model);
        t.putInt("Cle", r.cle);
        return s;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) Cles.actionne(p, s);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null || !t.contains("Immatriculation") ? super.getName(s) : Component.literal("Clé — " + t.getString("Modele"));
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> l, TooltipFlag flag) {
        CompoundTag t = s.getTag();
        if (t == null || !t.contains("Immatriculation")) {
            l.add(Component.literal("Clé vierge : demandez la vôtre à la préfecture").withStyle(ChatFormatting.GRAY));
            return;
        }
        l.add(Component.literal(t.getString("Immatriculation")).withStyle(ChatFormatting.WHITE));
        l.add(Component.literal("Clic droit : verrouiller ou déverrouiller").withStyle(ChatFormatting.GRAY));
    }
}
