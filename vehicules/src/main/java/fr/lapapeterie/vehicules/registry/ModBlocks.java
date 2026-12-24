package fr.lapapeterie.vehicules.registry;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.block.PompeBlock;
import fr.lapapeterie.vehicules.block.PrefectureBlock;
import fr.lapapeterie.vehicules.block.PriceBoardBlock;
import fr.lapapeterie.vehicules.block.RadarBlock;
import fr.lapapeterie.vehicules.block.PedagoRadarBlock;
import fr.lapapeterie.vehicules.block.TallRadarBlock;
import fr.lapapeterie.vehicules.block.StructurePartBlock;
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
    public static final Supplier<Block> POMPE = register("pompe_a_essence",
            new PompeBlock(metal(MapColor.COLOR_RED).lightLevel(s -> 6).noOcclusion()));
    public static final Supplier<Block> RADAR = register("radar_fixe",
            new RadarBlock(metal(MapColor.COLOR_GRAY)));
    public static final Supplier<Block> RADAR_TOURELLE = register("radar_tourelle",
            new TallRadarBlock(metal(MapColor.COLOR_GRAY).noOcclusion(),
                    Block.box(4, 0, 4, 12, 16, 12), Block.box(5, 0, 5, 11, 15, 11)));
    public static final Supplier<Block> RADAR_DOUBLE = register("radar_double",
            new TallRadarBlock(metal(MapColor.COLOR_GRAY).noOcclusion(),
                    Block.box(3, 0, 4, 13, 16, 12), Block.box(3, 0, 4, 13, 13, 12)));
    public static final Supplier<Block> RADAR_PEDAGO = register("radar_pedagogique",
            new PedagoRadarBlock(metal(MapColor.COLOR_GRAY).noOcclusion(),
                    Block.box(7, 0, 7, 9, 16, 10), Block.box(0, 0, 6, 16, 14, 10)));
    public static final Supplier<Block> PREFECTURE = register("borne_prefecture",
            new PrefectureBlock(metal(MapColor.SNOW).lightLevel(s -> 4)));
    public static final Supplier<Block> TOTEM = register("totem_prix",
            new PriceBoardBlock(metal(MapColor.COLOR_ORANGE).noOcclusion()));
    /** Partie invisible des structures multi-blocs (pompe, totem). */
    public static final Supplier<Block> PARTIE = register("partie_structure",
            new StructurePartBlock(metal(MapColor.METAL).noOcclusion().noLootTable()));

    /** Tas de terre, sable... versé par les engins de chantier. Sans objet : on ne le pose pas à la main. */
    public static final Supplier<Block> TAS = register("tas_vrac",
            new fr.lapapeterie.vehicules.chantier.TasBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(.6F).sound(SoundType.GRAVEL).noOcclusion().noLootTable()));

    public static final Supplier<Block> BORNE_INCENDIE = register("borne_incendie", fr.lapapeterie.vehicules.pompiers.BorneBlock.cree(metal(MapColor.COLOR_RED).strength(3, 1200).noOcclusion()));

    private static BlockBehaviour.Properties metal(MapColor color) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(5.0F, 1200.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
    }

    private static Supplier<Block> register(String id, Block block) {
        Block registered = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(LaPapeterieVehicules.MODID, id), block);
        return () -> registered;
    }

    private ModBlocks() {}
}
