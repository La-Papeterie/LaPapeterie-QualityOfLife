package com.electricity.item;

import com.electricity.block.PylonBlock;
import com.electricity.block.PylonBlockEntity;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Bobine de ligne aérienne : un clic sur un support, un clic sur le suivant, et les fils se tendent. Le même geste sur une ligne la retire. */
public class LineItem extends Item {
    /** Portée d'une ligne, et longueur tirée d'une bobine, en blocs. */
    public static final int REACH = 96, PER_COIL = 16;
    private static final int MOST = 8;

    public LineItem(Properties p) { super(p); }

    public static BlockPos from(ItemStack s) { return s.getItem() instanceof LineItem && s.hasTag() && s.getTag().contains("Line") ? BlockPos.of(s.getTag().getLong("Line")) : null; }

    private static void from(ItemStack s, BlockPos p) {
        if (p != null) s.getOrCreateTag().putLong("Line", p.asLong());
        else if (s.hasTag()) {
            s.getTag().remove("Line");
            if (s.getTag().isEmpty()) s.setTag(null); // sinon les bobines ne s'empilent plus
        }
    }

    private static int coils(BlockPos a, BlockPos b) { return Math.max(1, (int) Math.ceil(Math.sqrt(a.distSqr(b)) / PER_COIL)); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player p = ctx.getPlayer();
        BlockPos to = PylonBlock.base(ctx.getLevel(), ctx.getClickedPos());
        if (p == null || to == null) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack s = ctx.getItemInHand();
        BlockPos from = from(s);
        Grid grid = Grid.of(level);
        Node a = from == null ? null : grid.get(from), b = grid.get(to);
        if (a == null || a.kind != Node.Kind.PYLON || from.equals(to)) {
            boolean again = to.equals(from);
            from(s, again ? null : to);
            tell(p, again ? "msg.electricity.line.cleared" : "msg.electricity.line.first", again ? ChatFormatting.GRAY : ChatFormatting.AQUA);
            return InteractionResult.CONSUME;
        }
        if (b == null) return InteractionResult.CONSUME;
        int coils = coils(from, to);
        boolean free = p.getAbilities().instabuild;
        if (a.lines.contains(b.pos)) {
            grid.line(a, b, false);
            if (!free) p.getInventory().placeItemBackInInventory(new ItemStack(this, coils));
            tell(p, "msg.electricity.line.removed", ChatFormatting.YELLOW);
        } else if (!from.closerThan(to, REACH)) {
            tell(p, "msg.electricity.line.far", ChatFormatting.RED, REACH);
            return InteractionResult.CONSUME;
        } else if (a.lines.size() >= MOST || b.lines.size() >= MOST) {
            tell(p, "msg.electricity.line.full", ChatFormatting.RED, MOST);
            return InteractionResult.CONSUME;
        } else if (!free && s.getCount() < coils) {
            tell(p, "msg.electricity.line.short", ChatFormatting.RED, coils);
            return InteractionResult.CONSUME;
        } else {
            grid.line(a, b, true);
            if (!free) s.shrink(coils);
            tell(p, "msg.electricity.line.done", ChatFormatting.GREEN, Math.round(Math.sqrt(from.distSqr(to))));
        }
        for (Node n : new Node[]{a, b}) if (level.isLoaded(BlockPos.of(n.pos)) && level.getBlockEntity(BlockPos.of(n.pos)) instanceof PylonBlockEntity e) e.show(n);
        level.playSound(null, to, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 0.7F);
        // On continue la ligne depuis ce support.
        if (!s.isEmpty()) from(s, to);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!p.isShiftKeyDown() || from(s) == null) return InteractionResultHolder.pass(s);
        from(s, null);
        if (!level.isClientSide) tell(p, "msg.electricity.line.cleared", ChatFormatting.GRAY);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static void tell(Player p, String key, ChatFormatting color, Object... args) { p.displayClientMessage(Component.translatable(key, args).withStyle(color), true); }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        for (int i = 1; i <= 3; i++) tip.add(Component.translatable("tooltip.electricity.overhead_line." + i, i == 3 ? new Object[]{PER_COIL, REACH} : new Object[0]).withStyle(ChatFormatting.GRAY));
    }
}
