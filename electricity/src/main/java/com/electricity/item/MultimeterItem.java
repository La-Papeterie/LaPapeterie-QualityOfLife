package com.electricity.item;

import com.electricity.block.BatteryBlock;
import com.electricity.compat.Furniture;
import com.electricity.grid.Grid;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.net.Net;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Multimètre : tenu en main, il montre le réseau ; un clic mesure tension, courant et puissance. */
public class MultimeterItem extends Item {
    public MultimeterItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = Furniture.master(level, ctx.getClickedPos()), volet = com.electricity.block.ShutterBlock.master(level, pos);
        if (volet != null) pos = volet;
        if (!(level.getBlockState(pos).getBlock() instanceof GridBlock) && !Furniture.is(level, pos)) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl && ctx.getPlayer() instanceof ServerPlayer p) {
            Node n = Grid.of(sl).get(pos);
            CompoundTag t = new CompoundTag();
            t.putString("kind", n == null ? "" : n.kind.name());
            t.putDouble("v", n == null ? 0 : n.volts);
            t.putDouble("a", n == null ? 0 : n.amps);
            t.putDouble("w", n == null ? 0 : n.kind.source() || n.kind == Node.Kind.BATTERY ? n.output : n.volts * n.amps);
            Net.toPlayer(p, "measure", t);
            p.displayClientMessage(report(n), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static Component report(Node n) {
        if (n == null) return Component.translatable("msg.electricity.isolated").withStyle(ChatFormatting.GRAY);
        String v = n.high ? String.format("%,.0f", n.volts * com.electricity.grid.Solver.HT) : String.format("%.1f", n.volts), a = String.format("%.2f", n.amps);
        return switch (n.kind) {
            case CABLE -> Component.translatable("msg.electricity.meter.cable", v, a, (int) n.cable.maxAmps, Math.round(n.temp))
                    .withStyle(n.amps > n.cable.maxAmps ? ChatFormatting.RED : n.volts < 1 ? ChatFormatting.GRAY : ChatFormatting.GREEN);
            case BATTERY -> BatteryBlock.status(n);
            case DYNAMO, SOLAR -> Component.translatable("msg.electricity.meter.source", v, Math.round(n.output), Math.round(n.watts)).withStyle(ChatFormatting.AQUA);
            case POSTE, TGBT -> Component.translatable("msg.electricity.meter.equip", v, Math.round(n.out), String.format("%.2f", n.energy / 1000)).withStyle(ChatFormatting.AQUA);
            case PANEL -> Component.translatable("msg.electricity.meter.panel", v, String.format("%.2f", n.energy / 1000)).withStyle(ChatFormatting.AQUA);
            case PYLON -> Component.translatable("msg.electricity.meter.pylon", v, n.lines.size()).withStyle(n.volts < 1 ? ChatFormatting.GRAY : ChatFormatting.GREEN);
            case SWITCH -> Component.translatable("msg.electricity.meter.switch").withStyle(ChatFormatting.AQUA);
            default -> n.net == null || n.net.panels.isEmpty() ? Component.translatable("msg.electricity.no_panel").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("msg.electricity.meter.load", v, a, Math.round(n.volts * n.amps), n.circuit + 1).withStyle(n.live ? ChatFormatting.GREEN : ChatFormatting.RED);
        };
    }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) { tip.add(Component.translatable("tooltip.electricity.multimeter").withStyle(ChatFormatting.GRAY)); }
}
