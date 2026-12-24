package com.minephone.sante;

import net.minecraft.ChatFormatting;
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

/** Bandage, attelle, pommade ({@code blessure}) ou défibrillateur (null). Clic droit : se soigner soi-même ; pour quelqu'un d'autre, touche « Secourir ». */
public class SoinItem extends Item {
    public final Blessure blessure;

    public SoinItem(Properties p, @Nullable Blessure blessure) {
        super(p);
        this.blessure = blessure;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (blessure == null) return InteractionResultHolder.pass(s);
        if (player instanceof ServerPlayer p) ServerSante.commence(p, p, blessure.name());
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag f) {
        tip.add(Component.literal(blessure == null ? "Ranime une personne inconsciente" : "Soigne : " + blessure.nom.toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        if (blessure != null) tip.add(Component.literal("Clic droit : sur soi").withStyle(ChatFormatting.BLUE));
        tip.add(Component.keybind("key.multimedia.secourir").append(" : près d'un blessé").withStyle(ChatFormatting.BLUE));
    }
}
