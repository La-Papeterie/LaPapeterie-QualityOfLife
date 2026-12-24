package fr.lapapeterie.vehicules.registry;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.block.PedagoRadarBlockEntity;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.block.RadarBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

/** Block entities (Fabric) : mêmes identifiants que la version Forge. */
public final class ModBlockEntities {
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<PompeBlockEntity>> POMPE = register("pompe_a_essence",
            BlockEntityType.Builder.of(PompeBlockEntity::new, ModBlocks.POMPE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<PriceBoardBlockEntity>> TOTEM = register("totem_prix",
            BlockEntityType.Builder.of(PriceBoardBlockEntity::new, ModBlocks.TOTEM.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<RadarBlockEntity>> RADAR = register("radar_fixe",
            BlockEntityType.Builder.of(RadarBlockEntity::new, 
                    ModBlocks.RADAR.get(), ModBlocks.RADAR_TOURELLE.get(), ModBlocks.RADAR_DOUBLE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<PedagoRadarBlockEntity>> PEDAGO = register("radar_pedagogique",
            BlockEntityType.Builder.of(PedagoRadarBlockEntity::new, ModBlocks.RADAR_PEDAGO.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<fr.lapapeterie.vehicules.chantier.TasBlockEntity>> TAS = register("tas_vrac",
            BlockEntityType.Builder.of(fr.lapapeterie.vehicules.chantier.TasBlockEntity::new, ModBlocks.TAS.get()).build(null));

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> Supplier<BlockEntityType<T>> register(String id, BlockEntityType<T> type) {
        BlockEntityType<T> registered = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(LaPapeterieVehicules.MODID, id), type);
        return () -> registered;
    }

    private ModBlockEntities() {}
}
