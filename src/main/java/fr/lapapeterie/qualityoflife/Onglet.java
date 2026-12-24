package fr.lapapeterie.qualityoflife;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Le seul onglet créatif du mod : chaque module y verse ses objets. Le joueur les voit rangés par {@link Rayons} ; l'onglet sert de source au magasin, et au créatif de Minecraft en secours. */
public final class Onglet implements ModInitializer {
    private static final List<Consumer<CreativeModeTab.Output>> SOURCES = new ArrayList<>();
    public static CreativeModeTab ONGLET;

    /** À appeler au chargement d'un module : ce qu'il met dans l'onglet. */
    public static void ajoute(Consumer<CreativeModeTab.Output> source) {
        SOURCES.add(source);
    }

    /** Dernier point d'entrée du mod : tous les modules ont donné leurs objets. */
    @Override
    public void onInitialize() {
        // Plomberie de Flowcraft, si elle est là : les meubles et les tuyaux dans cet ordre, puis tout le reste (seaux, sources). Ses propres onglets sont retirés par OngletsFlowcraftMixin.
        ajoute(o -> {
            for (String n : List.of("sink_ceramic", "sink_steel", "sink_black", "bathtub", "bathtub_long", "shower_cabin", "shower_cabin_round", "shower_tray", "shower_glass", "shower_column", "shower_column_brass", "shower_head", "shower_round", "shower_ceiling", "shower_hand",
                    "water_tap", "faucet", "pvc_pipe", "pvc_pipe_small", "waste_pipe", "floor_drain", "junction_box", "water_recycler", "hose", "hose_reel", "pressure_pump", "pipe_wrench"))
                BuiltInRegistries.ITEM.getOptional(new ResourceLocation("flowcraft", n)).ifPresent(o::accept);
            for (var i : BuiltInRegistries.ITEM) if (BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("flowcraft")) o.accept(i);
        });
        ONGLET = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation("lapapeterie_qualityoflife", "principal"), FabricItemGroup.builder().title(Component.literal("Quality of Life"))
                .icon(() -> new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("multimedia", "iphone_noir")))).displayItems((p, o) -> {
                    var vus = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndTagSet(); // Minecraft refuse les doublons
                    for (var s : SOURCES) s.accept((stack, vue) -> vus.add(stack));
                    List<ItemStack> tous = new ArrayList<>(vus);
                    // les deux mille objets des packs de véhicules en dernier
                    tous.sort(java.util.Comparator.comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("mts")));
                    tous.forEach(o::accept);
                }).build());
    }
}
