package com.minephone.immo;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

/** Mètre laser : deux coins opposés du logement, puis un clic en l'air pour rédiger l'annonce. */
public class MetreItem extends Item {
    /** Ouvre le formulaire ; posé par le client. */
    public static Runnable ouvre = () -> {};

    public MetreItem(Properties p) {
        super(p);
    }

    private static ItemStack tenu(Player p) {
        return p.getMainHandItem().getItem() instanceof MetreItem ? p.getMainHandItem() : p.getOffhandItem().getItem() instanceof MetreItem ? p.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Coins posés dans ce monde avec le mètre tenu en main ; le second est null s'il manque. Null si rien. */
    public static BlockPos[] mesure(Player p) {
        CompoundTag t = tenu(p).getTag();
        if (t == null || !t.contains("A") || !t.getString("Dim").equals(p.level().dimension().location().toString())) return null;
        return new BlockPos[]{BlockPos.of(t.getLong("A")), t.contains("B") ? BlockPos.of(t.getLong("B")) : null};
    }

    static BlockPos[] coins(Player p) {
        BlockPos[] c = mesure(p);
        return c == null || c[1] == null ? null : c;
    }

    static void vide(Player p) {
        tenu(p).setTag(null);
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!c.getLevel().isClientSide) {
            BlockPos[] m = mesure(p);
            CompoundTag t = c.getItemInHand().getOrCreateTag();
            if (m == null || m[1] != null || p.isShiftKeyDown()) { // premier coin, ou on recommence
                t.putString("Dim", c.getLevel().dimension().location().toString());
                t.putLong("A", c.getClickedPos().asLong());
                t.remove("B");
                p.displayClientMessage(Component.literal("Premier coin posé : clique le coin opposé, en haut"), true);
            } else {
                t.putLong("B", c.getClickedPos().asLong());
                Logements.Zone z = Logements.Zone.de(m[0], c.getClickedPos());
                BlockPos k = z.b().subtract(z.a()).offset(1, 1, 1);
                p.displayClientMessage(Component.literal(k.getX() + " × " + k.getZ() + " blocs, " + k.getY() + " de haut. Mets-toi devant l'entrée et clique en l'air"), true);
            }
            c.getLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(), net.minecraft.sounds.SoundSource.PLAYERS, .5f, 1.8f);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        if (level.isClientSide) {
            if (coins(p) != null) ouvre.run();
            else p.displayClientMessage(Component.literal("Clique d'abord deux coins opposés du logement"), true);
        }
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag f) {
        tip.add(Component.literal("Clic sur deux coins opposés, puis en l'air").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("pour vendre ou louer un logement").withStyle(ChatFormatting.GRAY));
    }
}
