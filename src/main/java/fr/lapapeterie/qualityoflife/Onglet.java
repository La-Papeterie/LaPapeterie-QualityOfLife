package fr.lapapeterie.qualityoflife;

import fr.lapapeterie.mobilier.Def;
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

/** Le seul onglet créatif du mod. Chaque module y verse ses objets ; ils sont rangés ici par catégorie, et les meubles par pièce de la maison. */
public final class Onglet implements ModInitializer {
    /** {@code meuble} : pièce de la maison, montrée sous « Meubles ». */
    public enum Page {
        TOUT("Tout", "multimedia:iphone_noir", false),
        MULTIMEDIA("Multimédia", "multimedia:pc_laptop", false),
        MEUBLES("Meubles", "lapapeterie_mobilier:fauteuil_oreilles", false),
        ELECTRICITE("Électricité", "electricity:electric_panel", false),
        EAU("Eau et liquides", "flowcraft:water_tap", false),
        CINEMA("Cinéma", "multimedia:popcorn_large", false),
        CLUB("Boîte de nuit et bar", "multimedia:disco_ball", false),
        VETEMENTS("Vêtements", "persomanager:tshirt_bleu", false),
        ECONOMIE("Argent et magasins", "lapapeterie_economie:billet_50_euros", false),
        VEHICULES("Véhicules", "mts:lapapeterie_engins.clio5_rouge", false),
        SPORT("Sport et école", "multimedia:halteres", false),
        // même ordre que les catégories du catalogue des meubles
        CUISINE("Cuisine", "lapapeterie_mobilier:fridge", true), BAIN("Salle de bain", "lapapeterie_mobilier:baignoire", true), CHAMBRE("Chambre", "lapapeterie_mobilier:lit_double", true),
        SALON("Salon", "lapapeterie_mobilier:table_basse", true), BUREAU("Bureau", "lapapeterie_mobilier:bureau", true), GARAGE("Garage", "lapapeterie_mobilier:caisse_outils", true),
        ENTREE("Entrée", "lapapeterie_mobilier:porte_manteau", true), JARDIN("Jardin", "lapapeterie_mobilier:parasol", true), ENFANTS("Enfants", "lapapeterie_mobilier:ours", true),
        LUMINAIRES("Luminaires", "lapapeterie_mobilier:lampe_table", true), DECORATION("Décoration", "lapapeterie_mobilier:horloge", true), PEINTURE("Peinture et établis", "lapapeterie_mobilier:rouleau", true);

        public final String nom;
        public final boolean meuble;
        private final String image;

        Page(String nom, String image, boolean meuble) {
            this.nom = nom;
            this.image = image;
            this.meuble = meuble;
        }

        public ItemStack image() {
            return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(image)));
        }

        /** Cette page montre-t-elle un objet rangé dans {@code p} ? */
        public boolean montre(Page p) {
            return this == TOUT || this == p || this == MEUBLES && p.meuble;
        }
    }

    private static final List<String> CONNECTE = List.of("sim_card", "box_internet", "imprimante", "enceinte_bluetooth", "airpods", "screen", "remote", "camera", "monitor", "computer", "headset", "microphone", "mic_stand",
            "cadre_photo", "album_photo", "zone_meteo", "outil_voirie", "outil_adresse"),
            FILM = List.of("popcorn_machine", "popcorn_small", "popcorn_large", "snack_machine", "nachos", "hotdog", "candy_bag", "ice_cream_cup", "imax_screen", "atmos_speaker", "atmos_sub", "acoustic_panel", "exit_sign", "rope_post",
            "ticket_machine", "ticket_scanner", "entry_ticket", "subscription_card"),
            SPORTIF = List.of("tapis_de_course", "sac_de_frappe", "barre_de_traction", "banc_de_musculation", "halteres", "panneau_led_hexagonal", "spot_led", "pupitre"),
            SANITAIRE = List.of("toilettes", "toilet", "urinal", "sink");

    private static final List<Consumer<CreativeModeTab.Output>> SOURCES = new ArrayList<>();
    public static CreativeModeTab ONGLET;

    /** À appeler au chargement d'un module : ce qu'il met dans l'onglet. */
    public static void ajoute(Consumer<CreativeModeTab.Output> source) {
        SOURCES.add(source);
    }

    /** Deuxième page d'un objet utile à deux endroits : ampoules, interrupteurs et prises avec les luminaires, éviers et robinet dans la cuisine, bonde de sol dans la salle de bain. */
    private static Page aussi(ItemStack s) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        String n = id.getPath();
        return switch (id.getNamespace()) {
            case "electricity" -> s.getItem() instanceof com.electricity.item.BulbItem || n.startsWith("switch_") || n.equals("outlet") ? Page.LUMINAIRES : null;
            case "flowcraft" -> n.startsWith("sink_") || n.equals("faucet") ? Page.CUISINE : n.equals("floor_drain") ? Page.BAIN : null;
            default -> null;
        };
    }

    public static boolean montre(Page p, ItemStack s) {
        return p.montre(page(s)) || p == aussi(s);
    }

    public static Page page(ItemStack s) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        String n = id.getPath();
        switch (id.getNamespace()) {
            case "persomanager" -> { return Page.VETEMENTS; }
            case "lapapeterie_economie" -> { return Page.ECONOMIE; }
            case "lapapeterie_vehicules", "mts" -> { return Page.VEHICULES; }
            case "lapapeterie_mobilier" -> {
                Def d = Def.de(n);
                if (s.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock() instanceof fr.lapapeterie.mobilier.FleurBlock) return Page.JARDIN;
                return d == null || n.equals("etabli_meubles") ? Page.PEINTURE : Page.values()[Page.CUISINE.ordinal() + d.cat];
            }
            case "electricity" -> { return s.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock() instanceof com.electricity.block.LampBlock ? Page.LUMINAIRES : n.equals("electric_furnace") ? Page.CUISINE : Page.ELECTRICITE; }
            case "flowcraft" -> { return n.startsWith("shower_") || n.startsWith("bathtub") || n.startsWith("sink_") || n.equals("faucet") ? Page.BAIN : Page.EAU; }
            default -> {}
        }
        if (CONNECTE.contains(n) || n.startsWith("iphone_") || n.startsWith("pc_") || n.equals("tv") || n.startsWith("tv_")) return Page.MULTIMEDIA;
        if (FILM.contains(n) || n.startsWith("cinema_")) return Page.CINEMA;
        if (SPORTIF.contains(n) || n.startsWith("livre_")) return Page.SPORT;
        return SANITAIRE.contains(n) ? Page.BAIN : Page.CLUB;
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
                .icon(Page.TOUT::image).displayItems((p, o) -> {
                    var vus = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndTagSet(); // Minecraft refuse les doublons
                    for (var s : SOURCES) s.accept((stack, vue) -> vus.add(stack));
                    List<ItemStack> tous = new ArrayList<>(vus);
                    // les deux mille objets des packs de véhicules en dernier : « Tout » reste lisible
                    tous.sort(java.util.Comparator.<ItemStack, Boolean>comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("mts")).thenComparing(Onglet::page));
                    tous.forEach(o::accept);
                }).build());
    }
}
