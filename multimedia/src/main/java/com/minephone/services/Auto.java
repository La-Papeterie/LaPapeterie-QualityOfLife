package com.minephone.services;

import com.minephone.reg.RegistryObject;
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

import static com.minephone.MinePhone.ITEMS;

/** Objets du garagiste : valise de diagnostic et kit d'entretien. */
public final class Auto {
    private Auto() {}

    /** Ouvre le diagnostic ; posé par le client. */
    public static Runnable diagnostic = () -> {};

    private static final class Outil extends Item {
        private final String aide;

        private Outil(Properties p, String aide) {
            super(p);
            this.aide = aide;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (l.isClientSide) diagnostic.run();
            return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.literal(aide).withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Clic droit à côté du véhicule").withStyle(ChatFormatting.BLUE));
        }
    }

    public static final RegistryObject<Item> VALISE = ITEMS.register("valise_diagnostic", () -> new Outil(new Item.Properties().stacksTo(1), "État du véhicule et contrôle technique"));
    public static final RegistryObject<Item> KIT = ITEMS.register("kit_entretien", () -> new Outil(new Item.Properties().stacksTo(16), "Vidange, filtres et bougies : remet l'usure à zéro"));

    public static void init() {
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> {
            out.accept(VALISE.get());
            out.accept(KIT.get());
        });
    }
}
