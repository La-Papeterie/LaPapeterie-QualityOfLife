package fr.lapapeterie.mobilier;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Module Mobilier : meubles, luminaires, peinture des murs. */
public final class Mobilier implements ModInitializer {
    public static final String ID = "lapapeterie_mobilier";
    public static final Logger LOG = LoggerFactory.getLogger("Mobilier");
    public static final Map<String, MeubleBlock> BLOCS = new LinkedHashMap<>();
    public static final Item POT_VIDE = new Item(new Item.Properties()), POT = new Outils.Pot(), ROULEAU = new Outils.Rouleau();
    public static PartieBlock PARTIE;
    public static BlockEntityType<MeubleEntity> MEUBLE_ENTITE;
    public static BlockEntityType<PartieBlock.Entite> PARTIE_ENTITE;
    /** Le mod de meubles électriques est là : ses câbles, et les prises d'Electricity, alimentent nos appareils. */
    public static final boolean CABLES = FabricLoader.getInstance().isModLoaded("refurbished_furniture"), DIEGESIS = FabricLoader.getInstance().isModLoaded("diegesis");

    public static ResourceLocation id(String s) {
        return new ResourceLocation(ID, s);
    }

    @Override
    public void onInitialize() {
        for (Def d : Def.TOUS) {
            MeubleBlock b = Registry.register(BuiltInRegistries.BLOCK, id(d.id), new MeubleBlock(d));
            BLOCS.put(d.id, b);
            Registry.register(BuiltInRegistries.ITEM, id(d.id), new BlockItem(b, new Item.Properties()));
        }
        PARTIE = Registry.register(BuiltInRegistries.BLOCK, id("partie"), new PartieBlock());
        MEUBLE_ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("meuble"),
                FabricBlockEntityTypeBuilder.create(MeubleEntity::cree, BLOCS.values().toArray(Block[]::new)).build());
        PARTIE_ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("partie"), FabricBlockEntityTypeBuilder.create(PartieBlock.Entite::new, PARTIE).build());
        Registry.register(BuiltInRegistries.ITEM, id("pot_vide"), POT_VIDE);
        Registry.register(BuiltInRegistries.ITEM, id("pot_peinture"), POT);
        Registry.register(BuiltInRegistries.ITEM, id("rouleau"), ROULEAU);
        Registry.register(BuiltInRegistries.ITEM, id("catalogue"), Outils.CATALOGUE);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("mobilier"), FabricItemGroup.builder().title(Component.translatable("itemGroup." + ID))
                .icon(() -> new ItemStack(BLOCS.get("fauteuil_oreilles"))).displayItems((p, o) -> onglet(o)).build());
        net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.registerForBlockEntity((e, side) -> e.def().eau ? e.eau : null, MEUBLE_ENTITE);
        // Nos lits ne sont pas des BedBlock : on le dit au jeu, et la tête est du côté du dossier.
        EntitySleepEvents.ALLOW_BED.register((e, pos, state, ok) -> state.getBlock() instanceof MeubleBlock m && m.def.dort ? InteractionResult.SUCCESS : InteractionResult.PASS);
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((e, pos, dir) -> {
            var s = e.level().getBlockState(pos);
            return s.getBlock() instanceof MeubleBlock ? s.getValue(MeubleBlock.FACING).getOpposite() : dir;
        });
        // Le jeu fixe le point de réapparition avant de refuser un sommeil (monstres, jour) : pour nos lits, on ne le fixe qu'en s'endormant.
        EntitySleepEvents.ALLOW_SETTING_SPAWN.register((p, pos) -> !(p.level().getBlockState(pos).getBlock() instanceof MeubleBlock));
        Peinture.init();
        Reseau.init();
        if (DIEGESIS) fr.lapapeterie.mobilier.compat.Station.init();
    }

    private static void onglet(CreativeModeTab.Output o) {
        o.accept(Outils.CATALOGUE);
        o.accept(BLOCS.get("etabli_meubles"));
        o.accept(POT_VIDE);
        o.accept(Outils.pot(0x7F9A8B));
        o.accept(Outils.pot(0xC9704B));
        o.accept(ROULEAU);
        BLOCS.forEach((k, b) -> {
            if (!k.equals("etabli_meubles")) o.accept(b);
        });
    }
}
