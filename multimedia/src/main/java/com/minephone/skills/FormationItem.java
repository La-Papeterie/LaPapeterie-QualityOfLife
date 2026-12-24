package com.minephone.skills;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** Livre de formation d'un métier : se lit partout, se valide à l'école. Le contenu est dans assets/multimedia/formations/(métier).txt. */
public class FormationItem extends Item {
    /** Ouvre le livre ; posé par le client. */
    public static Consumer<String> ouvre = m -> {};
    public final String metier;

    public FormationItem(Properties p, String metier) {
        super(p);
        this.metier = metier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) ouvre.accept(metier);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag f) {
        tip.add(Component.literal("Clic droit pour lire").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Terminé à l'école : +Intelligence").withStyle(ChatFormatting.BLUE));
    }
}
