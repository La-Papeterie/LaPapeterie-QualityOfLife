package fr.lapapeterie.vehicules.registry;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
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
            new ResourceLocation(LaPapeterieVehicules.MODID, "principal"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.lapapeterie_vehicules"))
                    .icon(() -> new ItemStack(ModItems.POMPE.get()))
                    .displayItems((parameters, output) -> ModItems.ALL.forEach(item -> output.accept(item.get())))
                    .build());
    public static final Supplier<CreativeModeTab> PRINCIPAL = () -> TAB;

    private ModCreativeTabs() {}
}
