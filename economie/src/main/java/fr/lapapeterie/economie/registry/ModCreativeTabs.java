package fr.lapapeterie.economie.registry;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.money.Denomination;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

public final class ModCreativeTabs {
    private static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            new ResourceLocation(LaPapeterieEconomie.MODID, "principal"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.lapapeterie_economie"))
                    .icon(() -> new ItemStack(ModItems.money(Denomination.BILLET_50_EUROS)))
                    .displayItems((parameters, output) -> ModItems.ENTRIES.forEach(output::accept))
                    .build());

    public static final Supplier<CreativeModeTab> PRINCIPAL = () -> TAB;

    private ModCreativeTabs() {}
}
