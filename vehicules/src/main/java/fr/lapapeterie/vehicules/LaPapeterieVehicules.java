package fr.lapapeterie.vehicules;

import com.mojang.logging.LogUtils;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import fr.lapapeterie.vehicules.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

/**
 * La Papeterie - Véhicules (Fabric) : addon pour Immersive Vehicles.
 * Radars, cartes grises (immatriculation) et stations-service payantes.
 */
public class LaPapeterieVehicules implements ModInitializer {
    public static final String MODID = "lapapeterie_vehicules";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static MinecraftServer server;

    /** Équivalent Fabric de {@code ServerLifecycleHooks.getCurrentServer()}. */
    public static MinecraftServer server() {
        return server;
    }

    @Override
    public void onInitialize() {
        // Charger les classes de registre enregistre blocs, objets et block entities (références statiques).
        ModItems.POMPE.get();
        ModBlockEntities.POMPE.get();
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> fr.lapapeterie.vehicules.mts.Garage.objets().forEach(out::accept));
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> fr.lapapeterie.vehicules.registry.ModItems.ALL.forEach(i -> out.accept(i.get())));
        VehiclesConfig.load();
        ModNetwork.register();
        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
        ServerEvents.register();
        ServerLifecycleEvents.SERVER_STARTING.register(x -> fr.lapapeterie.vehicules.pompiers.Citerne.retireFumee());
        fr.lapapeterie.vehicules.pompiers.Pompiers.enregistre();
        fr.lapapeterie.vehicules.mts.PhoneBluetooth.init();
    }
}
