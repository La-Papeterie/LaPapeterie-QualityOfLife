package fr.lapapeterie.economie.registry;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.block.AtmBlock;
import fr.lapapeterie.economie.block.AtmKioskBlock;
import fr.lapapeterie.economie.block.FridgeBlock;
import fr.lapapeterie.economie.block.KioskBlock;
import fr.lapapeterie.economie.block.ShelfBlock;
import fr.lapapeterie.economie.block.ShopBlock;
import fr.lapapeterie.economie.shop.ShelfStyle;
import fr.lapapeterie.economie.shop.ShopKind;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

/** Blocs (Fabric) : mêmes identifiants et propriétés que la version Forge. */
public final class ModBlocks {
    public static final Supplier<Block> DISTRIBUTEUR = register("distributeur", new AtmBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
            .lightLevel(state -> 4)));
    public static final Supplier<Block> BORNE_DAB = register("borne_dab", new AtmKioskBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
            .noOcclusion().lightLevel(state -> 4)));

    public static final Supplier<Block> CAISSE = shop("caisse", ShopKind.CAISSE, 3);
    public static final Supplier<Block> CAISSE_TPE = shop("caisse_tpe", ShopKind.CAISSE_TPE, 3);
    public static final Supplier<Block> CAISSE_AUTO = register("caisse_auto", new KioskBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(2.5F, 1200.0F).sound(SoundType.METAL).noOcclusion().lightLevel(state -> 5)));
    public static final Supplier<Block> TPE = shop("tpe", ShopKind.TPE, 2);
    public static final Supplier<Block> MONNAYEUR = shop("monnayeur", ShopKind.MONNAYEUR, 3);
    public static final Supplier<Block> PORTIQUE = shop("portique_antivol", ShopKind.PORTIQUE, 3);

    public static final Supplier<Block> ETAGERE = shelf("etagere", ShelfStyle.ETAGERE, SoundType.WOOD);
    public static final Supplier<Block> GONDOLE = shelf("gondole", ShelfStyle.GONDOLE, SoundType.METAL);
    public static final Supplier<Block> RAYONNAGE_MURAL = shelf("rayonnage_mural", ShelfStyle.MURALE, SoundType.METAL);
    public static final Supplier<Block> PORTANT = shelf("portant", ShelfStyle.DRESSING, SoundType.METAL);
    public static final Supplier<Block> ETAL = shelf("etal", ShelfStyle.ETAL, SoundType.WOOD);
    public static final Supplier<Block> FRIGO = register("frigo", new FridgeBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.SNOW).strength(2.5F, 600.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6)));

    private static Supplier<Block> shelf(String id, ShelfStyle style, SoundType sound) {
        return register(id, new ShelfBlock(style,
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 600.0F).sound(sound).noOcclusion()));
    }

    private static Supplier<Block> shop(String id, ShopKind kind, int light) {
        return register(id, new ShopBlock(kind, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(2.5F, 1200.0F).sound(SoundType.METAL).noOcclusion()
                .lightLevel(state -> light)));
    }

    private static Supplier<Block> register(String id, Block block) {
        Block registered = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(LaPapeterieEconomie.MODID, id), block);
        return () -> registered;
    }

    private ModBlocks() {}
}
