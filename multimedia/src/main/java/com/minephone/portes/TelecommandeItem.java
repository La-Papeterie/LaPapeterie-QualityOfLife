package com.minephone.portes;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Télécommande de portes. Accroupi et clic droit sur une porte : l'associer ; clic droit : ouvrir la porte choisie ; accroupi et clic
 * droit en l'air : la liste. Contenu : « portes » (dim, p, c = code, n = nom) et « choix ». Le code est vérifié par le serveur.
 */
public class TelecommandeItem extends Item {
    /** Ouvre la liste ; posé par le client. */
    public static Runnable ouvre = () -> {};

    public TelecommandeItem(Properties p) {
        super(p);
    }

    public static ItemStack tenue(Player p) {
        return p.getMainHandItem().getItem() instanceof TelecommandeItem ? p.getMainHandItem() : p.getOffhandItem().getItem() instanceof TelecommandeItem ? p.getOffhandItem() : ItemStack.EMPTY;
    }

    public static ListTag portes(ItemStack s) {
        return s.getTag() == null ? new ListTag() : s.getTag().getList("portes", Tag.TAG_COMPOUND);
    }

    public static int choix(ItemStack s) {
        return s.getTag() == null ? 0 : Math.max(0, Math.min(portes(s).size() - 1, s.getTag().getInt("choix")));
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null || !p.isShiftKeyDown() || Portes.maitre(c.getLevel(), c.getClickedPos()) == null) return InteractionResult.PASS;
        if (p instanceof ServerPlayer s) Telecommandes.associe(s, c.getItemInHand(), c.getClickedPos());
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (p.isShiftKeyDown()) {
            if (level.isClientSide) ouvre.run();
        } else if (p instanceof ServerPlayer o) Telecommandes.appuie(o, s, choix(s));
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag f) {
        ListTag l = portes(s);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = l.getCompound(i);
            tip.add(Component.literal((i == choix(s) ? "▶ " : "   ") + c.getString("n")).withStyle(i == choix(s) ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        }
        tip.add(Component.literal("Accroupi + clic droit sur une porte : l'associer").withStyle(ChatFormatting.GRAY));
        if (!l.isEmpty()) {
            tip.add(Component.literal("Clic droit : ouvrir ou fermer").withStyle(ChatFormatting.BLUE));
            tip.add(Component.literal("Accroupi + clic droit en l'air : mes portes").withStyle(ChatFormatting.BLUE));
        }
    }
}
