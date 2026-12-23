package com.electricity.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class BulbItem extends Item {
    public final Bulb bulb;

    public BulbItem(Properties p, Bulb bulb) {
        super(p);
        this.bulb = bulb;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.electricity." + bulb.id).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.electricity.bulb").withStyle(ChatFormatting.DARK_GRAY));
    }
}
