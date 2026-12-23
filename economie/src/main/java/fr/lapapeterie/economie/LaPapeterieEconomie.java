package fr.lapapeterie.economie;

import com.mojang.logging.LogUtils;
import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.command.EconomyCommands;
import fr.lapapeterie.economie.config.EconomyConfig;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.registry.ModBlockEntities;
import fr.lapapeterie.economie.util.RpNames;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

/** Point d'entrée Fabric : mêmes objets, commandes et réseau que la version Forge. */
public class LaPapeterieEconomie implements ModInitializer {
    public static final String MODID = "lapapeterie_economie";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static MinecraftServer server;

    /** Équivalent Fabric de {@code ServerLifecycleHooks.getCurrentServer()}. */
    public static MinecraftServer server() {
        return server;
    }

    @Override
    public void onInitialize() {
        // Charger ModBlockEntities enregistre aussi blocs et objets (références statiques).
        ModBlockEntities.SHOP.get();
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> fr.lapapeterie.economie.registry.ModItems.ENTRIES.forEach(out::accept));
        EconomyConfig.load();
        ModNetwork.register();

        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (s.getTickCount() % 100 == 0) fr.lapapeterie.economie.bank.Rsa.tick(s);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> EconomyCommands.register(dispatcher));
        // Ouvre le compte au premier passage et met à jour le pseudo.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) ->
                EconomyAPI.ensureAccount(handler.player.getUUID(), RpNames.of(handler.player)));
    }
}
