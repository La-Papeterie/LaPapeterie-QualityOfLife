package com.electricity;

import com.electricity.block.*;
import com.electricity.bord.*;
import com.electricity.compat.Furniture;
import com.electricity.create.DynamoBlock;
import com.electricity.create.DynamoBlockEntity;
import com.electricity.grid.CableType;
import com.electricity.grid.Grid;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import com.electricity.item.Bulb;
import com.electricity.item.BulbItem;
import com.electricity.item.MultimeterItem;
import com.electricity.item.ToolCaseItem;
import com.electricity.net.Net;
import com.simibubi.create.api.stress.BlockStressValues;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ElectricityMod implements ModInitializer {
    public static final String ID = "electricity";
    public static final Logger LOGGER = LoggerFactory.getLogger("Electricity");
    /** Tous les objets, dans l'ordre de l'onglet créatif. */
    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    public static final Map<CableType, CableBlock> CABLES = new EnumMap<>(CableType.class);
    public static final Map<LampStyle, LampBlock> LAMPS = new EnumMap<>(LampStyle.class);
    public static final Map<Bulb, BulbItem> BULBS = new EnumMap<>(Bulb.class);

    public static final Block DYNAMO = block("dynamo", new DynamoBlock(metal().forceSolidOn()));
    public static final Block SOLAR_PANEL = block("solar_panel", new SolarPanelBlock(metal()));
    public static final Block BATTERY = block("battery", new BatteryBlock(metal()));
    static {
        for (CableType c : CableType.values()) CABLES.put(c, block(c.id, new CableBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.4F, 2).sound(SoundType.WOOL).noOcclusion().dynamicShape()
                .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> CableBlock.solid(s)).isSuffocating((s, l, p) -> CableBlock.solid(s)).isViewBlocking((s, l, p) -> CableBlock.solid(s)), c)));
    }
    public static final Block PANEL = block("electric_panel", new PanelBlock(metal()));
    public static final Block TGBT = block("main_switchboard", new PanelBlock(metal(), Node.Kind.TGBT));
    public static final Block POSTE = block("substation", new PanelBlock(metal(), Node.Kind.POSTE));
    public static final Block OUTLET = block("outlet", new OutletBlock(plastic()));
    public static final Block SWITCH = block("switch_single", new SwitchBlock(plastic(), false));
    public static final Block SWITCH_DOUBLE = block("switch_double", new SwitchBlock(plastic(), true));
    public static final Block OUTLET_SMART = block("outlet_smart", new OutletBlock.Smart(plastic()));
    public static final Block SHUTTER_SWITCH = block("shutter_switch", new ShutterSwitchBlock(plastic(), false));
    public static final Block SHUTTER_SWITCH_SMART = block("shutter_switch_smart", new ShutterSwitchBlock(plastic(), true));
    public static final Block SHUTTER = block("roller_shutter", new ShutterBlock(shutter()));
    public static final Block SHUTTER_PART = Registry.register(BuiltInRegistries.BLOCK, id("roller_shutter_part"), new ShutterBlock.Part(shutter().noLootTable()));
    static {
        for (LampStyle s : LampStyle.values()) LAMPS.put(s, block(s.id, lamp(Properties.of().mapColor(MapColor.METAL).strength(0.5F).sound(SoundType.LANTERN).noOcclusion().lightLevel(b -> b.getValue(LampBlock.LEVEL)), s)));
        for (Bulb b : Bulb.values()) if (b != Bulb.NONE) BULBS.put(b, item(b.id, new BulbItem(new Item.Properties(), b)));
    }
    public static final Block FURNACE = block("electric_furnace", new ElectricFurnaceBlock(metal().lightLevel(b -> b.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) ? 7 : 0)));
    public static final Map<PylonStyle, PylonBlock> PYLONS = new EnumMap<>(PylonStyle.class);
    static {
        for (PylonStyle s : PylonStyle.values()) PYLONS.put(s, block(s.id, new PylonBlock((s == PylonStyle.WOOD ? Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD).noOcclusion() : metal()).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), s)));
    }
    public static final Block PYLON_PART = Registry.register(BuiltInRegistries.BLOCK, id("pylon_part"), new PylonPartBlock(Properties.of().strength(2.5F, 6).sound(SoundType.METAL).noOcclusion().noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    // Bateaux (paquet bord)
    public static final Block BATTERIE = block("marine_battery", new BatterieBlock(metal()));
    public static final Block HORS_BORD = block("outboard_motor", new HorsBordBlock(metal()));
    public static final Block ARBRE = block("shaft_motor", new ArbreBlock(metal().forceSolidOn()));
    public static final Block ETABLI = block("motor_bench", new EtabliBlock(metal()));
    public static final Map<Element, CommandeBlock> COMMANDES = new EnumMap<>(Element.class);
    static {
        for (Element e : Element.values()) COMMANDES.put(e, block(e.id, new CommandeBlock(e == Element.PUPITRE ? Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD).noOcclusion() : metal(), e)));
    }
    public static final Block FEU = block("nav_light", new FeuBlock(plastic().lightLevel(b -> b.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) ? 9 : 0)));
    public static final Block FLOTTEUR = block("ship_floater", FlottaisonBlock.flotteur(metal()));
    public static final Block POMPE = block("ballast_pump", FlottaisonBlock.pompe(metal()));
    public static final Block BORNE = block("dock_charger", new BorneBlock(metal()));
    public static final Item LINE = item("overhead_line", new com.electricity.item.LineItem(new Item.Properties()));
    public static final Item MULTIMETER = item("multimeter", new MultimeterItem(new Item.Properties().stacksTo(1)));
    public static final Item TOOL_CASE = item("tool_case", new ToolCaseItem(new Item.Properties().stacksTo(1)));

    public static final BlockEntityType<CableBlockEntity> CABLE_ENTITY = entity("cable", CableBlockEntity::new, CABLES.values().toArray(Block[]::new));
    public static final BlockEntityType<LampBlockEntity> LAMP_ENTITY = entity("lamp", LampBlockEntity::new, LAMPS.values().toArray(Block[]::new));
    public static final BlockEntityType<SwitchBlockEntity> SWITCH_ENTITY = entity("switch", SwitchBlockEntity::new, SWITCH, SWITCH_DOUBLE);
    public static final BlockEntityType<OutletBlockEntity> OUTLET_ENTITY = entity("outlet", OutletBlockEntity::new, OUTLET, OUTLET_SMART);
    public static final BlockEntityType<ShutterBlockEntity> SHUTTER_ENTITY = entity("roller_shutter", ShutterBlockEntity::new, SHUTTER);
    public static final BlockEntityType<ShutterSwitchBlockEntity> SHUTTER_SWITCH_ENTITY = entity("shutter_switch", ShutterSwitchBlockEntity::new, SHUTTER_SWITCH, SHUTTER_SWITCH_SMART);
    public static final BlockEntityType<PanelBlockEntity> PANEL_ENTITY = entity("panel", PanelBlockEntity::new, PANEL, TGBT, POSTE);
    public static final BlockEntityType<ElectricFurnaceBlockEntity> FURNACE_ENTITY = entity("furnace", ElectricFurnaceBlockEntity::new, FURNACE);
    public static final BlockEntityType<DynamoBlockEntity> DYNAMO_ENTITY = entity("dynamo", DynamoBlockEntity::new, DYNAMO);
    public static final BlockEntityType<PylonBlockEntity> PYLON_ENTITY = entity("pylon", PylonBlockEntity::new, PYLONS.values().toArray(Block[]::new));
    public static final BlockEntityType<PylonPartBlock.Entity> PYLON_PART_ENTITY = entity("pylon_part", PylonPartBlock.Entity::new, PYLON_PART);
    public static final BlockEntityType<BatterieEntity> BATTERIE_ENTITY = entity("marine_battery", BatterieEntity::new, BATTERIE);
    public static final BlockEntityType<HorsBordEntity> HORS_BORD_ENTITY = entity("outboard_motor", HorsBordEntity::new, HORS_BORD);
    public static final BlockEntityType<ArbreEntity> ARBRE_ENTITY = entity("shaft_motor", ArbreEntity::new, ARBRE);
    public static final BlockEntityType<EtabliEntity> ETABLI_ENTITY = entity("motor_bench", EtabliEntity::new, ETABLI);
    public static final BlockEntityType<CommandeEntity> COMMANDE_ENTITY = entity("boat_control", CommandeEntity::new, COMMANDES.values().toArray(Block[]::new));
    public static final BlockEntityType<FeuEntity> FEU_ENTITY = entity("nav_light", FeuEntity::new, FEU);
    public static final BlockEntityType<FlotteurEntity> FLOTTEUR_ENTITY = entity("ship_floater", FlotteurEntity::new, FLOTTEUR);
    public static final BlockEntityType<PompeEntity> POMPE_ENTITY = entity("ballast_pump", PompeEntity::new, POMPE);
    public static final BlockEntityType<BorneEntity> BORNE_ENTITY = entity("dock_charger", BorneEntity::new, BORNE);
    public static final MenuType<FurnaceMenu> FURNACE_MENU = Registry.register(BuiltInRegistries.MENU, id("furnace"), new MenuType<>(FurnaceMenu::new, FeatureFlags.VANILLA_SET));

    public static final SoundEvent CLICK = sound("click"), BREAKER = sound("breaker"), CORNE = sound("horn"), CONTACT_ON = sound("power_on"), CONTACT_OFF = sound("power_off"), MOTEUR = sound("motor"), VOLET = sound("shutter");

    /** Écume du sillage. */
    public static final net.minecraft.core.particles.SimpleParticleType ECUME = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("wake"), net.fabricmc.fabric.api.particle.v1.FabricParticleTypes.simple(true));

    public static ResourceLocation id(String path) { return new ResourceLocation(ID, path); }

    private static LampBlock lamp(Properties p, LampStyle s) { return s.strip() ? new StripBlock(p, s) : new LampBlock(p, s); }

    private static Properties metal() { return Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6).sound(SoundType.METAL).noOcclusion(); }

    private static Properties shutter() {
        return metal().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false);
    }

    private static Properties plastic() { return Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.STONE).noOcclusion(); }

    private static <T extends Block> T block(String name, T b) {
        Registry.register(BuiltInRegistries.BLOCK, id(name), b);
        item(name, new BlockItem(b, new Item.Properties()));
        return b;
    }

    private static <T extends Item> T item(String name, T i) {
        ITEMS.put(name, i);
        return Registry.register(BuiltInRegistries.ITEM, id(name), i);
    }

    private static <T extends BlockEntity> BlockEntityType<T> entity(String name, FabricBlockEntityTypeBuilder.Factory<T> f, Block... blocks) {
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id(name), FabricBlockEntityTypeBuilder.create(f, blocks).build());
    }

    private static SoundEvent sound(String name) { return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name))); }

    /** Le joueur tient-il un outil qui montre le réseau ? */
    public static boolean seesGrid(net.minecraft.world.entity.player.Player p) {
        return p.getMainHandItem().is(TOOL_CASE) || p.getMainHandItem().is(MULTIMETER) || p.getOffhandItem().is(TOOL_CASE) || p.getOffhandItem().is(MULTIMETER);
    }

    @Override
    public void onInitialize() {
        if (com.electricity.eau.Eau.LIQUIDS) com.electricity.eau.Eau.init();
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> ITEMS.values().forEach(out::accept));
        BlockStressValues.IMPACTS.register(DYNAMO, () -> DynamoBlockEntity.STRESS);
        Net.init();
        Flotte.init();
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            Grid.of(level).tick();
            LampBlockEntity.tick(level);
            if (level.getGameTime() % 20 == 0) com.electricity.maison.Maison.de(level).tick(level);
            if (level.getGameTime() % 10 == 0) for (ServerPlayer p : level.players()) if (seesGrid(p)) Net.view(p);
        });
        // Un bloc arrivé sans être posé (copie de monde, structure) rejoint le réseau à son chargement.
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> {
            BlockPos pos = be.getBlockPos();
            if (Furniture.appliance(be)) {
                // Le câble ou la prise ont pu changer pendant que ce chunk était déchargé.
                Grid.of(level).later(() -> {
                    if (be.isRemoved() || !level.isLoaded(pos)) return;
                    Node n = Grid.of(level).get(pos);
                    Furniture.cable(be, n != null && n.live ? n.volts : 0);
                    BlockPos o = BlockPos.of(Furniture.outletOf(be));
                    if (Furniture.outletOf(be) != 0 && level.isLoaded(o) && !(level.getBlockEntity(o) instanceof OutletBlockEntity out && out.lamps.contains(pos.asLong()))) Furniture.unplug(be);
                });
                return;
            }
            if (!(be.getBlockState().getBlock() instanceof GridBlock g)) return;
            Grid.of(level).later(() -> {
                if (be.isRemoved() || !level.isLoaded(pos)) return;
                Node n = Grid.of(level).put(pos, g.kind(), g.faces(be.getBlockState()), g.arrival(be.getBlockState()), g.cable());
                if (g instanceof CableBlock) CableBlock.refresh(level, pos);
                // L'alimentation a pu changer pendant que ce chunk était déchargé.
                if (be instanceof LampBlockEntity lamp) lamp.loaded(n);
                else if (be instanceof PylonBlockEntity y) y.show(n);
                else if (be instanceof PowerUser u) u.onPower(n);
            });
        });
        // Un appareil ouvrirait son menu ou sa télécommande avant que la mallette n'agisse.
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.addPhaseOrdering(id("outils"), net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(id("outils"), com.electricity.block.Encastre::use);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(id("outils"), (p, level, hand, hit) -> {
            ItemStack s = p.getItemInHand(hand);
            if (p.isSpectator() || !(s.is(TOOL_CASE) || s.is(MULTIMETER)) || !Furniture.appliance(level.getBlockEntity(Furniture.master(level, hit.getBlockPos())))) return net.minecraft.world.InteractionResult.PASS;
            return s.useOn(new net.minecraft.world.item.context.UseOnContext(p, hand, hit));
        });
        // Après les protections de zone : elles ont le dernier mot.
        var breaks = net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE;
        breaks.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, id("cable"));
        breaks.register(id("cable"), (level, p, pos, s, be) -> com.electricity.block.Encastre.breaks(level, p, pos, s));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> Grid.of(level).later(() -> Grid.of(level).check(chunk)));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> LampBlockEntity.clear());
    }
}
