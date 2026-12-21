package fr.lapapeterie.economie.registry;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.shop.FridgeBlockEntity;
import fr.lapapeterie.economie.shop.ShelfBlockEntity;
import fr.lapapeterie.economie.shop.ShopBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

/** Entités de bloc (Fabric) : mêmes identifiants que la version Forge. */
public final class ModBlockEntities {
    static {
        ModItems.CLE_GERANT.get(); // blocs et objets enregistrés avant les entités de bloc
    }

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<ShopBlockEntity>> SHOP = register("magasin",
            BlockEntityType.Builder.of(ShopBlockEntity::new, ModBlocks.CAISSE.get(), ModBlocks.CAISSE_TPE.get(), ModBlocks.CAISSE_AUTO.get(),
                    ModBlocks.TPE.get(), ModBlocks.MONNAYEUR.get(), ModBlocks.PORTIQUE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<ShelfBlockEntity>> SHELF = register("etagere",
            BlockEntityType.Builder.of(ShelfBlockEntity::new, ModBlocks.ETAGERE.get(), ModBlocks.GONDOLE.get(),
                    ModBlocks.RAYONNAGE_MURAL.get(), ModBlocks.PORTANT.get(), ModBlocks.ETAL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<FridgeBlockEntity>> FRIDGE = register("frigo",
            BlockEntityType.Builder.of(FridgeBlockEntity::new, ModBlocks.FRIGO.get()).build(null));

    private static <T extends BlockEntityType<?>> Supplier<T> register(String id, T type) {
        T registered = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(LaPapeterieEconomie.MODID, id), type);
        return () -> registered;
    }

    private ModBlockEntities() {}
}
