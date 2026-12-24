package com.minephone.justice;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Menottes : clic droit sur quelqu'un pour les passer ou les retirer. Réservées à la police, vérifié par le serveur. */
public class MenottesItem extends Item {
    public MenottesItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity e, InteractionHand h) {
        if (!(e instanceof Player)) return InteractionResult.PASS;
        if (p instanceof ServerPlayer a && e instanceof ServerPlayer o) ServerJustice.menotte(a, o);
        return InteractionResult.sidedSuccess(p.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag f) {
        tip.add(Component.literal("Police : clic droit sur quelqu'un").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Main vide sur une personne menottée : escorte, fouille…").withStyle(ChatFormatting.BLUE));
    }
}
