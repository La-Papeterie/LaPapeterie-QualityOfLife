package fr.lapapeterie.vehicules.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Configuration Fabric : {@code config/lapapeterie_vehicules.json}.
 * Mêmes réglages, noms de clés et bornes que la version Forge (serverconfig/lapapeterie_vehicules-server.toml).
 */
public final class VehiclesConfig {
    private static Values values = new Values();

    // Station-service
    public static final Supplier<List<? extends String>> FUEL_PRODUCTS = () -> values.station.carburants;
    public static final Supplier<Integer> MB_PER_LITRE = () -> clamp(values.station.mbParLitre, 1, 1_000_000);
    public static final Supplier<Double> PUMP_RANGE = () -> clamp(values.station.porteePompe, 2.0, 32.0);
    public static final Supplier<Integer> PUMP_WAIT = () -> clamp(values.station.attentePistolet, 10, 600);
    public static final Supplier<Integer> RESERVE = () -> clamp(values.station.reservePourcent, 0, 50);
    public static final Supplier<Integer> RAPPEL_JOURS = () -> clamp(values.carnet.rappelJours, 1, 600);
    public static final Supplier<Integer> RAPPEL_DERNIER = () -> clamp(values.carnet.dernierRappelJours, 0, 600);
    public static final Supplier<Double> FUEL_FLOW = () -> clamp(values.station.debitParSeconde, 0.1, 100.0);
    public static final Supplier<Integer> STATION_RADIUS = () -> clamp(values.station.distanceMaxLiaison, 4, 512);

    /** Conversion d'un moteur essence à l'E85, et retour, en euros. */
    public static final Supplier<Double> E85_PRICE = () -> clamp(values.station.prixConversionE85, 0.0, 1_000_000.0);
    public static final Supplier<Double> E85_BACK_PRICE = () -> clamp(values.station.prixRetourEssence, 0.0, 1_000_000.0);

    // Carte grise
    public static final Supplier<Double> REGISTRATION_PRICE = () -> clamp(values.prefecture.prixImmatriculation, 0.0, 1_000_000.0);
    public static final Supplier<Double> DUPLICATE_PRICE = () -> clamp(values.prefecture.prixDuplicata, 0.0, 1_000_000.0);
    public static final Supplier<Double> TRANSFER_PRICE = () -> clamp(values.prefecture.prixCession, 0.0, 1_000_000.0);
    public static final Supplier<Double> PREFECTURE_RANGE = () -> clamp(values.prefecture.porteeBorne, 4.0, 64.0);
    public static final Supplier<Double> CLE_DOUBLE_PRICE = () -> clamp(values.prefecture.prixDoubleCle, 0.0, 1_000_000.0);
    public static final Supplier<Double> CLE_PERDUE_PRICE = () -> clamp(values.prefecture.prixClePerdue, 0.0, 1_000_000.0);
    public static final Supplier<Integer> CLE_DOUBLES = () -> clamp(values.prefecture.doublesClesMax, 0, 20);
    public static final Supplier<Double> CLE_PORTEE = () -> clamp(values.prefecture.porteeCle, 3.0, 128.0);
    public static final Supplier<Double> LIVRAISON_PRICE = () -> clamp(values.livraison.prix, 0.0, 1_000_000.0);
    public static final Supplier<Integer> LIVRAISON_DELAY = () -> clamp(values.livraison.delaiSecondes, 5, 3600);
    public static final Supplier<Integer> LIVRAISON_RADIUS = () -> clamp(values.livraison.distanceRoute, 8, 96);
    public static final Supplier<String> PLATE_ITEM = () -> values.prefecture.piecePlaque;

    // Radars
    public static final Supplier<Integer> RADAR_DEFAULT_LIMIT = () -> clamp(values.radar.limiteParDefaut, 10, 300);
    public static final Supplier<Integer> RADAR_DEFAULT_RANGE = () -> clamp(values.radar.porteeParDefaut, 4, 64);
    public static final Supplier<Integer> RADAR_COOLDOWN_SECONDS = () -> clamp(values.radar.delaiEntreFlashs, 1, 3600);
    public static final Supplier<Double> FINE_SMALL_LOW_LIMIT = () -> clamp(values.radar.amendeMoins20Agglomeration, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_SMALL_HIGH_LIMIT = () -> clamp(values.radar.amendeMoins20HorsAgglomeration, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_MEDIUM = () -> clamp(values.radar.amende20a49, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_LARGE = () -> clamp(values.radar.amendePlus50, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_UNREGISTERED = () -> clamp(values.radar.amendeSansCarteGrise, 0.0, 1_000_000.0);
    public static final Supplier<Integer> MOBILE_RADAR_RANGE = () -> clamp(values.radar.porteeRadarMobile, 8, 256);

    // Avis de contravention
    public static final Supplier<Integer> PAYMENT_DELAY_HOURS = () -> clamp(values.amendes.delaiPaiementHeures, 1, 24 * 365);
    public static final Supplier<Integer> MAJORATION_DELAY_HOURS = () -> clamp(values.amendes.delaiPrelevementHeures, 1, 24 * 365);
    public static final Supplier<Boolean> AUTO_DEBIT = () -> values.amendes.prelevementAutomatique;
    public static final Supplier<Double> FINE_MAJORED_SMALL = () -> clamp(values.amendes.majoree68, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_MAJORED_MEDIUM = () -> clamp(values.amendes.majoree135, 0.0, 1_000_000.0);
    public static final Supplier<Double> FINE_MAJORATION_MULTIPLIER = () -> clamp(values.amendes.coefficientMajorationGrandExces, 1.0, 100.0);

    /** Noms identiques aux clés du fichier Forge. */
    private static final class Values {
        Station station = new Station();
        Prefecture prefecture = new Prefecture();
        Carnet carnet = new Carnet();
        Livraison livraison = new Livraison();
        Radar radar = new Radar();
        Amendes amendes = new Amendes();
    }

    private static final class Station {
        List<String> carburants = new ArrayList<>(List.of("Gazole|diesel|1.79|L",
                "SP95-E10|gasoline|1.82|L",
                "SP98|gasoline|1.93|L",
                "E85 (Superéthanol)|ethanol|0.84|L",
                "Recharge électrique|electricity|0.45|kWh"));
        int mbParLitre = 1000;
        double porteePompe = 8.0;
        double debitParSeconde = 1.5;
        /** Secondes pour amener le pistolet au véhicule. */
        int attentePistolet = 60;
        /** En dessous, le téléphone propose la station la plus proche ; 0 : jamais. */
        int reservePourcent = 15;
        int distanceMaxLiaison = 64;
        double prixConversionE85 = 800.0;
        double prixRetourEssence = 300.0;
    }

    private static final class Prefecture {
        double prixImmatriculation = 150.0;
        double prixDuplicata = 30.0;
        double prixCession = 50.0;
        double porteeBorne = 16.0;
        double prixDoubleCle = 80.0;
        double prixClePerdue = 120.0;
        int doublesClesMax = 3;
        double porteeCle = 30.0;
        String piecePlaque = "gvp.eu_plate";
    }

    private static final class Carnet {
        /** Jours du jeu avant la fin de l'assurance ou du contrôle technique (20 jours : 24 h de serveur). */
        int rappelJours = 20;
        int dernierRappelJours = 5;
    }

    private static final class Livraison {
        double prix = 150.0;
        int delaiSecondes = 60;
        int distanceRoute = 64;
    }

    private static final class Radar {
        int limiteParDefaut = 50;
        int porteeParDefaut = 20;
        int delaiEntreFlashs = 10;
        double amendeMoins20Agglomeration = 135.0;
        double amendeMoins20HorsAgglomeration = 68.0;
        double amende20a49 = 135.0;
        double amendePlus50 = 1500.0;
        double amendeSansCarteGrise = 135.0;
        int porteeRadarMobile = 96;
    }

    private static final class Amendes {
        int delaiPaiementHeures = 168;
        int delaiPrelevementHeures = 168;
        boolean prelevementAutomatique = true;
        double majoree68 = 180.0;
        double majoree135 = 375.0;
        double coefficientMajorationGrandExces = 2.5;
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(LaPapeterieVehicules.MODID + ".json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    Values read = gson.fromJson(reader, Values.class);
                    if (read != null) {
                        values = read;
                    }
                }
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                gson.toJson(values, writer);
            }
        } catch (IOException | RuntimeException e) {
            LaPapeterieVehicules.LOGGER.error("Configuration {} illisible, valeurs par défaut utilisées", file, e);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private VehiclesConfig() {}

    /** Un carburant vendu en station. */
    public record FuelProduct(String name, String fluid, long defaultPriceCents, String unit) {}

    public static List<FuelProduct> fuelProducts() {
        List<FuelProduct> products = new ArrayList<>();
        List<? extends String> entries = FUEL_PRODUCTS.get();
        for (String entry : entries == null ? List.<String>of() : entries) {
            String[] parts = entry.split("\\|");
            try {
                String unit = parts.length >= 4 ? parts[3].trim() : "L";
                long price = MoneyFormat.toCents(Double.parseDouble(parts[2].trim().replace(',', '.')));
                products.add(new FuelProduct(parts[0].trim(), parts[1].trim(), price, unit));
            } catch (RuntimeException e) {
                LaPapeterieVehicules.LOGGER.warn("Carburant mal configuré ignoré : {}", entry);
            }
        }
        return products;
    }
}
