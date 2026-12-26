package com.electricity.item;

import com.electricity.block.CableBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.OutletBlockEntity;
import com.electricity.block.ShutterBlock;
import com.electricity.block.ShutterBlockEntity;
import com.electricity.block.ShutterSwitchBlockEntity;
import com.electricity.block.SwitchBlock;
import com.electricity.block.SwitchBlockEntity;
import com.electricity.compat.Cinema;
import com.electricity.compat.Furniture;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mallette d'électricien. Tenue en main, elle montre le réseau à travers les murs.
 * Clic sur un câble caché : le dévoile. Clic sur un interrupteur puis sur des lampes : les relie. Clic sur une prise puis sur une lampe à poser : la branche.
 */
public class ToolCaseItem extends Item {
    public ToolCaseItem(Properties p) { super(p); }

    /** Appareil choisi (interrupteur ou prise) et touche, dans les données de l'objet : le client les voit aussi. */
    public static BlockPos selected(ItemStack s) { return s.hasTag() && s.getTag().contains("Sel") ? BlockPos.of(s.getTag().getLong("Sel")) : null; }

    public static int key(ItemStack s) { return s.hasTag() ? s.getTag().getInt("Key") : 0; }

    private static void select(ItemStack s, BlockPos p, int key) {
        CompoundTag t = s.getOrCreateTag();
        if (p == null) {
            t.remove("Sel");
            t.remove("Key");
        } else {
            t.putLong("Sel", p.asLong());
            t.putInt("Key", key);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = Furniture.master(level, ctx.getClickedPos()), volet = ShutterBlock.master(level, pos);
        if (volet != null) pos = volet;
        BlockState s = level.getBlockState(pos);
        ItemStack stack = ctx.getItemInHand();
        Player p = ctx.getPlayer();
        if (p == null) return InteractionResult.PASS;
        var be = level.getBlockEntity(pos);
        boolean pc = Cinema.computer(be);
        boolean known = pc || Cinema.isOld(s) || be instanceof SwitchBlockEntity || be instanceof ShutterSwitchBlockEntity || be instanceof ShutterBlockEntity || be instanceof OutletBlockEntity || be instanceof LampBlockEntity || Furniture.appliance(be) || s.getBlock() instanceof CableBlock && s.getValue(CableBlock.COVERED);
        if (!known) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (be instanceof SwitchBlockEntity sw) {
            int k = ((SwitchBlock) s.getBlock()).key(s, pos, ctx.getClickLocation());
            select(stack, pos, k);
            tell(p, "msg.electricity.link.switch", ChatFormatting.AQUA, k + 1, sw.links[k].size());
        } else if (be instanceof ShutterSwitchBlockEntity sw) {
            select(stack, pos, 0);
            tell(p, "msg.electricity.shutter.switch", ChatFormatting.AQUA, sw.links.size());
        } else if (be instanceof ShutterBlockEntity sh) shutter(sl, p, stack, sh);
        else if (be instanceof OutletBlockEntity) {
            select(stack, pos, 0);
            tell(p, "msg.electricity.link.outlet", ChatFormatting.AQUA);
        } else if (pc) {
            select(stack, pos, 0);
            tell(p, "msg.electricity.link.cinema", ChatFormatting.AQUA);
        } else if (be instanceof LampBlockEntity lamp) link(sl, p, stack, lamp);
        else if (Furniture.appliance(be)) plug(sl, p, stack, pos);
        else if (Cinema.convert(sl, pos, s)) {
            tell(p, "msg.electricity.converted", ChatFormatting.GREEN);
            level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        else {
            CableBlock.uncover(level, pos, s);
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.BLOCKS, 0.6F, 1.3F);
        }
        return InteractionResult.CONSUME;
    }

    /** Télé ou électroménager : seulement sur une prise. */
    private static void plug(ServerLevel sl, Player p, ItemStack stack, BlockPos pos) {
        BlockPos from = selected(stack);
        if (from == null || !sl.isLoaded(from) || !(sl.getBlockEntity(from) instanceof OutletBlockEntity o)) tell(p, "msg.electricity.link.outlet_first", ChatFormatting.GOLD);
        else if (!from.closerThan(pos, OutletBlockEntity.CORD) && !Furniture.pluggedAt(sl.getBlockEntity(pos), from)) tell(p, "msg.electricity.link.far", ChatFormatting.RED, (int) OutletBlockEntity.CORD);
        else {
            boolean on = o.toggle(pos);
            tell(p, on ? "msg.electricity.link.appliance" : "msg.electricity.link.appliance.off", on ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
            sl.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
    }

    /** Relie un volet au bouton choisi, ou l'en retire. Des volets côte à côte ne comptent que pour un. */
    private static void shutter(ServerLevel sl, Player p, ItemStack stack, ShutterBlockEntity sh) {
        BlockPos from = selected(stack);
        if (from == null || !sl.isLoaded(from) || !(sl.getBlockEntity(from) instanceof ShutterSwitchBlockEntity sw)) {
            tell(p, "msg.electricity.shutter.first", ChatFormatting.GOLD);
            return;
        }
        boolean had = false;
        for (ShutterBlockEntity o : sh.run()) had |= sw.links.remove(o.getBlockPos().asLong());
        if (had) tell(p, "msg.electricity.shutter.removed", ChatFormatting.YELLOW, sw.links.size());
        else if (!sw.reaches(sl, sh)) {
            tell(p, sw.connectable() ? "msg.electricity.shutter.far" : "msg.electricity.shutter.not_wired", ChatFormatting.RED);
            return;
        } else {
            sw.links.add(sh.getBlockPos().asLong());
            tell(p, "msg.electricity.shutter.added", ChatFormatting.GREEN, sw.links.size());
        }
        sw.sync();
        sl.playSound(null, sh.getBlockPos(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.6F);
    }

    private static void link(ServerLevel sl, Player p, ItemStack stack, LampBlockEntity lamp) {
        BlockPos from = selected(stack);
        if (from == null || !sl.isLoaded(from)) {
            tell(p, "msg.electricity.link.first", ChatFormatting.GOLD);
            return;
        }
        long id = lamp.getBlockPos().asLong();
        if (sl.getBlockEntity(from) instanceof SwitchBlockEntity sw) {
            var set = sw.links[key(stack)];
            if (set.remove(id)) tell(p, "msg.electricity.link.removed", ChatFormatting.YELLOW, set.size());
            else if (!sw.wired(sl, lamp)) {
                tell(p, "msg.electricity.link.not_wired", ChatFormatting.RED);
                return;
            } else {
                set.add(id);
                tell(p, "msg.electricity.link.added", ChatFormatting.GREEN, set.size());
            }
            sw.sync();
        } else if (sl.getBlockEntity(from) instanceof OutletBlockEntity o) {
            if (!lamp.style().plugged()) {
                tell(p, "msg.electricity.link.fixed", ChatFormatting.RED);
                return;
            }
            if (lamp.outlet == from.asLong()) {
                o.unplug(lamp);
                tell(p, "msg.electricity.link.unplugged", ChatFormatting.YELLOW);
            } else if (!from.closerThan(lamp.getBlockPos(), OutletBlockEntity.CORD)) {
                tell(p, "msg.electricity.link.far", ChatFormatting.RED, (int) OutletBlockEntity.CORD);
                return;
            } else {
                o.plug(lamp);
                tell(p, "msg.electricity.link.plugged", ChatFormatting.GREEN);
            }
        } else if (Cinema.computer(sl.getBlockEntity(from))) {
            if (from.equals(lamp.cinema)) {
                for (LampBlockEntity l : lamp.run()) l.join(null);
                tell(p, "msg.electricity.link.cinema.off", ChatFormatting.YELLOW);
            } else if (!Cinema.near(from, lamp.getBlockPos())) {
                tell(p, "msg.electricity.link.cinema.far", ChatFormatting.RED);
                return;
            } else {
                Cinema.link(sl, from, lamp);
                tell(p, "msg.electricity.link.cinema.on", ChatFormatting.GREEN);
            }
        } else {
            select(stack, null, 0);
            tell(p, "msg.electricity.link.first", ChatFormatting.GOLD);
            return;
        }
        sl.playSound(null, lamp.getBlockPos(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.6F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!p.isShiftKeyDown() || selected(s) == null) return InteractionResultHolder.pass(s);
        select(s, null, 0);
        if (!level.isClientSide) tell(p, "msg.electricity.link.cleared", ChatFormatting.GRAY);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static void tell(Player p, String key, ChatFormatting color, Object... args) { p.displayClientMessage(Component.translatable(key, args).withStyle(color), true); }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        for (int i = 1; i <= 4; i++) tip.add(Component.translatable("tooltip.electricity.tool_case." + i).withStyle(ChatFormatting.GRAY));
    }
}
