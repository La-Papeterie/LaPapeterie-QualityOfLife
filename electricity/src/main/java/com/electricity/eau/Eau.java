package com.electricity.eau;

import com.electricity.ElectricityMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Compteur d'eau : il n'existe qu'avec Liquids+, dont il prolonge les tuyaux. */
public final class Eau {
    public static final boolean LIQUIDS = FabricLoader.getInstance().isModLoaded("flowcraft");
    public static Block COMPTEUR;
    public static BlockEntityType<CompteurEauEntity> ENTITE;

    private Eau() {}

    public static void init() {
        COMPTEUR = Registry.register(BuiltInRegistries.BLOCK, ElectricityMod.id("water_meter"), new CompteurEauBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5F, 4).sound(SoundType.COPPER).noOcclusion()));
        Item i = Registry.register(BuiltInRegistries.ITEM, ElectricityMod.id("water_meter"), new BlockItem(COMPTEUR, new Item.Properties()));
        ElectricityMod.ITEMS.put("water_meter", i);
        ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ElectricityMod.id("water_meter"), FabricBlockEntityTypeBuilder.create(CompteurEauEntity::new, COMPTEUR).build());
    }
}
