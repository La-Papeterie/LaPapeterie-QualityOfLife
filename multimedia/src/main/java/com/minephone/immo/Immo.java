package com.minephone.immo;

import com.minephone.reg.RegistryObject;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import static com.minephone.MinePhone.*;

/** Bloc et objet de l'immobilier. */
public final class Immo {
    private Immo() {}

    public static final RegistryObject<Block> PANNEAU = BLOCKS.register("panneau_immobilier",
            () -> new PanneauBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1f).noOcclusion()));
    public static final RegistryObject<Item> PANNEAU_ITEM = ITEMS.register("panneau_immobilier", () -> new BlockItem(PANNEAU.get(), new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<PanneauBlock.Entite>> PANNEAU_BE = BLOCK_ENTITIES.register("panneau_immobilier",
            () -> BlockEntityType.Builder.of(PanneauBlock.Entite::new, PANNEAU.get()).build(null));
    public static final RegistryObject<Item> METRE = ITEMS.register("metre_laser", () -> new MetreItem(new Item.Properties().stacksTo(1)));

    public static void init() {
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> {
            out.accept(PANNEAU_ITEM.get());
            out.accept(METRE.get());
        });
    }
}
