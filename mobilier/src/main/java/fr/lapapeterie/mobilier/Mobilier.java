package fr.lapapeterie.mobilier;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
    public static final java.util.List<FleurBlock> FLEURS = new java.util.ArrayList<>();
    public static final net.minecraft.core.particles.SimpleParticleType GOUTTE = net.fabricmc.fabric.api.particle.v1.FabricParticleTypes.simple();
    public static PartieBlock PARTIE;
    public static BlockEntityType<MeubleEntity> MEUBLE_ENTITE;
    public static BlockEntityType<PartieBlock.Entite> PARTIE_ENTITE;
    /** Entité des luminaires, fournie par le module Electricity. */
    public static BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity> LAMPE_ENTITE;
    /** Avec Flowcraft, l'eau arrive et repart par ses tuyaux. */
    public static final boolean FLOWCRAFT = FabricLoader.getInstance().isModLoaded("flowcraft"), DIEGESIS = FabricLoader.getInstance().isModLoaded("diegesis");

    public static ResourceLocation id(String s) {
        return new ResourceLocation(ID, s);
    }

    /** Un luminaire sauvegardé avant qu'il ait une ampoule porte encore le nom « meuble » : il devient ici une vraie lampe (le jeu ne regarde pas le type exact). */
    @SuppressWarnings("unchecked")
    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T meuble(net.minecraft.core.BlockPos p, net.minecraft.world.level.block.state.BlockState s) {
        return (T) ((MeubleBlock) s.getBlock()).newBlockEntity(p, s);
    }

    private static MeubleBlock bloc(Def d) {
        if (d.lampe != null) return new com.electricity.compat.MeubleLampe(d);
        return FLOWCRAFT && d.plomberie() ? fr.lapapeterie.mobilier.compat.EauBlock.cree(d) : new MeubleBlock(d);
    }

    @Override
    public void onInitialize() {
        for (Def d : Def.TOUS) {
            MeubleBlock b = Registry.register(BuiltInRegistries.BLOCK, id(d.id), bloc(d));
            BLOCS.put(d.id, b);
            Registry.register(BuiltInRegistries.ITEM, id(d.id), "arrose".equals(d.geste) ? new Arrosoir(b) : new BlockItem(b, new Item.Properties()));
        }
        for (String f : FleurBlock.TOUTES) {
            FleurBlock b = Registry.register(BuiltInRegistries.BLOCK, id(f), new FleurBlock(f.equals("tournesol")));
            FLEURS.add(b);
            Registry.register(BuiltInRegistries.ITEM, id(f), new BlockItem(b, new Item.Properties()));
        }
        PARTIE = Registry.register(BuiltInRegistries.BLOCK, id("partie"), FLOWCRAFT ? fr.lapapeterie.mobilier.compat.EauBlock.partie() : new PartieBlock());
        MEUBLE_ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("meuble"),
                FabricBlockEntityTypeBuilder.<MeubleEntity>create(Mobilier::meuble, BLOCS.values().stream().filter(b -> b.def.lampe == null).toArray(Block[]::new)).build());
        LAMPE_ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("lampe"),
                FabricBlockEntityTypeBuilder.create((p, s) -> ((MeubleBlock) s.getBlock()).newBlockEntity(p, s), BLOCS.values().stream().filter(b -> b.def.lampe != null).toArray(Block[]::new)).build());
        PARTIE_ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("partie"), FabricBlockEntityTypeBuilder.create(PartieBlock.Entite::new, PARTIE).build());
        Registry.register(BuiltInRegistries.ITEM, id("pot_vide"), POT_VIDE);
        Registry.register(BuiltInRegistries.ITEM, id("pot_peinture"), POT);
        Registry.register(BuiltInRegistries.ITEM, id("rouleau"), ROULEAU);
        Registry.register(BuiltInRegistries.ITEM, id("catalogue"), Outils.CATALOGUE);
        fr.lapapeterie.qualityoflife.Onglet.ajoute(Mobilier::onglet);
        // Par bloc et non par type d'entité : un luminaire n'a pas la même entité qu'un meuble.
        if (!FLOWCRAFT) net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.registerForBlocks((l, p, st, e, side) -> e instanceof MeubleEntity m ? m.eau : null,
                BLOCS.values().stream().filter(b -> b.def.eau).toArray(Block[]::new));
        // Nos lits ne sont pas des BedBlock : on le dit au jeu, et la tête est du côté du dossier.
        EntitySleepEvents.ALLOW_BED.register((e, pos, state, ok) -> state.getBlock() instanceof MeubleBlock m && m.def.dort ? InteractionResult.SUCCESS : InteractionResult.PASS);
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((e, pos, dir) -> {
            var s = e.level().getBlockState(pos);
            return s.getBlock() instanceof MeubleBlock ? s.getValue(MeubleBlock.FACING).getOpposite() : dir;
        });
        // Le jeu fixe le point de réapparition avant de refuser un sommeil (monstres, jour) : pour nos lits, on ne le fixe qu'en s'endormant.
        EntitySleepEvents.ALLOW_SETTING_SPAWN.register((p, pos) -> !(p.level().getBlockState(pos).getBlock() instanceof MeubleBlock));
        Peinture.init();
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("goutte"), GOUTTE);
        Arrosoir.init();
        Accueil.init();
        Reseau.init();
        for (var s : net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.getStateDefinition().getPossibleStates()) { // établi à jour entre les pieds : les blocs voisins doivent se dessiner
            s.canOcclude = false;
            s.initCache();
        }
        if (DIEGESIS) fr.lapapeterie.mobilier.compat.Station.init();
    }

    private static void onglet(CreativeModeTab.Output o) {
        o.accept(Accueil.BLOC);
        o.accept(Outils.CATALOGUE);
        o.accept(BLOCS.get("etabli_meubles"));
        o.accept(POT_VIDE);
        o.accept(Outils.pot(0x7F9A8B));
        o.accept(Outils.pot(0xC9704B));
        o.accept(ROULEAU);
        FLEURS.forEach(o::accept);
        BLOCS.forEach((k, b) -> {
            if (!k.equals("etabli_meubles") && !k.equals("grand_etabli")) o.accept(b);
        });
    }
}
