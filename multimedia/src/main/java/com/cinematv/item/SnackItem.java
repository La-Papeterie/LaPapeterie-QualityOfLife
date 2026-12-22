package com.cinematv.item;

import com.cinematv.cinema.Snack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Snack qui se finit en plusieurs bouchées (la barre de l'objet montre ce qu'il reste) : on grignote pendant le film. */
public class SnackItem extends Item {
    public final Snack snack;

    public SnackItem(Snack s) {
        super(props(s));
        snack = s;
    }

    private static Properties props(Snack s) {
        Properties p = new Properties().food(new FoodProperties.Builder().nutrition(s.food).saturationMod(0.3f).alwaysEat().build());
        return s.bites > 1 ? p.durability(s.bites) : p.stacksTo(16);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (snack.bites == 1) return super.finishUsingItem(stack, level, e);
        ItemStack rest = stack.copy();
        if (e instanceof Player p) p.eat(level, stack.copy()); // nourrit et joue le son, sans toucher au vrai objet
        if (e instanceof Player p && p.getAbilities().instabuild) return rest;
        rest.setDamageValue(rest.getDamageValue() + 1);
        return rest.getDamageValue() >= rest.getMaxDamage() ? ItemStack.EMPTY : rest;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return snack == Snack.SODA ? UseAnim.DRINK : UseAnim.EAT;
    }

    @Override
    public SoundEvent getDrinkingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return snack == Snack.SODA ? SoundEvents.GENERIC_DRINK : SoundEvents.GENERIC_EAT;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        if (snack.bites > 1) tip.add(Component.literal("Reste " + (stack.getMaxDamage() - stack.getDamageValue()) + " / " + snack.bites).withStyle(ChatFormatting.GRAY));
    }
}
