package fr.lapapeterie.economie.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.lapapeterie.economie.LaPapeterieEconomie;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * Configuration Fabric : {@code config/lapapeterie_economie.json}, mêmes réglages et bornes que la version Forge.
 */
public final class EconomyConfig {
    private static Values values = new Values();

    public static final Supplier<Double> STARTING_BALANCE = () -> clamp(values.soldeDeDepart, 0.0, 1_000_000_000.0);
    public static final Supplier<Double> CARD_PRICE = () -> clamp(values.prixCarte, 0.0, 1_000_000.0);
    public static final Supplier<Double> MAX_WITHDRAW = () -> clamp(values.retraitMaximum, 5.0, 1_000_000_000.0);
    public static final Supplier<Boolean> ATM_BILLS_ONLY = () -> values.billetsUniquement;

    /** Noms identiques aux clés du fichier Forge. */
    private static final class Values {
        double soldeDeDepart = 500.0;
        double prixCarte = 10.0;
        double retraitMaximum = 1000.0;
        boolean billetsUniquement = true;
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(LaPapeterieEconomie.MODID + ".json");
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
            LaPapeterieEconomie.LOGGER.error("Configuration {} illisible, valeurs par défaut utilisées", file, e);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private EconomyConfig() {}
}
